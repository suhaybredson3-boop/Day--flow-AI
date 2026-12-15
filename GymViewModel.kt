package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExerciseGuide
import com.example.data.model.ExerciseLibrary
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class GymSessionUiState(
    val selectedExercise: ExerciseGuide = ExerciseLibrary.all.first(),
    val difficulty: DifficultyLevel = DifficultyLevel.BEGINNER,
    val restPeriodSeconds: Int = 45,
    val repsCount: Int = 0,
    val workoutElapsedSeconds: Int = 0,
    val isWorkoutRunning: Boolean = false,
    val restRemainingSeconds: Int = 0,
    val isResting: Boolean = false
)

class GymViewModel : ViewModel() {

    private val _state = MutableStateFlow(GymSessionUiState())
    val state: StateFlow<GymSessionUiState> = _state.asStateFlow()

    private var workoutTimerJob: Job? = null
    private var restTimerJob: Job? = null

    fun selectExercise(exercise: ExerciseGuide) {
        stopWorkoutTimer()
        stopRestTimer()
        _state.value = _state.value.copy(
            selectedExercise = exercise,
            repsCount = 0,
            workoutElapsedSeconds = 0,
            isWorkoutRunning = false,
            restRemainingSeconds = 0,
            isResting = false
        )
    }

    // Difficulty and rest are strictly user-controlled (never auto-escalated).
    fun setDifficulty(level: DifficultyLevel) {
        _state.value = _state.value.copy(difficulty = level)
    }

    fun setRestPeriodSeconds(seconds: Int) {
        _state.value = _state.value.copy(restPeriodSeconds = seconds.coerceIn(15, 300))
    }

    fun incrementReps(delta: Int = 1) {
        val next = (_state.value.repsCount + delta).coerceIn(0, 5000)
        _state.value = _state.value.copy(repsCount = next)
    }

    fun toggleWorkoutTimer() {
        if (_state.value.isWorkoutRunning) {
            stopWorkoutTimer()
        } else {
            startWorkoutTimer()
        }
    }

    private fun startWorkoutTimer() {
        workoutTimerJob?.cancel()
        _state.value = _state.value.copy(isWorkoutRunning = true)
        workoutTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _state.value = _state.value.copy(
                    workoutElapsedSeconds = _state.value.workoutElapsedSeconds + 1
                )
            }
        }
    }

    fun stopWorkoutTimer() {
        workoutTimerJob?.cancel()
        workoutTimerJob = null
        _state.value = _state.value.copy(isWorkoutRunning = false)
    }

    fun startRestTimer() {
        restTimerJob?.cancel()
        val initial = _state.value.restPeriodSeconds
        _state.value = _state.value.copy(isResting = true, restRemainingSeconds = initial)
        restTimerJob = viewModelScope.launch {
            while (isActive && _state.value.restRemainingSeconds > 0) {
                delay(1000L)
                val next = (_state.value.restRemainingSeconds - 1).coerceAtLeast(0)
                _state.value = _state.value.copy(
                    restRemainingSeconds = next,
                    isResting = next > 0
                )
            }
        }
    }

    fun stopRestTimer() {
        restTimerJob?.cancel()
        restTimerJob = null
        _state.value = _state.value.copy(isResting = false, restRemainingSeconds = 0)
    }

    fun resetSession() {
        stopWorkoutTimer()
        stopRestTimer()
        _state.value = _state.value.copy(
            repsCount = 0,
            workoutElapsedSeconds = 0
        )
    }

    override fun onCleared() {
        super.onCleared()
        workoutTimerJob?.cancel()
        restTimerJob?.cancel()
    }
}
