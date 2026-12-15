package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    SOMALI("so", "Soomaali"),
    ARABIC("ar", "العربية");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ThemeMode(val value: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    companion object {
        fun fromValue(value: String): ThemeMode =
            entries.firstOrNull { it.value == value } ?: LIGHT
    }
}

enum class TaskCategory(val key: String, val label: String) {
    DAILY("DAILY", "Daily"),
    STUDY("STUDY", "Study"),
    GYM("GYM", "Gym"),
    PERSONAL("PERSONAL", "Personal");

    companion object {
        fun fromKey(key: String): TaskCategory =
            entries.firstOrNull { it.key == key } ?: DAILY
    }
}

enum class DifficultyLevel(val key: String, val label: String) {
    BEGINNER("BEGINNER", "Beginner"),
    INTERMEDIATE("INTERMEDIATE", "Intermediate"),
    ADVANCED("ADVANCED", "Advanced");

    companion object {
        fun fromKey(key: String): DifficultyLevel =
            entries.firstOrNull { it.key == key } ?: BEGINNER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Friend",
    val email: String? = null,
    val photoUrl: String? = null,
    val language: String = "en",
    val themeMode: String = "light",
    val dailyStepGoal: Long = 8000L,
    val dailyWaterGoalMl: Long = 2500L,
    val aiMemoryNotes: List<String> = emptyList(),
    val aiMemoryEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlannerTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String? = null,
    val category: String = "DAILY",
    val dateKey: String = todayDateKey(),
    val timeLabel: String? = null,
    val completed: Boolean = false,
    val aiSuggested: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val cue: String? = null,
    val frequency: String = "DAILY",
    val currentStreak: Long = 0L,
    val bestStreak: Long = 0L,
    val completedDates: List<String> = emptyList(),
    val graceDaysUsed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkoutLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val exerciseName: String = "",
    val difficulty: String = "BEGINNER",
    val repsCompleted: Long = 0L,
    val durationSeconds: Long = 0L,
    val restSeconds: Long = 45L,
    val notes: String? = null,
    val dateKey: String = todayDateKey(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkoutPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dayOfWeek: String = "Monday",
    val exercises: List<String> = emptyList(),
    val difficulty: String = "BEGINNER",
    val restSeconds: Long = 60L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HealthDailyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = todayDateKey(),
    val waterMl: Long = 0L,
    val sleepHours: Double = 0.0,
    val sleepSource: String = "MANUAL",
    val sensorSteps: Long = 0L,
    val manualSteps: Long = 0L,
    val wellnessNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FoodLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val foodName: String = "",
    val confirmedByUser: Boolean = false,
    val portionSize: String = "1 medium serving",
    val ingredients: List<String> = emptyList(),
    val estimatedCalories: Long = 0L,
    val estimatedProteinG: Long = 0L,
    val estimatedCarbsG: Long = 0L,
    val estimatedFatsG: Long = 0L,
    val notableNutrients: List<String> = emptyList(),
    val benefits: String = "",
    val mealSuggestion: String = "",
    val dateKey: String = todayDateKey(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalkSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = "WALK",
    val distanceKm: Double = 0.0,
    val durationSeconds: Long = 0L,
    val avgSpeedKmh: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val routePoints: List<String> = emptyList(),
    val dateKey: String = todayDateKey(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScannedDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "STUDY",
    val extractedText: String = "",
    val aiSummary: String = "",
    val dateKey: String = todayDateKey(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ExerciseGuide(
    val id: String,
    val name: String,
    val focusArea: String,
    val defaultReps: Int,
    val defaultDurationSec: Int,
    val beginnerSummary: String,
    val formSteps: List<String>,
    val breathingTip: String
)

object ExerciseLibrary {
    val all: List<ExerciseGuide> = listOf(
        ExerciseGuide(
            id = "pushups",
            name = "Push-ups",
            focusArea = "Chest, Shoulders & Arms",
            defaultReps = 10,
            defaultDurationSec = 60,
            beginnerSummary = "Build upper-body strength safely. Start on your knees or against a wall if standard push-ups feel heavy.",
            formSteps = listOf(
                "Place hands slightly wider than shoulder-width apart on a flat surface.",
                "Keep your body in a gentle straight line from head to heels (or knees).",
                "Lower your chest smoothly until elbows bend near 90 degrees, then press back up."
            ),
            breathingTip = "Inhale as you lower down, exhale steadily as you push up."
        ),
        ExerciseGuide(
            id = "squats",
            name = "Squats",
            focusArea = "Legs, Glutes & Core",
            defaultReps = 12,
            defaultDurationSec = 60,
            beginnerSummary = "Strengthens legs and balance for daily movement. Keep heels planted and knees comfortable.",
            formSteps = listOf(
                "Stand with feet shoulder-width apart and toes slightly turned out.",
                "Push hips back as if sitting into a chair while keeping your chest lifted.",
                "Press through your heels to stand back up smoothly."
            ),
            breathingTip = "Inhale on the way down, exhale as you stand up."
        ),
        ExerciseGuide(
            id = "planks",
            name = "Planks",
            focusArea = "Core & Posture",
            defaultReps = 1,
            defaultDurationSec = 30,
            beginnerSummary = "Supports spine stability and posture without fast impact. Start with 20–30 second holds.",
            formSteps = listOf(
                "Rest on your forearms and toes (or knees for a gentler start).",
                "Keep shoulders stacked directly above elbows and look gently at the floor.",
                "Brace your stomach lightly without holding your breath or letting hips sag."
            ),
            breathingTip = "Take slow, steady breaths throughout the entire hold."
        ),
        ExerciseGuide(
            id = "walking",
            name = "Brisk Walking",
            focusArea = "Cardio & Daily Energy",
            defaultReps = 1,
            defaultDurationSec = 900,
            beginnerSummary = "Low-impact cardiovascular movement that boosts mood, circulation, and endurance.",
            formSteps = listOf(
                "Stand tall with relaxed shoulders and gaze forward.",
                "Swing arms naturally at your sides and roll each step from heel to toe.",
                "Maintain a comfortable pace where you can still speak in short sentences."
            ),
            breathingTip = "Breathe rhythmically through nose and mouth."
        ),
        ExerciseGuide(
            id = "running",
            name = "Easy Running",
            focusArea = "Endurance & Heart Health",
            defaultReps = 1,
            defaultDurationSec = 600,
            beginnerSummary = "Start with alternating 1-minute light jogs and 2-minute walks to build stamina gradually.",
            formSteps = listOf(
                "Warm up with 3 minutes of easy walking before jogging.",
                "Take short, light strides landing softly beneath your hips.",
                "Keep shoulders relaxed and elbows bent around 90 degrees."
            ),
            breathingTip = "Keep an even breathing rhythm; slow down if you feel out of breath."
        ),
        ExerciseGuide(
            id = "lunges",
            name = "Forward Lunges",
            focusArea = "Quads, Glutes & Stability",
            defaultReps = 10,
            defaultDurationSec = 60,
            beginnerSummary = "Great for single-leg balance and hip mobility. Hold a wall or chair for support if needed.",
            formSteps = listOf(
                "Step one foot forward about two feet while keeping torso upright.",
                "Lower gently until both knees bend comfortably, keeping front knee over ankle.",
                "Push through the front heel to return to standing and switch sides."
            ),
            breathingTip = "Inhale as you step and lower, exhale as you push back."
        ),
        ExerciseGuide(
            id = "bridges",
            name = "Glute Bridges",
            focusArea = "Lower Back & Glutes",
            defaultReps = 12,
            defaultDurationSec = 60,
            beginnerSummary = "Gentle floor exercise that relieves desk posture stiffness and strengthens hips.",
            formSteps = listOf(
                "Lie on your back with knees bent and feet flat hip-width apart.",
                "Press feet into the floor and lift hips gently until body forms a line from knees to shoulders.",
                "Pause for one second at the top, then lower slowly."
            ),
            breathingTip = "Exhale as you lift hips, inhale as you lower down."
        )
    )
}

fun todayDateKey(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

fun last7DateKeys(): List<String> {
    val today = LocalDate.now()
    return (6 downTo 0).map { offset ->
        today.minusDays(offset.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }
}
