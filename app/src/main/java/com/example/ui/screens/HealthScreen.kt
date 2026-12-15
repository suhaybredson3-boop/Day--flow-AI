package com.example.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.HealthDailyLog
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.last7DateKeys
import com.example.data.model.todayDateKey
import com.example.i18n.LocalAppStrings
import com.example.sensors.StepCounterManager
import com.example.ui.components.DailyProgressRing
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MainViewModel

@Composable
fun HealthScreen(
    mainViewModel: MainViewModel,
    stepCounterManager: StepCounterManager,
    onOpenGym: () -> Unit,
    onOpenFoodScanner: () -> Unit,
    onOpenGpsTracker: () -> Unit,
    onOpenStats: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
    val healthLogsState by mainViewModel.healthLogs.collectAsStateWithLifecycle()
    val healthLogs = (healthLogsState as? UiState.Success)?.data.orEmpty()
    val todayKey = todayDateKey()
    val todayLog = healthLogs.firstOrNull { it.dateKey == todayKey } ?: HealthDailyLog(dateKey = todayKey)

    val sensorStatus by stepCounterManager.status.collectAsStateWithLifecycle()

    DisposableEffect(stepCounterManager) {
        stepCounterManager.startListening()
        onDispose { stepCounterManager.stopListening() }
    }

    LaunchedEffect(sensorStatus.todaySensorSteps) {
        if (sensorStatus.todaySensorSteps > 0L) {
            mainViewModel.syncSensorSteps(sensorStatus.todaySensorSteps)
        }
    }

    val activityPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) stepCounterManager.startListening()
    }

    var sleepSlider by remember(todayLog.sleepHours) {
        mutableFloatStateOf(if (todayLog.sleepHours > 0) todayLog.sleepHours.toFloat() else 7.5f)
    }
    var wellnessNote by remember(todayLog.wellnessNote) {
        mutableStateOf(todayLog.wellnessNote.orEmpty())
    }

    val effectiveSensorSteps = maxOf(sensorStatus.todaySensorSteps, todayLog.sensorSteps)
    val totalTodaySteps = effectiveSensorSteps + todayLog.manualSteps
    val estimatedDistanceKm = totalTodaySteps * 0.00075

    Column(modifier = Modifier.fillMaxSize()) {
        DayFlowTopBar(title = strings.navHealth)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DisclaimerBanner(text = strings.medicalDisclaimer)
            }

            // Quick Health Feature Shortcuts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HealthShortcutTile(
                        title = strings.gymTitle,
                        icon = Icons.Rounded.FitnessCenter,
                        onClick = onOpenGym,
                        modifier = Modifier.weight(1f).testTag("health_open_gym")
                    )
                    HealthShortcutTile(
                        title = strings.foodScannerTitle,
                        icon = Icons.Rounded.Restaurant,
                        onClick = onOpenFoodScanner,
                        modifier = Modifier.weight(1f).testTag("health_open_food")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HealthShortcutTile(
                        title = strings.gpsTrackerTitle,
                        icon = Icons.Rounded.DirectionsRun,
                        onClick = onOpenGpsTracker,
                        modifier = Modifier.weight(1f).testTag("health_open_gps")
                    )
                    HealthShortcutTile(
                        title = strings.statisticsTitle,
                        icon = Icons.Rounded.BarChart,
                        onClick = onOpenStats,
                        modifier = Modifier.weight(1f).testTag("health_open_stats")
                    )
                }
            }

            // Step Counter Card (clearly distinguishes Sensor Measured vs Manual Entry)
            item {
                DayFlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.stepsAndDistance, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$totalTodaySteps / ${profile.dailyStepGoal} steps",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Est. walking distance: ${String.format("%.2f", estimatedDistanceKm)} km",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DailyProgressRing(
                            progress = (totalTodaySteps.toFloat() / profile.dailyStepGoal.coerceAtLeast(1L)),
                            label = "${((totalTodaySteps * 100) / profile.dailyStepGoal.coerceAtLeast(1L)).coerceAtMost(999)}%",
                            size = 74.dp
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = {},
                            leadingIcon = { Icon(Icons.Rounded.Sensors, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("${strings.sensorMeasured}: $effectiveSensorSteps") }
                        )
                        AssistChip(
                            onClick = {},
                            leadingIcon = { Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("${strings.manualEntry}: ${todayLog.manualSteps}") }
                        )
                    }

                    if (!sensorStatus.permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enable Physical Activity Step Sensor")
                        }
                    } else if (!sensorStatus.hasHardwareSensor) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Hardware step counter sensor unavailable on this device — manual step logging is available without double-counting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { mainViewModel.addManualSteps(500L) },
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("500 manual")
                        }
                        OutlinedButton(
                            onClick = { mainViewModel.addManualSteps(1000L) },
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("1000 manual")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Weekly Steps History", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    val weekKeys = last7DateKeys()
                    val byDate = healthLogs.associateBy { it.dateKey }
                    val chartData = weekKeys.map { dk ->
                        val log = byDate[dk]
                        val steps = if (dk == todayKey) totalTodaySteps
                        else (log?.sensorSteps ?: 0L) + (log?.manualSteps ?: 0L)
                        dk.substring(5) to steps.toFloat()
                    }
                    WeeklyBarChart(values = chartData)
                }
            }

            // Water Intake Card
            item {
                DayFlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.waterIntake, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${todayLog.waterMl} ml / ${profile.dailyWaterGoalMl} ml",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (todayLog.waterMl.toFloat() / profile.dailyWaterGoalMl.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(10.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(250L, 500L, 750L).forEach { ml ->
                            Button(
                                onClick = { mainViewModel.addWater(ml) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                                modifier = Modifier.weight(1f).height(44.dp).testTag("add_water_${ml}_button")
                            ) {
                                Text("+${ml}ml")
                            }
                        }
                    }
                }
            }

            // Sleep Duration Tracking (Manual Entry)
            item {
                DayFlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Sleep Duration", style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = strings.manualEntry,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = String.format("Logged: %.1f hrs • Adjusting: %.1f hrs", todayLog.sleepHours, sleepSlider),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Slider(
                        value = sleepSlider,
                        onValueChange = { sleepSlider = (Math.round(it * 2f) / 2f) },
                        valueRange = 2f..12f
                    )
                    Button(
                        onClick = { mainViewModel.logSleep(sleepSlider.toDouble()) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Save Sleep Log")
                    }
                }
            }

            // Wellness Notes & Routine Reminders
            item {
                DayFlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Daily Wellness Notes", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = wellnessNote,
                        onValueChange = { wellnessNote = it },
                        placeholder = { Text("How is your energy, rest, or focus today?") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { mainViewModel.saveWellnessNote(wellnessNote) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Save Wellness Note")
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthShortcutTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = modifier.height(74.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2
            )
        }
    }
}
