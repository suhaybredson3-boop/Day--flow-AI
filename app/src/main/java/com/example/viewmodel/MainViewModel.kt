package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FoodLog
import com.example.data.model.HabitItem
import com.example.data.model.HealthDailyLog
import com.example.data.model.PlannerTask
import com.example.data.model.ScannedDocument
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WalkSession
import com.example.data.model.WorkoutLog
import com.example.data.model.WorkoutPlan
import com.example.data.model.todayDateKey
import com.example.data.preferences.NotificationSettings
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.DayFlowRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: DayFlowRepository,
    private val prefs: UserPreferencesStore,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String?,
    initialPhotoUrl: String?
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName, initialEmail, initialPhotoUrl)
        }
    }

    private fun <T> Flow<T>.toUiState(tagLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", root)
                emit(UiState.Error(root.message ?: "Failed to load $tagLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("profile")

    val tasks: StateFlow<UiState<List<PlannerTask>>> =
        repository.observeTasks(currentUserId).toUiState("tasks")

    val habits: StateFlow<UiState<List<HabitItem>>> =
        repository.observeHabits(currentUserId).toUiState("habits")

    val workouts: StateFlow<UiState<List<WorkoutLog>>> =
        repository.observeWorkouts(currentUserId).toUiState("workouts")

    val workoutPlans: StateFlow<UiState<List<WorkoutPlan>>> =
        repository.observeWorkoutPlans(currentUserId).toUiState("workout_plans")

    val healthLogs: StateFlow<UiState<List<HealthDailyLog>>> =
        repository.observeHealthLogs(currentUserId).toUiState("health_logs")

    val foodLogs: StateFlow<UiState<List<FoodLog>>> =
        repository.observeFoodLogs(currentUserId).toUiState("food_logs")

    val walkSessions: StateFlow<UiState<List<WalkSession>>> =
        repository.observeWalkSessions(currentUserId).toUiState("walk_sessions")

    val scannedDocs: StateFlow<UiState<List<ScannedDocument>>> =
        repository.observeScannedDocs(currentUserId).toUiState("scanned_docs")

    val notificationSettings: StateFlow<NotificationSettings> =
        prefs.notificationSettingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = NotificationSettings()
        )

    private fun emitResult(result: Result<Unit>, successMsg: String? = null) {
        result.onSuccess {
            if (successMsg != null) _events.tryEmit(successMsg)
        }.onFailure { err ->
            _events.tryEmit(err.localizedMessage ?: "Action failed. Please try again.")
        }
    }

    // --- Profile & Preferences ---
    fun setLanguage(code: String) {
        viewModelScope.launch {
            prefs.setLanguage(code)
            emitResult(repository.updateUserPreferences(language = code))
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
            emitResult(repository.updateUserPreferences(themeMode = mode))
        }
    }

    fun updateGoals(stepGoal: Long, waterGoalMl: Long) {
        viewModelScope.launch {
            emitResult(
                repository.updateUserPreferences(
                    dailyStepGoal = stepGoal,
                    dailyWaterGoalMl = waterGoalMl
                ),
                "Daily goals updated"
            )
        }
    }

    fun setAiMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            emitResult(repository.updateUserPreferences(aiMemoryEnabled = enabled))
        }
    }

    fun addAiMemoryNote(note: String) {
        val current = (userProfile.value as? UiState.Success)?.data?.aiMemoryNotes.orEmpty()
        val trimmed = note.trim()
        if (trimmed.isEmpty()) return
        if (current.any { it.equals(trimmed, ignoreCase = true) }) {
            _events.tryEmit("Preference already remembered")
            return
        }
        val updated = (current + trimmed).takeLast(20)
        viewModelScope.launch {
            emitResult(repository.updateUserPreferences(aiMemoryNotes = updated), "Preference remembered")
        }
    }

    fun removeAiMemoryNote(note: String) {
        val current = (userProfile.value as? UiState.Success)?.data?.aiMemoryNotes.orEmpty()
        val updated = current.filterNot { it == note }
        viewModelScope.launch {
            emitResult(repository.updateUserPreferences(aiMemoryNotes = updated), "Preference removed")
        }
    }

    fun updateNotificationSettings(settings: NotificationSettings) {
        viewModelScope.launch {
            prefs.updateNotificationSettings(settings)
            _events.tryEmit("Reminder preferences saved")
        }
    }

    // --- Tasks ---
    fun addTask(
        title: String,
        notes: String?,
        category: String,
        dateKey: String,
        timeLabel: String?,
        aiSuggested: Boolean = false
    ) {
        viewModelScope.launch {
            emitResult(
                repository.addTask(title, notes, category, dateKey, timeLabel, aiSuggested),
                "Task saved"
            )
        }
    }

    fun updateTask(
        taskId: String,
        title: String,
        notes: String?,
        category: String,
        dateKey: String,
        timeLabel: String?,
        completed: Boolean
    ) {
        viewModelScope.launch {
            emitResult(
                repository.updateTask(taskId, title, notes, category, dateKey, timeLabel, completed),
                "Task updated"
            )
        }
    }

    fun toggleTask(taskId: String, completed: Boolean) {
        viewModelScope.launch {
            emitResult(repository.toggleTaskCompleted(taskId, completed))
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            emitResult(repository.deleteTask(taskId), "Task deleted")
        }
    }

    // --- Habits ---
    fun addHabit(title: String, cue: String?, frequency: String) {
        viewModelScope.launch {
            emitResult(repository.addHabit(title, cue, frequency), "Habit created")
        }
    }

    fun toggleHabitToday(habit: HabitItem, dateKey: String = todayDateKey(), useGraceDay: Boolean = false) {
        val isDone = habit.completedDates.contains(dateKey)
        viewModelScope.launch {
            emitResult(repository.updateHabitCompletion(habit, dateKey, !isDone, useGraceDay))
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            emitResult(repository.deleteHabit(habitId), "Habit removed")
        }
    }

    // --- Health ---
    fun addWater(deltaMl: Long) {
        viewModelScope.launch {
            emitResult(repository.upsertHealthLog(waterDeltaMl = deltaMl), "+${deltaMl}ml water logged")
        }
    }

    fun logSleep(hours: Double) {
        viewModelScope.launch {
            emitResult(repository.upsertHealthLog(sleepHours = hours), "Sleep logged")
        }
    }

    fun syncSensorSteps(steps: Long) {
        if (steps <= 0L) return
        viewModelScope.launch {
            repository.upsertHealthLog(sensorSteps = steps)
        }
    }

    fun addManualSteps(steps: Long) {
        if (steps <= 0L) return
        viewModelScope.launch {
            emitResult(repository.upsertHealthLog(manualStepsDelta = steps), "+$steps manual steps added")
        }
    }

    fun saveWellnessNote(note: String) {
        viewModelScope.launch {
            emitResult(repository.upsertHealthLog(wellnessNote = note), "Wellness note saved")
        }
    }

    // --- Workouts & Plans ---
    fun logWorkout(
        exerciseName: String,
        difficulty: String,
        repsCompleted: Long,
        durationSeconds: Long,
        restSeconds: Long,
        notes: String? = null
    ) {
        viewModelScope.launch {
            emitResult(
                repository.addWorkoutLog(exerciseName, difficulty, repsCompleted, durationSeconds, restSeconds, notes),
                "Workout logged!"
            )
        }
    }

    fun addWorkoutPlan(
        title: String,
        dayOfWeek: String,
        exercises: List<String>,
        difficulty: String,
        restSeconds: Long
    ) {
        viewModelScope.launch {
            emitResult(
                repository.addWorkoutPlan(title, dayOfWeek, exercises, difficulty, restSeconds),
                "Custom workout schedule saved"
            )
        }
    }

    fun deleteWorkoutPlan(planId: String) {
        viewModelScope.launch {
            emitResult(repository.deleteWorkoutPlan(planId), "Workout plan deleted")
        }
    }

    // --- Food Logs ---
    fun saveFoodLog(food: FoodLog) {
        viewModelScope.launch {
            emitResult(repository.addFoodLog(food), "Meal saved to food history")
        }
    }

    fun deleteFoodLog(foodId: String) {
        viewModelScope.launch {
            emitResult(repository.deleteFoodLog(foodId), "Food entry deleted")
        }
    }

    // --- Walk Sessions ---
    fun saveWalkSession(
        mode: String,
        distanceKm: Double,
        durationSeconds: Long,
        avgSpeedKmh: Double,
        maxSpeedKmh: Double,
        routePoints: List<String>
    ) {
        viewModelScope.launch {
            emitResult(
                repository.addWalkSession(mode, distanceKm, durationSeconds, avgSpeedKmh, maxSpeedKmh, routePoints),
                "Walk/run session saved"
            )
        }
    }

    // --- Smart Camera Docs ---
    fun saveScannedDoc(title: String, category: String, extractedText: String, aiSummary: String) {
        viewModelScope.launch {
            emitResult(
                repository.addScannedDocument(title, category, extractedText, aiSummary),
                "Document saved"
            )
        }
    }

    fun deleteScannedDoc(docId: String) {
        viewModelScope.launch {
            emitResult(repository.deleteScannedDocument(docId), "Document deleted")
        }
    }

    // --- Export & Deletion ---
    fun exportData(onReady: (String) -> Unit) {
        viewModelScope.launch {
            repository.exportAllUserDataJson()
                .onSuccess { onReady(it) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Export failed") }
        }
    }

    fun deleteAllMyData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
                .onSuccess {
                    prefs.clearAll()
                    _events.tryEmit("All account records deleted")
                    onComplete()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Deletion failed") }
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
