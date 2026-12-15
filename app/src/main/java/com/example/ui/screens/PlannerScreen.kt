package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PlannerTask
import com.example.data.model.TaskCategory
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.todayDateKey
import com.example.i18n.LocalAppStrings
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.theme.BrandPurple
import com.example.viewmodel.AiAssistantViewModel
import com.example.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun PlannerScreen(
    mainViewModel: MainViewModel,
    aiViewModel: AiAssistantViewModel,
    onOpenHabits: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
    val tasksState by mainViewModel.tasks.collectAsStateWithLifecycle()
    val allTasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val scheduleState by aiViewModel.scheduleState.collectAsStateWithLifecycle()

    var selectedDate by remember { mutableStateOf(todayDateKey()) }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingTask by remember { mutableStateOf<PlannerTask?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var showAiScheduleDialog by remember { mutableStateOf(false) }

    val calendarDays = remember {
        val today = LocalDate.now()
        (-2L..6L).map { offset ->
            val d = today.plusDays(offset)
            Triple(
                d.format(DateTimeFormatter.ISO_LOCAL_DATE),
                d.format(DateTimeFormatter.ofPattern("EEE")),
                d.dayOfMonth.toString()
            )
        }
    }

    val filteredTasks = allTasks.filter { task ->
        task.dateKey == selectedDate && (selectedCategory == "ALL" || task.category == selectedCategory)
    }

    Scaffold(
        topBar = {
            DayFlowTopBar(
                title = strings.navPlanner,
                actions = {
                    TextButton(onClick = onOpenHabits) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.habitsTitle)
                    }
                    TextButton(
                        onClick = { showAiScheduleDialog = true },
                        modifier = Modifier.testTag("open_ai_schedule_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.aiSchedule)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showTaskDialog = true
                },
                containerColor = BrandPurple,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_task_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addTask)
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
            // Weekly Calendar Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    calendarDays.forEach { (dateKey, dayName, dayNum) ->
                        val isSelected = dateKey == selectedDate
                        Surface(
                            onClick = { selectedDate = dateKey },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) BrandPurple else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.width(56.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = dayNum,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Category Filter Chips (Daily, Study, Gym, Personal)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                        label = { Text("All") }
                    )
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.key,
                            onClick = { selectedCategory = cat.key },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    DayFlowCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                        Text(strings.noTasksToday, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = { showAiScheduleDialog = true }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate AI Schedule for $selectedDate")
                        }
                    }
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    DayFlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { mainViewModel.toggleTask(task.id, !task.completed) }) {
                                Icon(
                                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle task",
                                    tint = if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { mainViewModel.toggleTask(task.id, !task.completed) }
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else null
                                )
                                val meta = buildString {
                                    append(task.category)
                                    if (!task.timeLabel.isNullOrBlank()) append(" • ${task.timeLabel}")
                                    if (task.aiSuggested) append(" • AI")
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (!task.notes.isNullOrBlank()) {
                                    Text(
                                        text = task.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    editingTask = task
                                    showTaskDialog = true
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit task")
                            }
                            IconButton(onClick = { mainViewModel.deleteTask(task.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete task")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            initialTask = editingTask,
            defaultDateKey = selectedDate,
            onDismiss = { showTaskDialog = false },
            onSave = { title, notes, category, dateKey, timeLabel ->
                val cur = editingTask
                if (cur == null) {
                    mainViewModel.addTask(title, notes, category, dateKey, timeLabel)
                } else {
                    mainViewModel.updateTask(cur.id, title, notes, category, dateKey, timeLabel, cur.completed)
                }
                showTaskDialog = false
            }
        )
    }

    if (showAiScheduleDialog) {
        var goalInput by remember {
            mutableStateOf("Study 2 hours, 30 min gym workout, evening reading, and hydration breaks")
        }
        AlertDialog(
            onDismissRequest = {
                aiViewModel.clearScheduleSuggestions()
                showAiScheduleDialog = false
            },
            title = { Text("AI-Assisted Scheduling") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        label = { Text("Describe your goals for $selectedDate") },
                        minLines = 2,
                        maxLines = 4
                    )
                    Button(
                        onClick = { aiViewModel.generateSchedule(goalInput, profile.language) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Suggest Schedule")
                    }

                    when (val st = scheduleState) {
                        is UiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Building schedule...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is UiState.Error -> {
                            Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        is UiState.Success -> {
                            st.data.forEach { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text("${item.timeLabel} • ${item.title}", style = MaterialTheme.typography.labelLarge)
                                        Text("${item.category}: ${item.notes}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        null -> Unit
                    }
                }
            },
            confirmButton = {
                val items = (scheduleState as? UiState.Success)?.data
                if (!items.isNullOrEmpty()) {
                    Button(
                        onClick = {
                            items.forEach { s ->
                                mainViewModel.addTask(
                                    title = s.title,
                                    notes = s.notes,
                                    category = s.category,
                                    dateKey = selectedDate,
                                    timeLabel = s.timeLabel,
                                    aiSuggested = true
                                )
                            }
                            aiViewModel.clearScheduleSuggestions()
                            showAiScheduleDialog = false
                        }
                    ) { Text("Add All to Planner") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        aiViewModel.clearScheduleSuggestions()
                        showAiScheduleDialog = false
                    }
                ) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun TaskEditorDialog(
    initialTask: PlannerTask?,
    defaultDateKey: String,
    onDismiss: () -> Unit,
    onSave: (String, String?, String, String, String?) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    var notes by remember { mutableStateOf(initialTask?.notes.orEmpty()) }
    var category by remember { mutableStateOf(initialTask?.category ?: "DAILY") }
    var dateKey by remember { mutableStateOf(initialTask?.dateKey ?: defaultDateKey) }
    var timeLabel by remember { mutableStateOf(initialTask?.timeLabel.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTask == null) "New Task" else "Edit Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title") },
                    singleLine = true,
                    modifier = Modifier.testTag("task_title_input")
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Time (e.g. 09:30 AM)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.key,
                            onClick = { category = cat.key },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeDate = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) dateKey else defaultDateKey
                    if (title.isNotBlank()) {
                        onSave(title, notes.ifBlank { null }, category, safeDate, timeLabel.ifBlank { null })
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_task_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
