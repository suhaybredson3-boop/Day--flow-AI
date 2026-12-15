package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.preferences.UserPreferencesStore
import java.time.LocalTime

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesStore(applicationContext)
        val settings = prefs.getNotificationSettings()
        if (ReminderNotificationHelper.isInQuietHours(settings)) {
            return Result.success()
        }

        val category = inputData.getString(KEY_CATEGORY) ?: "routine"
        val nowMillis = System.currentTimeMillis()
        val hour = LocalTime.now().hour

        when (category) {
            "water" -> {
                if (!settings.waterEnabled) return Result.success()
                val last = prefs.getLastNotifiedMillis("water")
                val minGap = settings.waterIntervalHours * 55L * 60L * 1000L
                if (nowMillis - last < minGap) return Result.success()
                ReminderNotificationHelper.showNotification(
                    applicationContext,
                    2001,
                    "Hydration Check-In",
                    "Take a moment for a glass of water to stay refreshed."
                )
                prefs.markNotifiedNow("water", nowMillis)
            }
            else -> {
                val (subCat, title, body, id, enabled) = when (hour) {
                    in 7..11 -> Quint("tasks", "Morning Planner", "Review today's tasks and start with one small step.", 2002, settings.tasksEnabled)
                    in 12..15 -> Quint("study", "Focus & Study Session", "Ready for a focused study block? Check your planner.", 2003, settings.studyEnabled)
                    in 16..19 -> Quint("workout", "Movement & Habits", "Time for a quick walk, stretch, or habit check-in.", 2004, settings.workoutEnabled || settings.habitEnabled)
                    in 20..23 -> Quint("sleep", "Wind Down Routine", "Log your water and prepare for restful sleep tonight.", 2005, settings.sleepEnabled)
                    else -> return Result.success()
                }
                if (!enabled) return Result.success()
                val last = prefs.getLastNotifiedMillis(subCat)
                // Prevent repeated notifications within 3.5 hours
                if (nowMillis - last < 3 * 60 * 60 * 1000L) return Result.success()
                ReminderNotificationHelper.showNotification(applicationContext, id, title, body)
                prefs.markNotifiedNow(subCat, nowMillis)
            }
        }
        return Result.success()
    }

    private data class Quint(
        val cat: String,
        val title: String,
        val body: String,
        val id: Int,
        val enabled: Boolean
    )

    companion object {
        const val KEY_CATEGORY = "category"
    }
}
