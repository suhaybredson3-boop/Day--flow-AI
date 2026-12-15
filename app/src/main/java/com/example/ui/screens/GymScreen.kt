package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExerciseLibrary
import com.example.data.model.UiState
import com.example.data.model.last7DateKeys
import com.example.i18n.LocalAppStrings
import com.example.location.WalkTrackingService
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.GymViewModel
import com.example.viewmodel.MainViewModel

@Composable
fun GymScreen(
    mainViewModel: MainViewModel,
    gymViewModel: GymViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val session by gymViewModel.state.collectAsStateWithLifecycle()
    val workoutsState by mainViewModel.workouts.collectAsStateWithLifecycle()
    val workouts = (workoutsState as? UiState.Success)?.data.orEmpty()
    val plansState by mainViewModel.workoutPlans.collectAsStateWithLifecycle()
    val plans = (plansState as? UiState.Success)?.data.orEmpty()

    var showNewPlanDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        DayFlowTopBar(title = strings.gymTitle, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Image(
                    painter = painterResource(R.drawable.img_fitness_banner),
                    contentDescription = "DAYFLOW AI fitness banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            }

            // Exercise Library Selector
            item {
                Text("Exercise Library", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExerciseLibrary.all.forEach { ex ->
                        FilterChip(
                            selected = session.selectedExercise.id == ex.id,
                            onClick = { gymViewModel.selectExercise(ex) },
                            label = { Text(ex.name) }
                        )
                    }
                }
            }

            // Active Exercise Technique Guide
            item {
                val ex = session.selectedExercise
                DayFlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(ex.name, style = MaterialTheme.typography.titleLarge)
                            Text(ex.focusArea, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(ex.beginnerSummary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Text("Step-by-step technique:", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    ex.formSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Breathing cue: ${ex.breathingTip}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            // User-Controlled Difficulty, Rest, Rep Counter & Timers
            item {
                DayFlowCard {
                    Text("Your Session Controls", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "You choose your difficulty and rest pace — intensity never increases automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))

                    Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = session.difficulty == lvl,
                                onClick = { gymViewModel.setDifficulty(lvl) },
                                label = { Text(lvl.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Rest Period", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 45, 60, 90).forEach { sec ->
                            FilterChip(
                                selected = session.restPeriodSeconds == sec,
                                onClick = { gymViewModel.setRestPeriodSeconds(sec) },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Repetitions", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${session.repsCount} reps",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { gymViewModel.incrementReps(-1) },
                                modifier = Modifier.height(48.dp)
                            ) { Text("-1") }
                            Button(
                                onClick = { gymViewModel.incrementReps(1) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("add_rep_button")
                            ) { Text("+1") }
                            OutlinedButton(
                                onClick = { gymViewModel.incrementReps(5) },
                                modifier = Modifier.height(48.dp)
                            ) { Text("+5") }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Workout Timer", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = WalkTrackingService.formatDuration(session.workoutElapsedSeconds.toLong()),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = { gymViewModel.toggleWorkoutTimer() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("workout_timer_toggle")
                                ) {
                                    Icon(
                                        if (session.isWorkoutRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (session.isWorkoutRunning) "Pause" else "Start")
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Rest Timer", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = if (session.isResting) "${session.restRemainingSeconds}s"
                                    else "${session.restPeriodSeconds}s",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        if (session.isResting) gymViewModel.stopRestTimer()
                                        else gymViewModel.startRestTimer()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (session.isResting) "Stop" else "Rest")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { gymViewModel.resetSession() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                        Button(
                            onClick = {
                                val duration = session.workoutElapsedSeconds.coerceAtLeast(1).toLong()
                                mainViewModel.logWorkout(
                                    exerciseName = session.selectedExercise.name,
                                    difficulty = session.difficulty.key,
                                    repsCompleted = session.repsCount.toLong(),
                                    durationSeconds = duration,
                                    restSeconds = session.restPeriodSeconds.toLong()
                                )
                                gymViewModel.resetSession()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("log_workout_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Workout")
                        }
                    }
                }
            }

            // Custom Workout Schedules
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Custom Workout Schedules", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showNewPlanDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Plan")
                    }
                }
            }

            if (plans.isEmpty()) {
                item {
                    DayFlowCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                        Text(
                            text = "Create a custom weekly schedule (e.g., Monday Beginner Strength) to organize your routine.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                items(plans, key = { it.id }) { plan ->
                    DayFlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${plan.title} (${plan.dayOfWeek})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${plan.difficulty} • Rest ${plan.restSeconds}s • ${plan.exercises.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { mainViewModel.deleteWorkoutPlan(plan.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete plan")
                            }
                        }
                    }
                }
            }

            // Weekly Activity Report
            item {
                DayFlowCard {
                    Text("Weekly Workout Minutes", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    val weekKeys = last7DateKeys()
                    val byDate = workouts.groupBy { it.dateKey }
                    val chartData = weekKeys.map { dk ->
                        val label = dk.substring(5)
                        val mins = (byDate[dk]?.sumOf { it.durationSeconds } ?: 0L) / 60f
                        label to mins
                    }
                    WeeklyBarChart(values = chartData, unitSuffix = "m")
                }
            }

            item {
                Text("Workout History (${workouts.size})", style = MaterialTheme.typography.titleMedium)
            }

            items(workouts.take(15), key = { it.id }) { log ->
                DayFlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(log.exerciseName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${log.difficulty} • ${log.dateKey}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${log.repsCompleted} reps • ${WalkTrackingService.formatDuration(log.durationSeconds)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showNewPlanDialog) {
        var planTitle by remember { mutableStateOf("Morning Flow") }
        var dayOfWeek by remember { mutableStateOf("Monday") }
        var selectedExercises by remember { mutableStateOf(setOf("Push-ups", "Squats", "Planks")) }
        var difficulty by remember { mutableStateOf(DifficultyLevel.BEGINNER) }
        var restSec by remember { mutableStateOf(60L) }

        AlertDialog(
            onDismissRequest = { showNewPlanDialog = false },
            title = { Text("Create Workout Schedule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = planTitle,
                        onValueChange = { planTitle = it },
                        label = { Text("Schedule Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dayOfWeek,
                        onValueChange = { dayOfWeek = it },
                        label = { Text("Day of Week") },
                        singleLine = true
                    )
                    Text("Exercises:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExerciseLibrary.all.forEach { ex ->
                            val picked = selectedExercises.contains(ex.name)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedExercises = if (picked) selectedExercises - ex.name
                                    else selectedExercises + ex.name
                                },
                                label = { Text(ex.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DifficultyLevel.entries.forEach { d ->
                            FilterChip(
                                selected = difficulty == d,
                                onClick = { difficulty = d },
                                label = { Text(d.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (planTitle.isNotBlank() && selectedExercises.isNotEmpty()) {
                            mainViewModel.addWorkoutPlan(
                                title = planTitle,
                                dayOfWeek = dayOfWeek.ifBlank { "Daily" },
                                exercises = selectedExercises.toList(),
                                difficulty = difficulty.key,
                                restSeconds = restSec
                            )
                            showNewPlanDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlanDialog = false }) { Text("Cancel") }
            }
        )
    }
}
