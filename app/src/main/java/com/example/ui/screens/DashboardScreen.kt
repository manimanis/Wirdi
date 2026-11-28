package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.DailyWirdEntity
import com.example.data.local.QuranCatalogData
import com.example.domain.ArabicNormalizer
import com.example.domain.HijriDateFormatter
import com.example.domain.SplitMode
import com.example.domain.WirdPlannerEngine
import com.example.reminders.WirdReminderScheduler
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.KhatmaProgressRing
import com.example.ui.components.RubElHizbEmblem
import com.example.ui.components.WirdiTimePickerDialog
import com.example.ui.theme.LocalWirdiColors
import com.example.ui.theme.QuranFontFamily
import com.example.ui.viewmodel.WirdiUiState
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    uiState: WirdiUiState,
    onOpenMushafPage: (Int) -> Unit,
    onPlayTodaysWird: () -> Unit,
    onToggleWirdDone: (DailyWirdEntity, Boolean) -> Unit,
    onQuickCreateKhatma: (Int) -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenSettings: () -> Unit,
    onCatchUpMissed: () -> Unit,
    onRedistributeMissed: () -> Unit,
    onMarkAllPreviousDone: () -> Unit,
    onSetPrimaryReminder: (Boolean, Int, Int) -> Unit,
    onSetSecondaryReminder: (Boolean, Int, Int) -> Unit,
    onSendTestReminder: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extra = LocalWirdiColors.current
    val dash = uiState.dashboard
    val prefs = uiState.preferences
    val today = dash.todayEpochDay

    var showPrimaryTimePicker by remember { mutableStateOf(false) }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingNotificationAction?.invoke()
        } else {
            onShowMessage("يرجى السماح بصلاحية الإشعارات لتفعيل التذكير اليومي")
        }
        pendingNotificationAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                action()
            } else {
                pendingNotificationAction = action
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            action()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Greeting & Hijri/Gregorian Date Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = QuranFontFamily,
                                fontSize = 18.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = HijriDateFormatter.formatHijriArabic(today),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = HijriDateFormatter.formatGregorianArabic(today),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = "سلسلة الأيام",
                                    tint = extra.gold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${ArabicNormalizer.toArabicDigits(dash.currentStreakDays)} يوم",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        IconButton(
                            onClick = { showPrimaryTimePicker = true },
                            modifier = Modifier.testTag("dashboard_reminder_bell_button")
                        ) {
                            Icon(
                                imageVector = if (prefs.primaryReminderEnabled) {
                                    Icons.Filled.NotificationsActive
                                } else {
                                    Icons.Filled.NotificationsNone
                                },
                                contentDescription = "ضبط وقت التذكير اليومي",
                                tint = if (prefs.primaryReminderEnabled) extra.gold else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "الإعدادات",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Missed / Previous Uncompleted Wirds Card (Individual check-off + Mark All Done + Catch-up / Redistribute)
            item {
                AnimatedVisibility(visible = dash.missedWirds.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("missed_wird_banner"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = extra.alertContainer),
                        border = BorderStroke(1.dp, extra.alertAccent.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = "أوراد سابقة غير مؤكدة",
                                    tint = extra.alertAccent
                                )
                                Text(
                                    text = "لديك ${ArabicNormalizer.toArabicDigits(dash.missedWirds.size)} ورد سابق غير مؤكد",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "إذا كنت قد أتممت قراءتها يمكنك تحديدها كمكتملة مباشرة، أو اختيار قضائها أو إعادة توزيع الصفحات المتبقية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Individual quick check-off rows for previous Wirds (up to 3 shown inline)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                dash.missedWirds.take(3).forEach { missedWird ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenMushafPage(missedWird.startPage) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "اليوم ${ArabicNormalizer.toArabicDigits(missedWird.dayIndex)} • ${
                                                        HijriDateFormatter.formatShortGregorianArabic(missedWird.scheduledDate)
                                                    }",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "ص ${ArabicNormalizer.toArabicDigits(missedWird.startPage)}–${
                                                        ArabicNormalizer.toArabicDigits(missedWird.endPage)
                                                    } • ${QuranCatalogData.formatWirdSurahRange(missedWird.startPage, missedWird.endPage)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = { onToggleWirdDone(missedWird, true) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("dashboard_mark_previous_${missedWird.dayIndex}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = "تحديد ورد اليوم ${missedWird.dayIndex} كمكتمل",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("تم", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                                if (dash.missedWirds.size > 3) {
                                    Text(
                                        text = "و ${ArabicNormalizer.toArabicDigits(dash.missedWirds.size - 3)} أوراد أخرى في جدول الخطة...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Button(
                                onClick = onMarkAllPreviousDone,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("missed_mark_all_done_button")
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تحديد جميع الأوراد السابقة كمكتملة")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onCatchUpMissed,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("missed_catchup_button")
                                ) {
                                    Text("قضاء الورد")
                                }
                                OutlinedButton(
                                    onClick = onRedistributeMissed,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("missed_redistribute_button")
                                ) {
                                    Text("إعادة التوزيع")
                                }
                            }
                        }
                    }
                }
            }

            // Main Hero Card: Either Active Today's Wird OR Guided First-Launch Khatma Setup
            item {
                val activePlan = dash.activePlan
                val currentWird = dash.currentWird
                if (activePlan == null || currentWird == null) {
                    FirstLaunchKhatmaCard(
                        onQuickCreate = onQuickCreateKhatma,
                        onOpenFullPlanner = onOpenPlanner
                    )
                } else {
                    TodayWirdHeroCard(
                        planTitle = activePlan.title,
                        totalDays = activePlan.totalDays,
                        wird = currentWird,
                        currentMushafPage = uiState.currentMushafPage,
                        onOpenMushaf = {
                            val targetPage = if (uiState.currentMushafPage in currentWird.startPage..currentWird.endPage) {
                                uiState.currentMushafPage
                            } else {
                                currentWird.startPage
                            }
                            onOpenMushafPage(targetPage)
                        },
                        onPlayAudio = {
                            onOpenMushafPage(currentWird.startPage)
                            onPlayTodaysWird()
                        },
                        onToggleComplete = { onToggleWirdDone(currentWird, !currentWird.isCompleted) }
                    )
                }
            }

            // Global Khatma Progress Card (when active plan exists)
            if (dash.activePlan != null) {
                item {
                    val pct = (dash.globalProgressFraction * 100f).roundToInt()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_khatma_progress_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "تقدّم الختمة الحالية",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = dash.activePlan.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = extra.goldContainer
                                ) {
                                    Text(
                                        text = "${ArabicNormalizer.toArabicDigits(pct)}٪",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = extra.gold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { dash.globalProgressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricSmall(
                                    label = "الصفحات المنجزة",
                                    value = "${ArabicNormalizer.toArabicDigits(dash.completedPagesCount)} / ${
                                        ArabicNormalizer.toArabicDigits(dash.totalPlannedPages)
                                    }"
                                )
                                MetricSmall(
                                    label = "الأوراد المكتملة",
                                    value = "${ArabicNormalizer.toArabicDigits(dash.completedWirdCount)} / ${
                                        ArabicNormalizer.toArabicDigits(dash.allWirds.size)
                                    }"
                                )
                                MetricSmall(
                                    label = "الأيام المتبقية",
                                    value = "${ArabicNormalizer.toArabicDigits(dash.remainingDays)} يوم"
                                )
                            }
                        }
                    }
                }
            }

            // Quick Resume Last Read Page Card
            item {
                val lastPageMeta = QuranCatalogData.getPageMetadata(uiState.currentMushafPage)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMushafPage(uiState.currentMushafPage) }
                        .testTag("quick_resume_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        RubElHizbEmblem(
                            size = 44.dp,
                            color = extra.gold,
                            centerText = ArabicNormalizer.toArabicDigits(lastPageMeta.pageNumber),
                            textColor = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "متابعة آخر موضع قراءة",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "سورة ${lastPageMeta.primarySurah.nameAr} — صفحة ${
                                    ArabicNormalizer.toArabicDigits(lastPageMeta.pageNumber)
                                }",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "الجزء ${ArabicNormalizer.toArabicDigits(lastPageMeta.juzNumber)} • الحزب ${
                                    ArabicNormalizer.toArabicDigits(lastPageMeta.hizbNumber)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.MenuBook,
                            contentDescription = "فتح المصحف",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Daily Wird Reminder Quick Card (1-Tap Toggle + Exact Custom Time Picker + Test Notification)
            item {
                DailyReminderQuickCard(
                    enabled = prefs.primaryReminderEnabled,
                    hour = prefs.primaryReminderHour,
                    minute = prefs.primaryReminderMinute,
                    secondaryEnabled = prefs.secondaryReminderEnabled,
                    secondaryHour = prefs.secondaryReminderHour,
                    secondaryMinute = prefs.secondaryReminderMinute,
                    onToggleEnabled = { newEnabled ->
                        if (newEnabled) {
                            runWithNotificationPermission {
                                onSetPrimaryReminder(true, prefs.primaryReminderHour, prefs.primaryReminderMinute)
                            }
                        } else {
                            onSetPrimaryReminder(false, prefs.primaryReminderHour, prefs.primaryReminderMinute)
                        }
                    },
                    onPickCustomTime = { showPrimaryTimePicker = true },
                    onSendTest = {
                        runWithNotificationPermission {
                            onSendTestReminder()
                        }
                    }
                )
            }

            // Bookmarks Quick Strip (if any)
            if (uiState.bookmarks.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "العلامات المرجعية الأخيرة",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(uiState.bookmarks.take(8), key = { it.id }) { bm ->
                                Surface(
                                    modifier = Modifier
                                        .clickable { onOpenMushafPage(bm.pageNumber) }
                                        .testTag("dashboard_bookmark_${bm.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bookmark,
                                            contentDescription = null,
                                            tint = extra.gold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = bm.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "صفحة ${ArabicNormalizer.toArabicDigits(bm.pageNumber)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Offline Integrity & Privacy Badge Footer
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "عمل محلي كامل",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "المصحف بدون إنترنت • التلاوة عبر الشبكة • نص برواية حفص عن عاصم",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showPrimaryTimePicker) {
        WirdiTimePickerDialog(
            title = "اختيار وقت التذكير اليومي",
            initialHour = prefs.primaryReminderHour,
            initialMinute = prefs.primaryReminderMinute,
            onDismiss = { showPrimaryTimePicker = false },
            onConfirm = { pickedHour, pickedMinute ->
                showPrimaryTimePicker = false
                runWithNotificationPermission {
                    onSetPrimaryReminder(true, pickedHour, pickedMinute)
                }
            }
        )
    }
}

@Composable
private fun DailyReminderQuickCard(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    secondaryEnabled: Boolean,
    secondaryHour: Int,
    secondaryMinute: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onPickCustomTime: () -> Unit,
    onSendTest: () -> Unit
) {
    val extra = LocalWirdiColors.current
    val formattedTime = WirdReminderScheduler.formatArabicTime12h(hour, minute)
    val nextSummary = remember(enabled, hour, minute) {
        if (enabled) WirdReminderScheduler.formatNextReminderSummaryAr(hour, minute) else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_daily_reminder_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (enabled) 1.2.dp else 1.dp,
            color = if (enabled) extra.gold.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (enabled) extra.goldContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (enabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                                contentDescription = "التذكير اليومي بالورد",
                                tint = if (enabled) extra.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "التذكير اليومي بالورد",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (enabled) {
                                "مفعّل يومياً • الساعة $formattedTime"
                            } else {
                                "حدّد وقتاً ثابتاً يومياً ليذكّرك التطبيق بوردك"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("dashboard_reminder_switch")
                )
            }

            if (nextSummary != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = extra.gold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "التذكير القادم: $nextSummary${
                                if (secondaryEnabled) {
                                    " • ومسائي ${WirdReminderScheduler.formatArabicTime12h(secondaryHour, secondaryMinute)}"
                                } else ""
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onPickCustomTime,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("dashboard_pick_reminder_time_button")
                ) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (enabled) "تغيير الوقت ($formattedTime)" else "اختيار وقت التذكير")
                }
                if (enabled) {
                    OutlinedButton(
                        onClick = onSendTest,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("dashboard_test_reminder_button")
                    ) {
                        Text("تجربة الإشعار", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun FirstLaunchKhatmaCard(
    onQuickCreate: (Int) -> Unit,
    onOpenFullPlanner: () -> Unit
) {
    val presets = listOf(7, 14, 21, 30, 60)
    var selectedDays by remember { mutableIntStateOf(14) }
    val preview = remember(selectedDays) { WirdPlannerEngine.previewPlan(selectedDays) }
    val extra = LocalWirdiColors.current

    EmeraldHeroCard(modifier = Modifier.testTag("first_launch_setup_card")) {
        Text(
            text = "ابدأ ختمتك المباركة",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "اختر عدد الأيام المناسبة لك، وسنقسّم المصحف (٦٠٤ صفحات) إلى أوراد يومية متوازنة تماماً.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.88f)
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { days ->
                val isSelected = selectedDays == days
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedDays = days }
                        .testTag("quick_preset_$days"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) extra.gold else Color.White.copy(alpha = 0.14f),
                    border = if (isSelected) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = ArabicNormalizer.toArabicDigits(days),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) Color(0xFF1A1404) else Color.White
                        )
                        Text(
                            text = "يوم",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) Color(0xFF1A1404) else Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = preview.summaryArabic(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = extra.gold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = preview.distributionDetailArabic(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onQuickCreate(selectedDays) },
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("start_khatma_now_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.gold,
                    contentColor = Color(0xFF1C1404)
                )
            ) {
                Text(
                    text = "ابدأ خطة ${ArabicNormalizer.toArabicDigits(selectedDays)} يوماً",
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onOpenFullPlanner,
                modifier = Modifier
                    .weight(1f)
                    .testTag("customize_khatma_button"),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text("تخصيص متقدم")
            }
        }
    }
}

@Composable
private fun TodayWirdHeroCard(
    planTitle: String,
    totalDays: Int,
    wird: DailyWirdEntity,
    currentMushafPage: Int,
    onOpenMushaf: () -> Unit,
    onPlayAudio: () -> Unit,
    onToggleComplete: () -> Unit
) {
    val extra = LocalWirdiColors.current
    val pagesCount = (wird.endPage - wird.startPage + 1).coerceAtLeast(1)
    val estMinutes = WirdPlannerEngine.estimateMinutesForPages(pagesCount)
    val surahRange = QuranCatalogData.formatWirdSurahRange(wird.startPage, wird.endPage)
    val inProgressPages = when {
        wird.isCompleted -> pagesCount
        currentMushafPage in wird.startPage..wird.endPage -> (currentMushafPage - wird.startPage + 1)
        currentMushafPage > wird.endPage -> pagesCount
        else -> 0
    }
    val dayProgress = (inProgressPages.toFloat() / pagesCount.toFloat()).coerceIn(0f, 1f)
    val dayPct = (dayProgress * 100f).roundToInt()

    EmeraldHeroCard(modifier = Modifier.testTag("today_wird_hero_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "ورد اليوم • اليوم ${ArabicNormalizer.toArabicDigits(wird.dayIndex)} من ${
                            ArabicNormalizer.toArabicDigits(totalDays)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.gold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = surahRange,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "من الصفحة ${ArabicNormalizer.toArabicDigits(wird.startPage)} إلى ${
                        ArabicNormalizer.toArabicDigits(wird.endPage)
                    } (${ArabicNormalizer.toArabicDigits(pagesCount)} صفحة)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = extra.gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "حوالي ${ArabicNormalizer.toArabicDigits(estMinutes)} دقيقة • $planTitle",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            KhatmaProgressRing(
                progress = dayProgress,
                label = "${ArabicNormalizer.toArabicDigits(dayPct)}٪",
                size = 76.dp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onOpenMushaf,
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("start_reading_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.gold,
                    contentColor = Color(0xFF1C1404)
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (inProgressPages > 0 && !wird.isCompleted) "متابعة القراءة" else "ابدأ القراءة",
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onPlayAudio,
                modifier = Modifier
                    .weight(1f)
                    .testTag("listen_todays_wird_button"),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.48f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Icon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("استماع للورد")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FilledTonalButton(
            onClick = onToggleComplete,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("complete_wird_button"),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (wird.isCompleted) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f),
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = if (wird.isCompleted) extra.gold else Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (wird.isCompleted) "تم إتمام ورد اليوم بحمد الله (اضغط للتراجع)" else "أتممت ورد اليوم",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MetricSmall(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
