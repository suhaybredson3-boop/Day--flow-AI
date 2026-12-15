package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.HealthDailyLog
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.todayDateKey
import com.example.i18n.LocalAppStrings
import com.example.location.WalkTrackingService
import com.example.sensors.StepCounterManager
import com.example.ui.components.DailyProgressRing
import com.example.ui.components.DayFlowCard
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.DarkPurple
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LightPurple
import com.example.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    mainViewModel: MainViewModel,
    stepCounterManager: StepCounterManager,
    onOpenAssistant: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenGym: () -> Unit,
    onOpenFoodScanner: () -> Unit,
    onOpenGpsTracker: () -> Unit,
    onOpenSmartCamera: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHealth: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
    val tasksState by mainViewModel.tasks.collectAsStateWithLifecycle()
    val allTasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val habitsState by mainViewModel.habits.collectAsStateWithLifecycle()
    val allHabits = (habitsState as? UiState.Success)?.data.orEmpty()
    val workoutsState by mainViewModel.workouts.collectAsStateWithLifecycle()
    val workouts = (workoutsState as? UiState.Success)?.data.orEmpty()
    val healthState by mainViewModel.healthLogs.collectAsStateWithLifecycle()
    val healthLogs = (healthState as? UiState.Success)?.data.orEmpty()
    val sensorStatus by stepCounterManager.status.collectAsStateWithLifecycle()

    val todayKey = todayDateKey()
    val todayTasks = allTasks.filter { it.dateKey == todayKey }
    val doneTasks = todayTasks.count { it.completed }
    val todayWorkouts = workouts.filter { it.dateKey == todayKey }
    val todayHealth = healthLogs.firstOrNull { it.dateKey == todayKey } ?: HealthDailyLog(dateKey = todayKey)
    val todaySteps = maxOf(sensorStatus.todaySensorSteps, todayHealth.sensorSteps) + todayHealth.manualSteps
    val distanceKm = todaySteps * 0.00075
    val bestActiveStreak = allHabits.maxOfOrNull { it.currentStreak } ?: 0L
    val habitsDoneToday = allHabits.count { it.completedDates.contains(todayKey) }

    // Composite daily progress across tasks, habits, water, steps
    val taskRatio = if (todayTasks.isEmpty()) 0.5f else doneTasks.toFloat() / todayTasks.size
    val habitRatio = if (allHabits.isEmpty()) 0.5f else habitsDoneToday.toFloat() / allHabits.size
    val waterRatio = (todayHealth.waterMl.toFloat() / profile.dailyWaterGoalMl.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val stepRatio = (todaySteps.toFloat() / profile.dailyStepGoal.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val overallProgress = ((taskRatio + habitRatio + waterRatio + stepRatio) / 4f).coerceIn(0f, 1f)
    val progressPct = (overallProgress * 100).toInt()

    val formattedDate = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with Welcome, Date, Notifications & Profile Icons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${strings.welcomeBack}, ${profile.displayName.substringBefore(" ")}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Reminders & Notifications",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Surface(
                        onClick = onOpenProfile,
                        shape = CircleShape,
                        color = LightPurple,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("home_profile_button")
                    ) {
                        if (!profile.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile.photoUrl,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "Profile",
                                    tint = DarkPurple
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Progress Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box {
                    Image(
                        painter = painterResource(R.drawable.img_home_hero),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.16f,
                        modifier = Modifier.matchParentSize()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.dailyProgress,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "$doneTasks/${todayTasks.size} tasks • $habitsDoneToday/${allHabits.size} habits",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        DailyProgressRing(
                            progress = overallProgress,
                            label = "$progressPct%"
                        )
                    }
                }
            }
        }

        // AI Assistant Shortcut Card
        item {
            Surface(
                onClick = onOpenAssistant,
                shape = RoundedCornerShape(22.dp),
                color = BrandPurple,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_ai_shortcut")
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(BrandPurple, DarkPurple)
                            )
                        )
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.aiAssistantShortcut,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.openAiAssistant,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Steps & Water Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DayFlowCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenHealth() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Steps", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$todaySteps",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = String.format("%.2f km", distanceKm),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DayFlowCard(
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Water", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${todayHealth.waterMl} ml",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { mainViewModel.addWater(250L) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(34.dp).testTag("home_quick_water_button")
                    ) {
                        Text("+250 ml", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Workout Summary & Habit Streak Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DayFlowCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenGym() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Workout", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    val totalWorkoutSec = todayWorkouts.sumOf { it.durationSeconds }
                    Text(
                        text = "${todayWorkouts.size} sessions",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Text(
                        text = WalkTrackingService.formatDuration(totalWorkoutSec),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DayFlowCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenHabits() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Habit Streak", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$bestActiveStreak days",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "$habitsDoneToday/${allHabits.size} today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Today's Tasks Card
        item {
            DayFlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.todaysTasks, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenPlanner) {
                        Text("Open Planner")
                    }
                }
                if (todayTasks.isEmpty()) {
                    Text(
                        text = strings.noTasksToday,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    todayTasks.take(4).forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { mainViewModel.toggleTask(task.id, !task.completed) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle task",
                                tint = if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else null
                                )
                                if (!task.timeLabel.isNullOrBlank()) {
                                    Text(
                                        text = "${task.timeLabel} • ${task.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Tools Grid (Gym, Food Scanner, GPS Tracker, Smart Camera, Habits, Stats)
        item {
            Text(strings.quickTools, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickToolButton(strings.gymTitle, Icons.Rounded.FitnessCenter, onOpenGym, Modifier.weight(1f).testTag("shortcut_gym"))
                    QuickToolButton(strings.foodScannerTitle, Icons.Rounded.Restaurant, onOpenFoodScanner, Modifier.weight(1f).testTag("shortcut_food_scanner"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickToolButton(strings.gpsTrackerTitle, Icons.Rounded.DirectionsRun, onOpenGpsTracker, Modifier.weight(1f).testTag("shortcut_gps"))
                    QuickToolButton(strings.smartCameraTitle, Icons.Rounded.CameraAlt, onOpenSmartCamera, Modifier.weight(1f).testTag("shortcut_camera"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickToolButton(strings.habitsTitle, Icons.Rounded.LocalFireDepartment, onOpenHabits, Modifier.weight(1f).testTag("shortcut_habits"))
                    QuickToolButton(strings.statisticsTitle, Icons.Rounded.BarChart, onOpenStats, Modifier.weight(1f).testTag("shortcut_stats"))
                }
            }
        }
    }
}

@Composable
private fun QuickToolButton(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier.height(72.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LightPurple),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = DarkPurple, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2
            )
        }
    }
}
