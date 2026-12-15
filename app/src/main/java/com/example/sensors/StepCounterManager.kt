package com.example.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.preferences.UserPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StepSensorStatus(
    val hasHardwareSensor: Boolean = false,
    val isListening: Boolean = false,
    val permissionGranted: Boolean = true,
    val todaySensorSteps: Long = 0L
)

class StepCounterManager(
    context: Context,
    private val prefs: UserPreferencesStore
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(
        StepSensorStatus(
            hasHardwareSensor = stepSensor != null,
            permissionGranted = hasActivityPermission()
        )
    )
    val status: StateFlow<StepSensorStatus> = _status.asStateFlow()

    init {
        scope.launch {
            prefs.stepBaselineFlow.collect { baseline ->
                _status.value = _status.value.copy(
                    todaySensorSteps = baseline.todaySensorSteps,
                    permissionGranted = hasActivityPermission(),
                    hasHardwareSensor = stepSensor != null
                )
            }
        }
    }

    fun hasActivityPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun startListening() {
        val granted = hasActivityPermission()
        _status.value = _status.value.copy(
            permissionGranted = granted,
            hasHardwareSensor = stepSensor != null
        )
        if (!granted || stepSensor == null) return
        if (!_status.value.isListening) {
            val registered = sensorManager.registerListener(
                this,
                stepSensor,
                SensorManager.SENSOR_DELAY_UI
            )
            _status.value = _status.value.copy(isListening = registered)
        }
    }

    fun stopListening() {
        if (_status.value.isListening) {
            sensorManager.unregisterListener(this)
            _status.value = _status.value.copy(isListening = false)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER) {
            val cumulative = event.values.firstOrNull()?.toLong() ?: return
            scope.launch {
                val todaySteps = prefs.updateSensorStepReading(cumulative)
                _status.value = _status.value.copy(todaySensorSteps = todaySteps)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
