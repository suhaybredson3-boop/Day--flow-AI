package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.last7DateKeys
import com.example.data.model.todayDateKey
import com.example.i18n.LocalAppStrings
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MainViewModel
import java.util.Locale

@Composable
fun StatisticsScreen(
    mainViewModel: MainViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val tasksState by mainViewModel.tasks.collectAsStateWithLifecycle()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val workoutsState by mainViewModel.workouts.collectAsStateWithLifecycle()
    val workouts = (workoutsState as? UiState.Success)?.data.orEmpty()
    val walkState by mainViewModel.walkSessions.collectAsStateWithLifecycle()
    val walkSessions = (walkState as? UiState.Success)?.data.orEmpty()
    val healthState by mainViewModel.healthLogs.collectAsStateWithLifecycle()
    val healthLogs = (healthState as? UiState.Success)?.data.orEmpty()
    val habitsState by mainViewModel.habits.collectAsStateWithLifecycle()
    val habits = (habitsState as? UiState.Success)?.data.orEmpty()
    val foodState by mainViewModel.foodLogs.collectAsStateWithLifecycle()
    val foodLogs = (foodState as? UiState.Success)?.data.orEmpty()

    val weekKeys = remember { last7DateKeys() }
    val todayKey = todayDateKey()

    val completedTasksTotal = tasks.count { it.completed }
    val weeklyWorkoutMinutes = workouts
        .filter { weekKeys.contains(it.dateKey) }
        .sumOf { it.durationSeconds } / 60L
    val weeklyWalkKm = walkSessions
        .filter { weekKeys.contains(it.dateKey) }
        .sumOf { it.distanceKm }
    val avgSteps = remember(healthLogs, weekKeys) {
        val totals = weekKeys.map { key ->
            val log = healthLogs.firstOrNull { it.dateKey == key }
            (log?.sensorSteps ?: 0L) + (log?.manualSteps ?: 0L)
        }
        if (totals.isEmpty()) 0L else totals.sum() / totals.size
    }
    val bestStreak = habits.maxOfOrNull { it.bestStreak } ?: 0L
    val todayFoodLogs = foodLogs.filter { it.dateKey == todayKey }
    val todayCalories = todayFoodLogs.sumOf { it.estimatedCalories }
    val todayProtein = todayFoodLogs.sumOf { it.estimatedProteinG }
    val todayCarbs = todayFoodLogs.sumOf { it.estimatedCarbsG }
    val todayFats = todayFoodLogs.sumOf { it.estimatedFatsG }

    val weeklyStepsChart = remember(healthLogs, weekKeys) {
        weekKeys.map { key ->
            val log = healthLogs.firstOrNull { it.dateKey == key }
            val total = (log?.sensorSteps ?: 0L) + (log?.manualSteps ?: 0L)
            key.takeLast(2) to total.toFloat()
        }
    }

    val weeklyWorkoutChart = remember(workouts, weekKeys) {
        weekKeys.map { key ->
            val mins = workouts.filter { it.dateKey == key }.sumOf { it.durationSeconds } / 60f
            key.takeLast(2) to mins
        }
    }

    val weeklyWalkChart = remember(walkSessions, weekKeys) {
        weekKeys.map { key ->
            val km = walkSessions.filter { it.dateKey == key }.sumOf { it.distanceKm }.toFloat()
            key.takeLast(2) to km
        }
    }

    val weeklyTaskChart = remember(tasks, weekKeys) {
        weekKeys.map { key ->
            val count = tasks.count { it.dateKey == key && it.completed }.toFloat()
            key.takeLast(2) to count
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DayFlowTopBar(title = strings.statisticsTitle, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard(
                        icon = Icons.Rounded.CheckCircle,
                        label = "Completed Tasks",
                        value = "$completedTasksTotal",
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        icon = Icons.Rounded.FitnessCenter,
                        label = "7d Workout",
                        value = "$weeklyWorkoutMinutes min",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard(
                        icon = Icons.Rounded.DirectionsRun,
                        label = "7d GPS Distance",
                        value = String.format(Locale.US, "%.2f km", weeklyWalkKm),
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        icon = Icons.Rounded.DirectionsWalk,
                        label = "7d Avg Steps",
                        value = "$avgSteps",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = "Best Habit Streak",
                        value = "$bestStreak d",
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        icon = Icons.Rounded.Restaurant,
                        label = "Today Est. Energy",
                        value = "$todayCalories kcal",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                DayFlowCard {
                    Text(
                        text = "Weekly Steps (Sensor + Manual)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    WeeklyBarChart(values = weeklyStepsChart)
                }
            }

            item {
                DayFlowCard {
                    Text(
                        text = "Weekly Workout Minutes",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    WeeklyBarChart(values = weeklyWorkoutChart, unitSuffix = "m")
                }
            }

            item {
                DayFlowCard {
                    Text(
                        text = "Weekly Walking & Running (km)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    WeeklyBarChart(values = weeklyWalkChart, unitSuffix = "km")
                }
            }

            item {
                DayFlowCard {
                    Text(
                        text = "Weekly Tasks Completed",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    WeeklyBarChart(values = weeklyTaskChart)
                }
            }

            item {
                DayFlowCard {
                    Text(
                        text = "Habit Consistency (Last 7 Days)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    if (habits.isEmpty()) {
                        Text(
                            text = "Add habits in the Habits tracker to monitor your weekly consistency.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val totalPossible = (habits.size * 7).coerceAtLeast(1)
                        val completedCount = habits.sumOf { habit ->
                            weekKeys.count { habit.completedDates.contains(it) }
                        }
                        val rate = (completedCount * 100) / totalPossible
                        Text(
                            text = "$rate% weekly check-ins ($completedCount of $totalPossible)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                DayFlowCard {
                    Text(
                        text = "Today's Estimated Nutrition Totals",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Meals logged today: ${todayFoodLogs.size}  •  ~$todayCalories kcal\n" +
                            "Protein ~${todayProtein}g  •  Carbs ~${todayCarbs}g  •  Fats ~${todayFats}g",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    DisclaimerBanner(text = strings.nutritionEstimateNote)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    DayFlowCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
