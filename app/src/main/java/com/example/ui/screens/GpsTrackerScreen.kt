package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.last7DateKeys
import com.example.i18n.LocalAppStrings
import com.example.location.TrackingStatus
import com.example.location.WalkTrackingService
import com.example.location.WalkTrackingStateHolder
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.GpsRouteMapCanvas
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MainViewModel

@Composable
fun GpsTrackerScreen(
    mainViewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val liveState by WalkTrackingStateHolder.state.collectAsStateWithLifecycle()
    val sessionsState by mainViewModel.walkSessions.collectAsStateWithLifecycle()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    var selectedMode by remember { mutableStateOf("WALK") }
    var hasLocationPermission by remember {
        mutableStateOf(checkLocationPermission(context))
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var gpsEnabled by remember { mutableStateOf(isGpsEnabled(context)) }

    var pendingStartAfterNotification by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (pendingStartAfterNotification) {
            // GPS tracking can still run if notifications are declined; Android
            // keeps the foreground-service indicator available in system UI.
            pendingStartAfterNotification = false
            WalkTrackingService.start(context, selectedMode)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (result[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        hasLocationPermission = granted
        permissionDenied = !granted
        gpsEnabled = isGpsEnabled(context)
        if (granted && gpsEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                pendingStartAfterNotification = true
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                WalkTrackingService.start(context, selectedMode)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DayFlowTopBar(title = strings.gpsTrackerTitle, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DisclaimerBanner(
                    text = "Location is used ONLY while you actively run a walk/run session (never collected or shared secretly)."
                )
            }

            if (!hasLocationPermission) {
                item {
                    DayFlowCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Why Location Is Needed", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "DAYFLOW AI needs foreground location access to measure walking/running distance, speed, and draw your route map when you tap Start.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (permissionDenied) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Location permission was denied. Enable location permission to start GPS tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_location_button")
                        ) {
                            Text("Allow Location for Tracking")
                        }
                    }
                }
            }

            if (hasLocationPermission && !gpsEnabled) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "GPS is currently turned off on your device.",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                }
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Location Settings")
                            }
                        }
                    }
                }
            }

            // Mode selector + Live Route Map + Metrics
            item {
                DayFlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedMode == "WALK",
                            onClick = { if (liveState.status == TrackingStatus.IDLE) selectedMode = "WALK" },
                            leadingIcon = { Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text("Walking") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = selectedMode == "RUN",
                            onClick = { if (liveState.status == TrackingStatus.IDLE) selectedMode = "RUN" },
                            leadingIcon = { Icon(Icons.Rounded.DirectionsRun, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text("Running") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    GpsRouteMapCanvas(points = liveState.routePoints)
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GpsMetricBox("Distance", String.format("%.2f km", liveState.distanceKm), Modifier.weight(1f))
                        GpsMetricBox("Duration", WalkTrackingService.formatDuration(liveState.durationSeconds), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GpsMetricBox("Current Speed", String.format("%.1f km/h", liveState.currentSpeedKmh), Modifier.weight(1f))
                        GpsMetricBox("Avg Speed", String.format("%.1f km/h", liveState.avgSpeedKmh), Modifier.weight(1f))
                    }

                    if (liveState.lastError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = liveState.lastError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    when (liveState.status) {
                        TrackingStatus.IDLE -> {
                            Button(
                                onClick = {
                                    gpsEnabled = isGpsEnabled(context)
                                    hasLocationPermission = checkLocationPermission(context)
                                    if (!hasLocationPermission) {
                                        locationLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    } else if (gpsEnabled) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            pendingStartAfterNotification = true
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            WalkTrackingService.start(context, selectedMode)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("start_walking_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (selectedMode == "RUN") "Start Running" else "Start Walking")
                            }
                        }
                        TrackingStatus.TRACKING -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { WalkTrackingService.pause(context) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("pause_walking_button")
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pause")
                                }
                                Button(
                                    onClick = {
                                        val snapshot = liveState
                                        WalkTrackingService.stop(context)
                                        mainViewModel.saveWalkSession(
                                            mode = snapshot.mode,
                                            distanceKm = snapshot.distanceKm,
                                            durationSeconds = snapshot.durationSeconds,
                                            avgSpeedKmh = snapshot.avgSpeedKmh,
                                            maxSpeedKmh = snapshot.maxSpeedKmh,
                                            routePoints = snapshot.routePoints.map { "${it.latitude},${it.longitude}" }
                                        )
                                        WalkTrackingStateHolder.reset()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("stop_walking_button")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Stop & Save")
                                }
                            }
                        }
                        TrackingStatus.PAUSED -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { WalkTrackingService.resume(context) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("resume_walking_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Resume")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val snapshot = liveState
                                        WalkTrackingService.stop(context)
                                        mainViewModel.saveWalkSession(
                                            mode = snapshot.mode,
                                            distanceKm = snapshot.distanceKm,
                                            durationSeconds = snapshot.durationSeconds,
                                            avgSpeedKmh = snapshot.avgSpeedKmh,
                                            maxSpeedKmh = snapshot.maxSpeedKmh,
                                            routePoints = snapshot.routePoints.map { "${it.latitude},${it.longitude}" }
                                        )
                                        WalkTrackingStateHolder.reset()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("stop_walking_button")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Stop & Save")
                                }
                            }
                        }
                    }
                }
            }

            // Weekly Distance Chart
            item {
                DayFlowCard {
                    Text("Weekly Walking & Running (km)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    val weekKeys = last7DateKeys()
                    val byDate = sessions.groupBy { it.dateKey }
                    val chartData = weekKeys.map { dk ->
                        val km = (byDate[dk]?.sumOf { it.distanceKm } ?: 0.0).toFloat()
                        dk.substring(5) to km
                    }
                    WeeklyBarChart(values = chartData, unitSuffix = "k")
                }
            }

            item {
                Text("Walking & Running History (${sessions.size})", style = MaterialTheme.typography.titleMedium)
            }

            items(sessions, key = { it.id }) { session ->
                DayFlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${session.mode} • ${session.dateKey}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Avg ${String.format("%.1f", session.avgSpeedKmh)} km/h • ${WalkTrackingService.formatDuration(session.durationSeconds)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = String.format("%.2f km", session.distanceKm),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun checkLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
}

private fun isGpsEnabled(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
        lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
}
