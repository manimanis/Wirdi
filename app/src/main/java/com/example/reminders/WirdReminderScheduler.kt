package com.example.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import com.example.data.preferences.UserPreferences
import java.util.Calendar

/**
 * 100% offline local daily Wird reminder scheduler using AlarmManager.
 * Supports primary daily reminder and optional secondary end-of-day reminder.
 */
object WirdReminderScheduler {

    const val CHANNEL_ID = "wirdi_daily_reminders"
    const val EXTRA_IS_SECONDARY = "extra_is_secondary"
    private const val REQ_PRIMARY = 4101
    private const val REQ_SECONDARY = 4102

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun syncReminders(context: Context, prefs: UserPreferences) {
        ensureNotificationChannel(context)
        if (prefs.primaryReminderEnabled) {
            scheduleDailyAlarm(
                context = context,
                requestCode = REQ_PRIMARY,
                hour = prefs.primaryReminderHour,
                minute = prefs.primaryReminderMinute,
                isSecondary = false
            )
        } else {
            cancelAlarm(context, REQ_PRIMARY, false)
        }

        if (prefs.secondaryReminderEnabled) {
            scheduleDailyAlarm(
                context = context,
                requestCode = REQ_SECONDARY,
                hour = prefs.secondaryReminderHour,
                minute = prefs.secondaryReminderMinute,
                isSecondary = true
            )
        } else {
            cancelAlarm(context, REQ_SECONDARY, true)
        }
    }

    private fun scheduleDailyAlarm(
        context: Context,
        requestCode: Int,
        hour: Int,
        minute: Int,
        isSecondary: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context, requestCode, isSecondary)

        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerCal.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerCal.timeInMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerCal.timeInMillis,
                pendingIntent
            )
        }
    }

    private fun cancelAlarm(context: Context, requestCode: Int, isSecondary: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context, requestCode, isSecondary))
    }

    private fun buildPendingIntent(
        context: Context,
        requestCode: Int,
        isSecondary: Boolean
    ): PendingIntent {
        val intent = Intent(context, WirdReminderReceiver::class.java).apply {
            putExtra(EXTRA_IS_SECONDARY, isSecondary)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
