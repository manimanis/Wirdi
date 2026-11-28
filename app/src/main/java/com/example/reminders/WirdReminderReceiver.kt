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
import com.example.data.local.DailyWirdEntity
import com.example.data.local.QuranCatalogData
import com.example.data.local.WirdiDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.ArabicNormalizer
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

                val todayWird = fetchTodaysWird(context)

                // If secondary reminder, skip notification when today's Wird is already completed
                if (isSecondary && todayWird != null && todayWird.isCompleted) {
                    return@launch
                }

                showWirdNotification(
                    context = context,
                    isSecondary = isSecondary,
                    todayWird = todayWird,
                    isTest = false
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        suspend fun fetchTodaysWird(context: Context): DailyWirdEntity? {
            return runCatching {
                val db = WirdiDatabase.getInstance(context)
                val activePlan = db.khatmaDao().getActivePlan() ?: return null
                val today = HijriDateFormatter.todayEpochDay()
                val wirds = db.khatmaDao().getWirdsForPlan(activePlan.id)
                wirds.firstOrNull { it.scheduledDate == today }
                    ?: wirds.firstOrNull { !it.isCompleted }
            }.getOrNull()
        }

        fun showWirdNotification(
            context: Context,
            isSecondary: Boolean,
            todayWird: DailyWirdEntity?,
            isTest: Boolean = false
        ): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }

            WirdReminderScheduler.ensureNotificationChannel(context)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(WirdReminderScheduler.EXTRA_OPEN_TODAYS_WIRD, true)
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                if (isSecondary) 202 else 201,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val baseTitle = context.getString(
                if (isSecondary) R.string.reminder_secondary_title else R.string.reminder_title
            )
            val title = if (isTest) "تجربة التذكير: $baseTitle" else baseTitle

            val body = buildNotificationBody(context, isSecondary, todayWird)

            val notification = NotificationCompat.Builder(context, WirdReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(contentPendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(
                when {
                    isTest -> 4203
                    isSecondary -> 4202
                    else -> 4201
                },
                notification
            )
            return true
        }

        private fun buildNotificationBody(
            context: Context,
            isSecondary: Boolean,
            wird: DailyWirdEntity?
        ): String {
            if (wird == null) {
                return context.getString(
                    if (isSecondary) R.string.reminder_secondary_body else R.string.reminder_body
                )
            }
            val pagesCount = (wird.endPage - wird.startPage + 1).coerceAtLeast(1)
            val surahRange = QuranCatalogData.formatWirdSurahRange(wird.startPage, wird.endPage)
            val dayAr = ArabicNormalizer.toArabicDigits(wird.dayIndex)
            val startAr = ArabicNormalizer.toArabicDigits(wird.startPage)
            val endAr = ArabicNormalizer.toArabicDigits(wird.endPage)
            val countAr = ArabicNormalizer.toArabicDigits(pagesCount)

            return if (wird.isCompleted) {
                "مبارك إتمامك ورد اليوم (اليوم $dayAr)! يمكنك فتح مصحفك لمواصلة التلاوة أو المراجعة."
            } else if (isSecondary) {
                "تذكير قبل نهاية اليوم: ورد اليوم $dayAr ($surahRange • ص $startAr–$endAr، $countAr صفحة) بانتظارك."
            } else {
                "ورد اليوم $dayAr: $surahRange (ص $startAr–$endAr • $countAr صفحة). افتح مصحفك الآن وابدأ بخشوع."
            }
        }
    }
}

class BootReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
        if (intent.action !in validActions) return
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
