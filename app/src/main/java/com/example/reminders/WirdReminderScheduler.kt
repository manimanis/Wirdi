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
import com.example.domain.ArabicNormalizer
import java.util.Calendar

/**
 * 100% offline local daily Wird reminder scheduler using AlarmManager.
 * Supports primary daily reminder at any user-selected hour/minute and optional
 * secondary end-of-day reminder, with full Doze-mode and reboot persistence.
 */
object WirdReminderScheduler {

    const val CHANNEL_ID = "wirdi_daily_reminders_v2"
    const val EXTRA_IS_SECONDARY = "extra_is_secondary"
    const val EXTRA_OPEN_TODAYS_WIRD = "extra_open_todays_wird"
    private const val REQ_PRIMARY = 4101
    private const val REQ_SECONDARY = 4102

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
                enableVibration(true)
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

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val triggerCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return triggerCal.timeInMillis
    }

    fun formatArabicTime12h(hour: Int, minute: Int): String {
        val clampedH = hour.coerceIn(0, 23)
        val clampedM = minute.coerceIn(0, 59)
        val isPm = clampedH >= 12
        val hour12 = when {
            clampedH == 0 -> 12
            clampedH > 12 -> clampedH - 12
            else -> clampedH
        }
        val period = if (isPm) "م" else "ص"
        val hStr = hour12.toString().padStart(2, '0')
        val mStr = clampedM.toString().padStart(2, '0')
        return "${ArabicNormalizer.toArabicDigits("$hStr:$mStr")} $period"
    }

    fun formatNextReminderSummaryAr(hour: Int, minute: Int): String {
        val now = System.currentTimeMillis()
        val next = computeNextTriggerMillis(hour, minute, now)
        val diffMinutes = ((next - now) / 60_000L).coerceAtLeast(1L)
        val hours = (diffMinutes / 60L).toInt()
        val mins = (diffMinutes % 60L).toInt()
        val remaining = when {
            hours > 0 && mins > 0 ->
                "بعد ${ArabicNormalizer.toArabicDigits(hours)} س و ${ArabicNormalizer.toArabicDigits(mins)} د"
            hours > 0 ->
                "بعد ${ArabicNormalizer.toArabicDigits(hours)} ساعة"
            else ->
                "بعد ${ArabicNormalizer.toArabicDigits(mins)} دقيقة"
        }
        val nowCal = Calendar.getInstance().apply { timeInMillis = now }
        val nextCal = Calendar.getInstance().apply { timeInMillis = next }
        val dayWord = if (nowCal.get(Calendar.DAY_OF_YEAR) == nextCal.get(Calendar.DAY_OF_YEAR)) "اليوم" else "غداً"
        return "$dayWord الساعة ${formatArabicTime12h(hour, minute)} ($remaining)"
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
        val triggerAtMillis = computeNextTriggerMillis(hour, minute)

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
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
