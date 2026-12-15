package com.example.location

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.notifications.ReminderNotificationHelper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class TrackingStatus {
    IDLE, TRACKING, PAUSED
}

data class GpsCoordinate(
    val latitude: Double,
    val longitude: Double
)

data class LiveWalkState(
    val status: TrackingStatus = TrackingStatus.IDLE,
    val mode: String = "WALK",
    val distanceKm: Double = 0.0,
    val durationSeconds: Long = 0L,
    val currentSpeedKmh: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val routePoints: List<GpsCoordinate> = emptyList(),
    val lastError: String? = null
)

object WalkTrackingStateHolder {
    private val _state = MutableStateFlow(LiveWalkState())
    val state: StateFlow<LiveWalkState> = _state.asStateFlow()

    internal fun update(transform: (LiveWalkState) -> LiveWalkState) {
        _state.value = transform(_state.value)
    }

    fun reset() {
        _state.value = LiveWalkState()
    }
}

class WalkTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var fusedClient: FusedLocationProviderClient
    private var timerJob: Job? = null
    private var lastLocation: Location? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (WalkTrackingStateHolder.state.value.status != TrackingStatus.TRACKING) return
            for (loc in result.locations) {
                processNewLocation(loc)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        ReminderNotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val mode = intent.getStringExtra(EXTRA_MODE) ?: "WALK"
                startTracking(mode)
            }
            ACTION_PAUSE -> pauseTracking()
            ACTION_RESUME -> resumeTracking()
            ACTION_STOP -> stopTracking()
        }
        return START_NOT_STICKY
    }

    private fun startTracking(mode: String) {
        lastLocation = null
        WalkTrackingStateHolder.update {
            LiveWalkState(
                status = TrackingStatus.TRACKING,
                mode = mode
            )
        }
        startForeground(NOTIFICATION_ID, buildNotification("Tracking $mode session..."))
        startTimer()
        requestLocationUpdates()
    }

    private fun pauseTracking() {
        WalkTrackingStateHolder.update {
            it.copy(status = TrackingStatus.PAUSED, currentSpeedKmh = 0.0)
        }
        timerJob?.cancel()
        fusedClient.removeLocationUpdates(locationCallback)
        updateNotification("Paused (${String.format("%.2f", WalkTrackingStateHolder.state.value.distanceKm)} km)")
    }

    private fun resumeTracking() {
        lastLocation = null
        WalkTrackingStateHolder.update { it.copy(status = TrackingStatus.TRACKING) }
        startTimer()
        requestLocationUpdates()
        updateNotification("Resumed tracking...")
    }

    private fun stopTracking() {
        timerJob?.cancel()
        fusedClient.removeLocationUpdates(locationCallback)
        WalkTrackingStateHolder.update { it.copy(status = TrackingStatus.IDLE, currentSpeedKmh = 0.0) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                if (WalkTrackingStateHolder.state.value.status == TrackingStatus.TRACKING) {
                    WalkTrackingStateHolder.update { st ->
                        val nextSec = st.durationSeconds + 1L
                        val avg = if (nextSec > 0) (st.distanceKm / (nextSec / 3600.0)) else 0.0
                        st.copy(durationSeconds = nextSec, avgSpeedKmh = avg)
                    }
                    val cur = WalkTrackingStateHolder.state.value
                    if (cur.durationSeconds % 5L == 0L) {
                        updateNotification(
                            "${String.format("%.2f", cur.distanceKm)} km • ${formatDuration(cur.durationSeconds)}"
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestLocationUpdates() {
        try {
            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                .setMinUpdateIntervalMillis(1500L)
                .setMinUpdateDistanceMeters(2f)
                .build()
            fusedClient.requestLocationUpdates(req, locationCallback, Looper.getMainLooper())
        } catch (se: SecurityException) {
            WalkTrackingStateHolder.update {
                it.copy(status = TrackingStatus.IDLE, lastError = "Location permission required.")
            }
            stopSelf()
        } catch (e: Exception) {
            WalkTrackingStateHolder.update {
                it.copy(lastError = e.localizedMessage ?: "Location unavailable")
            }
        }
    }

    private fun processNewLocation(loc: Location) {
        if (loc.accuracy > 50f) return
        val prev = lastLocation
        var addedKm = 0.0
        if (prev != null) {
            val meters = haversineMeters(prev.latitude, prev.longitude, loc.latitude, loc.longitude)
            if (meters in 1.5..250.0) {
                addedKm = meters / 1000.0
            }
        }
        lastLocation = loc

        val instantSpeedKmh = if (loc.hasSpeed()) (loc.speed * 3.6).coerceIn(0.0, 60.0) else 0.0
        WalkTrackingStateHolder.update { st ->
            val newDist = st.distanceKm + addedKm
            val newPoints = (st.routePoints + GpsCoordinate(loc.latitude, loc.longitude)).takeLast(500)
            val newAvg = if (st.durationSeconds > 0) newDist / (st.durationSeconds / 3600.0) else 0.0
            val newMax = maxOf(st.maxSpeedKmh, instantSpeedKmh)
            st.copy(
                distanceKm = newDist,
                currentSpeedKmh = instantSpeedKmh,
                avgSpeedKmh = newAvg,
                maxSpeedKmh = newMax,
                routePoints = newPoints,
                lastError = null
            )
        }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    private fun buildNotification(content: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, ReminderNotificationHelper.CHANNEL_GPS)
            .setContentTitle("DAYFLOW AI • Active Route")
            .setContentText(content)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pending)
            .build()
    }

    private fun updateNotification(content: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(content))
    }

    override fun onDestroy() {
        super.onDestroy()
        timerJob?.cancel()
        fusedClient.removeLocationUpdates(locationCallback)
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.location.START"
        const val ACTION_PAUSE = "com.example.location.PAUSE"
        const val ACTION_RESUME = "com.example.location.RESUME"
        const val ACTION_STOP = "com.example.location.STOP"
        const val EXTRA_MODE = "extra_mode"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context, mode: String) {
            val intent = Intent(context, WalkTrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode)
            }
            context.startForegroundService(intent)
        }

        fun pause(context: Context) {
            val intent = Intent(context, WalkTrackingService::class.java).apply { action = ACTION_PAUSE }
            context.startService(intent)
        }

        fun resume(context: Context) {
            val intent = Intent(context, WalkTrackingService::class.java).apply { action = ACTION_RESUME }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WalkTrackingService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        fun formatDuration(totalSec: Long): String {
            val h = totalSec / 3600
            val m = (totalSec % 3600) / 60
            val s = totalSec % 60
            return if (h > 0) String.format("%02d:%02d:%02d", h, m, s)
            else String.format("%02d:%02d", m, s)
        }
    }
}
