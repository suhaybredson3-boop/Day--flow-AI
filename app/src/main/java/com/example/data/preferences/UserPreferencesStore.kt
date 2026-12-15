package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.todayDateKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dayFlowDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dayflow_preferences"
)

data class NotificationSettings(
    val tasksEnabled: Boolean = true,
    val workoutEnabled: Boolean = true,
    val waterEnabled: Boolean = true,
    val studyEnabled: Boolean = true,
    val habitEnabled: Boolean = true,
    val sleepEnabled: Boolean = true,
    val waterIntervalHours: Int = 2,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7
)

data class StepBaselineState(
    val dateKey: String = todayDateKey(),
    val baselineCumulativeSteps: Long = -1L,
    val todaySensorSteps: Long = 0L
)

class UserPreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.dayFlowDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val TASKS_REMINDER = booleanPreferencesKey("tasks_reminder")
        val WORKOUT_REMINDER = booleanPreferencesKey("workout_reminder")
        val WATER_REMINDER = booleanPreferencesKey("water_reminder")
        val STUDY_REMINDER = booleanPreferencesKey("study_reminder")
        val HABIT_REMINDER = booleanPreferencesKey("habit_reminder")
        val SLEEP_REMINDER = booleanPreferencesKey("sleep_reminder")
        val WATER_INTERVAL_HOURS = intPreferencesKey("water_interval_hours")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
        val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
        val STEP_BASELINE_DATE = stringPreferencesKey("step_baseline_date")
        val STEP_BASELINE_VALUE = longPreferencesKey("step_baseline_value")
        val STEP_TODAY_SENSOR = longPreferencesKey("step_today_sensor")
        val LAST_NOTIFIED_PREFIX = "last_notified_"
    }

    val themeModeFlow: Flow<String> = dataStore.data.map { it[Keys.THEME_MODE] ?: "light" }
    val languageFlow: Flow<String> = dataStore.data.map { it[Keys.LANGUAGE] ?: "en" }

    val notificationSettingsFlow: Flow<NotificationSettings> = dataStore.data.map { prefs ->
        NotificationSettings(
            tasksEnabled = prefs[Keys.TASKS_REMINDER] ?: true,
            workoutEnabled = prefs[Keys.WORKOUT_REMINDER] ?: true,
            waterEnabled = prefs[Keys.WATER_REMINDER] ?: true,
            studyEnabled = prefs[Keys.STUDY_REMINDER] ?: true,
            habitEnabled = prefs[Keys.HABIT_REMINDER] ?: true,
            sleepEnabled = prefs[Keys.SLEEP_REMINDER] ?: true,
            waterIntervalHours = prefs[Keys.WATER_INTERVAL_HOURS] ?: 2,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: true,
            quietStartHour = prefs[Keys.QUIET_START_HOUR] ?: 22,
            quietEndHour = prefs[Keys.QUIET_END_HOUR] ?: 7
        )
    }

    val stepBaselineFlow: Flow<StepBaselineState> = dataStore.data.map { prefs ->
        StepBaselineState(
            dateKey = prefs[Keys.STEP_BASELINE_DATE] ?: todayDateKey(),
            baselineCumulativeSteps = prefs[Keys.STEP_BASELINE_VALUE] ?: -1L,
            todaySensorSteps = prefs[Keys.STEP_TODAY_SENSOR] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setLanguage(code: String) {
        dataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun updateNotificationSettings(settings: NotificationSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.TASKS_REMINDER] = settings.tasksEnabled
            prefs[Keys.WORKOUT_REMINDER] = settings.workoutEnabled
            prefs[Keys.WATER_REMINDER] = settings.waterEnabled
            prefs[Keys.STUDY_REMINDER] = settings.studyEnabled
            prefs[Keys.HABIT_REMINDER] = settings.habitEnabled
            prefs[Keys.SLEEP_REMINDER] = settings.sleepEnabled
            prefs[Keys.WATER_INTERVAL_HOURS] = settings.waterIntervalHours.coerceIn(1, 8)
            prefs[Keys.QUIET_HOURS_ENABLED] = settings.quietHoursEnabled
            prefs[Keys.QUIET_START_HOUR] = settings.quietStartHour.coerceIn(0, 23)
            prefs[Keys.QUIET_END_HOUR] = settings.quietEndHour.coerceIn(0, 23)
        }
    }

    suspend fun getNotificationSettings(): NotificationSettings = notificationSettingsFlow.first()

    /**
     * Updates today's step count from hardware TYPE_STEP_COUNTER without double-counting
     * across app restarts or device reboots.
     */
    suspend fun updateSensorStepReading(cumulativeHardwareSteps: Long): Long {
        val today = todayDateKey()
        var computedToday = 0L
        dataStore.edit { prefs ->
            val savedDate = prefs[Keys.STEP_BASELINE_DATE] ?: ""
            val savedBaseline = prefs[Keys.STEP_BASELINE_VALUE] ?: -1L
            val savedToday = prefs[Keys.STEP_TODAY_SENSOR] ?: 0L

            if (savedDate != today || savedBaseline < 0L) {
                prefs[Keys.STEP_BASELINE_DATE] = today
                prefs[Keys.STEP_BASELINE_VALUE] = cumulativeHardwareSteps
                prefs[Keys.STEP_TODAY_SENSOR] = 0L
                computedToday = 0L
            } else if (cumulativeHardwareSteps < savedBaseline) {
                // Device rebooted: cumulative counter reset to 0; preserve previously accumulated steps
                prefs[Keys.STEP_BASELINE_VALUE] = 0L
                computedToday = savedToday + cumulativeHardwareSteps
                prefs[Keys.STEP_TODAY_SENSOR] = computedToday
            } else {
                computedToday = (cumulativeHardwareSteps - savedBaseline).coerceAtLeast(savedToday)
                prefs[Keys.STEP_TODAY_SENSOR] = computedToday
            }
        }
        return computedToday
    }

    suspend fun getLastNotifiedMillis(category: String): Long {
        val key = longPreferencesKey("${Keys.LAST_NOTIFIED_PREFIX}$category")
        return dataStore.data.first()[key] ?: 0L
    }

    suspend fun markNotifiedNow(category: String, nowMillis: Long) {
        val key = longPreferencesKey("${Keys.LAST_NOTIFIED_PREFIX}$category")
        dataStore.edit { it[key] = nowMillis }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
