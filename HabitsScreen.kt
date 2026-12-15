package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.last7DateKeys
import com.example.data.model.todayDateKey
import com.example.i18n.LocalAppStrings
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LightPurple
import com.example.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HabitsScreen(
    mainViewModel: MainViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val habitsState by mainViewModel.habits.collectAsStateWithLifecycle()
    val habits = (habitsState as? UiState.Success)?.data.orEmpty()
    val todayKey = todayDateKey()
    val yesterdayKey = LocalDate.now().minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
    val weekKeys = remember { last7DateKeys() }

    var showNewHabitDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { DayFlowTopBar(title = strings.habitsTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewHabitDialog = true },
                containerColor = BrandPurple,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_habit_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create Habit")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Non-shaming Missed-Day Encouragement Banner
            item {
                Surface(
                    color = LightPurple.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = BrandPurple)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.missedDayEncouragement,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (habits.isEmpty()) {
                item {
                    DayFlowCard {
                        Text(
                            text = "Start with one tiny daily habit — like 10 minutes of reading, morning stretching, or 2 glasses of water.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { showNewHabitDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPurple)
                        ) {
                            Text("Create First Habit")
                        }
                    }
                }
            } else {
                items(habits, key = { it.id }) { habit ->
                    val doneToday = habit.completedDates.contains(todayKey)
                    val missedYesterday = !habit.completedDates.contains(yesterdayKey) && habit.completedDates.isNotEmpty()

                    DayFlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { mainViewModel.toggleHabitToday(habit, todayKey) },
                                modifier = Modifier.testTag("toggle_habit_${habit.id}")
                            ) {
                                Icon(
                                    imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Complete habit today",
                                    tint = if (doneToday) BrandPurple else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(habit.title, style = MaterialTheme.typography.titleMedium)
                                if (!habit.cue.isNullOrBlank()) {
                                    Text(
                                        text = "Cue: ${habit.cue}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = BrandPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${habit.currentStreak}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandPurple
                                    )
                                }
                            }
                            IconButton(onClick = { mainViewModel.deleteHabit(habit.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete habit")
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Weekly 7-day progress dots
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weekKeys.forEach { dk ->
                                val done = habit.completedDates.contains(dk)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (done) BrandPurple
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dk.takeLast(2),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (done) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Best streak: ${habit.bestStreak} days • Total check-ins: ${habit.completedDates.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (missedYesterday) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    mainViewModel.toggleHabitToday(habit, yesterdayKey, useGraceDay = true)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Missed yesterday? Use a gentle Grace Check-in")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewHabitDialog) {
        var title by remember { mutableStateOf("") }
        var cue by remember { mutableStateOf("") }
        var freq by remember { mutableStateOf("DAILY") }

        AlertDialog(
            onDismissRequest = { showNewHabitDialog = false },
            title = { Text("Create Habit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Habit Name") },
                        singleLine = true,
                        modifier = Modifier.testTag("habit_title_input")
                    )
                    OutlinedTextField(
                        value = cue,
                        onValueChange = { cue = it },
                        label = { Text("Daily Cue (e.g. After morning prayer/coffee)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAILY", "WEEKDAYS", "CUSTOM").forEach { f ->
                            FilterChip(
                                selected = freq == f,
                                onClick = { freq = f },
                                label = { Text(f) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            mainViewModel.addHabit(title, cue.ifBlank { null }, freq)
                            showNewHabitDialog = false
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.testTag("save_habit_button")
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewHabitDialog = false }) { Text("Cancel") }
            }
        )
    }
}
