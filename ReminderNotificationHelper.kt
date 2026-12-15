package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.NotificationSettings
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object ReminderNotificationHelper {
    const val CHANNEL_REMINDERS = "dayflow_reminders"
    const val CHANNEL_GPS = "dayflow_gps_tracking"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Daily Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Tasks, workouts, hydration, study, habit, and sleep reminders"
        }
        val gpsChannel = NotificationChannel(
            CHANNEL_GPS,
            "Walk & Run Tracking",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active foreground GPS walk and run tracking"
        }
        nm.createNotificationChannel(reminderChannel)
        nm.createNotificationChannel(gpsChannel)
    }

    fun isInQuietHours(settings: NotificationSettings, now: LocalTime = LocalTime.now()): Boolean {
        if (!settings.quietHoursEnabled) return false
        val hour = now.hour
        val start = settings.quietStartHour
        val end = settings.quietEndHour
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun scheduleAllReminders(context: Context, settings: NotificationSettings) {
        ensureChannels(context)
        val wm = WorkManager.getInstance(context)

        // Water reminder periodic worker
        if (settings.waterEnabled) {
            val waterWork = PeriodicWorkRequestBuilder<ReminderWorker>(
                settings.waterIntervalHours.toLong().coerceAtLeast(1L),
                TimeUnit.HOURS
            )
                .setInputData(workDataOf(ReminderWorker.KEY_CATEGORY to "water"))
                .build()
            wm.enqueueUniquePeriodicWork(
                "dayflow_water_reminder",
                ExistingPeriodicWorkPolicy.UPDATE,
                waterWork
            )
        } else {
            wm.cancelUniqueWork("dayflow_water_reminder")
        }

        // Daily check-in worker (tasks, habits, workout, study, sleep)
        val dailyWork = PeriodicWorkRequestBuilder<ReminderWorker>(4L, TimeUnit.HOURS)
            .setInputData(workDataOf(ReminderWorker.KEY_CATEGORY to "routine"))
            .build()
        wm.enqueueUniquePeriodicWork(
            "dayflow_routine_reminder",
            ExistingPeriodicWorkPolicy.UPDATE,
            dailyWork
        )
    }
}
