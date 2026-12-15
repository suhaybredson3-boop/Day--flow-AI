package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExerciseLibrary
import com.example.data.preferences.NotificationSettings
import com.example.data.preferences.UserPreferencesStore
import com.example.i18n.stringsForLanguage
import com.example.notifications.ReminderNotificationHelper
import com.example.viewmodel.GymViewModel
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DayFlowRobolectricTest {

    @Test
    fun `quiet hours handles overnight window accurately`() {
        val overnight = NotificationSettings(
            quietHoursEnabled = true,
            quietStartHour = 22,
            quietEndHour = 7
        )
        assertTrue(ReminderNotificationHelper.isInQuietHours(overnight, LocalTime.of(23, 30)))
        assertTrue(ReminderNotificationHelper.isInQuietHours(overnight, LocalTime.of(6, 15)))
        assertFalse(ReminderNotificationHelper.isInQuietHours(overnight, LocalTime.of(12, 0)))

        val disabled = overnight.copy(quietHoursEnabled = false)
        assertFalse(ReminderNotificationHelper.isInQuietHours(disabled, LocalTime.of(23, 30)))
    }

    @Test
    fun `step sensor baseline prevents double counting across readings and reboots`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesStore(context)
        prefs.clearAll()

        // First hardware reading establishes today's baseline
        val initial = prefs.updateSensorStepReading(10_000L)
        assertEquals(0L, initial)

        // Incremental delta +350
        val second = prefs.updateSensorStepReading(10_350L)
        assertEquals(350L, second)

        // Same reading again must not double-count
        val repeated = prefs.updateSensorStepReading(10_350L)
        assertEquals(350L, repeated)

        // Reboot resets hardware counter to lower number -> preserves today's 350 and adds new steps
        val afterReboot = prefs.updateSensorStepReading(120L)
        assertEquals(470L, afterReboot)
    }

    @Test
    fun `localization returns Somali, Arabic, and English strings`() {
        val en = stringsForLanguage("en")
        val so = stringsForLanguage("so")
        val ar = stringsForLanguage("ar")

        assertEquals("DAYFLOW AI", en.appName)
        assertEquals("Hoyga", so.navHome)
        assertEquals("الرئيسية", ar.navHome)
        assertTrue(so.tagline.isNotBlank())
        assertTrue(ar.tagline.isNotBlank())
    }

    @Test
    fun `gym viewmodel keeps user selected difficulty and rest period`() {
        val vm = GymViewModel()
        vm.setDifficulty(DifficultyLevel.BEGINNER)
        vm.setRestPeriodSeconds(60)
        vm.incrementReps(10)

        assertEquals(DifficultyLevel.BEGINNER, vm.state.value.difficulty)
        assertEquals(60, vm.state.value.restPeriodSeconds)
        assertEquals(10, vm.state.value.repsCount)

        // Switching exercise resets reps/timers but never auto-escalates difficulty
        vm.selectExercise(ExerciseLibrary.all[1])
        assertEquals(0, vm.state.value.repsCount)
        assertEquals(DifficultyLevel.BEGINNER, vm.state.value.difficulty)
        assertEquals(60, vm.state.value.restPeriodSeconds)
    }
}
