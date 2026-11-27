package com.example.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.WirdiDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.HijriDateFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WirdReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val isSecondary = intent.getBooleanExtra(WirdReminderScheduler.EXTRA_IS_SECONDARY, false)
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefsRepo = UserPreferencesRepository(context)
                val prefs = prefsRepo.getCurrent()

                // Re-schedule for tomorrow to keep daily recurrence reliable across Doze mode
                WirdReminderScheduler.syncReminders(context, prefs)

                // If secondary reminder, skip notification when today's Wird is already completed
                if (isSecondary) {
                    val db = WirdiDatabase.getInstance(context)
                    val activePlan = db.khatmaDao().getActivePlan()
                    if (activePlan != null) {
                        val today = HijriDateFormatter.todayEpochDay()
                        val wirds = db.khatmaDao().getWirdsForPlan(activePlan.id)
                        val todayWird = wirds.firstOrNull { it.scheduledDate == today }
                        if (todayWird != null && todayWird.isCompleted) {
                            return@launch
                        }
                    }
                }

                showNotification(context, isSecondary)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, isSecondary: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        WirdReminderScheduler.ensureNotificationChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            if (isSecondary) 202 else 201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(
            if (isSecondary) R.string.reminder_secondary_title else R.string.reminder_title
        )
        val body = context.getString(
            if (isSecondary) R.string.reminder_secondary_body else R.string.reminder_body
        )

        val notification = NotificationCompat.Builder(context, WirdReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(
            if (isSecondary) 4202 else 4201,
            notification
        )
    }
}

class BootReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context).getCurrent()
                WirdReminderScheduler.syncReminders(context, prefs)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
