package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.TilawaUiState
import com.example.data.preferences.AyahDisplayMode
import com.example.data.preferences.MushafNightPalette
import com.example.data.preferences.QuranFontStyle
import com.example.data.preferences.WirdiThemeMode
import com.example.domain.ArabicNormalizer
import com.example.domain.QuranIntegrityVerifier
import com.example.domain.SplitMode
import com.example.reminders.WirdReminderScheduler
import com.example.ui.components.ReminderPresetChipsRow
import com.example.ui.components.WirdiTimePickerDialog
import com.example.ui.theme.LocalWirdiColors
import com.example.ui.theme.toFontFamily
import com.example.ui.viewmodel.WirdiUiState
import com.example.ui.viewmodel.WirdiViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: WirdiUiState,
    tilawaState: TilawaUiState,
    viewModel: WirdiViewModel,
    showBackArrow: Boolean,
    onNavigateBack: () -> Unit,
    onPickLocalAudioFolder: () -> Unit,
    onImportMushafTextPack: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (showBackArrow) {
        BackHandler(onBack = onNavigateBack)
    }

    val context = LocalContext.current
    val extra = LocalWirdiColors.current
    val prefs = uiState.preferences

    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPrimaryTimePicker by remember { mutableStateOf(false) }
    var showSecondaryTimePicker by remember { mutableStateOf(false) }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingNotificationAction?.invoke()
        } else {
            viewModel.showMessage("يرجى السماح بصلاحية الإشعارات لتفعيل التذكير اليومي")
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showBackArrow) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                    }
                    Column {
                        Text(
                            text = "الإعدادات",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "تخصيص المصحف، التلاوة المحلية، التنبيهات والنسخ الاحتياطي",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Visual Theme & Reading Comfort
            item {
                SettingsSectionCard(title = "المظهر وراحة القراءة") {
                    Text("تنسيق عرض الآيات في المصحف", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AyahDisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.ayahDisplayMode == mode,
                                onClick = { viewModel.setAyahDisplayMode(mode) },
                                label = { Text(mode.shortLabelAr) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_display_mode_${mode.key}")
                            )
                        }
                    }

                    Text("خط المصحف الشريف", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(QuranFontStyle.entries, key = { it.key }) { style ->
                            val selected = prefs.quranFontStyle == style
                            Surface(
                                modifier = Modifier
                                    .width(166.dp)
                                    .clickable { viewModel.setQuranFontStyle(style) }
                                    .testTag("settings_font_${style.key}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = style.toFontFamily(),
                                            fontSize = 18.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = style.labelAr,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = style.descAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    val isMushafNightActive = prefs.mushafNightMode || prefs.themeMode == WirdiThemeMode.OLED_DARK
                    SettingsSwitchRow(
                        title = "وضع القراءة الليلية المخصص للمصحف",
                        subtitle = "خلفية داكنة وحبر دافئ لتقليل إجهاد العين في الظلام أثناء تلاوة المصحف",
                        checked = isMushafNightActive,
                        onCheckedChange = { viewModel.setMushafNightMode(it) }
                    )

                    AnimatedVisibility(visible = isMushafNightActive) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("نمط القراءة الليلية للمصحف", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MushafNightPalette.entries.forEach { palette ->
                                    FilterChip(
                                        selected = prefs.mushafNightPalette == palette,
                                        onClick = { viewModel.setMushafNightPalette(palette) },
                                        label = { Text(palette.labelAr) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_night_palette_${palette.key}")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("تعتيم ليلي إضافي للعين", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "${ArabicNormalizer.toArabicDigits((prefs.mushafNightDimming * 100f).roundToInt())}٪",
                                    color = extra.gold
                                )
                            }
                            Slider(
                                value = prefs.mushafNightDimming,
                                onValueChange = { viewModel.setMushafNightDimming(it) },
                                valueRange = 0f..0.45f,
                                modifier = Modifier.testTag("settings_mushaf_night_dimming_slider")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    Text("السمة اللونية العامة للتطبيق", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WirdiThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.labelAr) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_${mode.key}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("حجم الخط القرآني", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "${ArabicNormalizer.toArabicDigits(prefs.mushafFontSizeSp.toInt())} نقطة",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = prefs.mushafFontSizeSp,
                        onValueChange = { viewModel.setMushafFontSize(it) },
                        valueRange = 18f..36f,
                        steps = 8
                    )

                    SettingsSwitchRow(
                        title = "إبقاء الشاشة مضاءة أثناء القراءة",
                        subtitle = "يمنع انطفاء الشاشة أثناء تلاوة وردك اليومي",
                        checked = prefs.keepScreenOn,
                        onCheckedChange = { viewModel.setKeepScreenOn(it) }
                    )
                    SettingsSwitchRow(
                        title = "التمرير العمودي المتواصل للمصحف",
                        subtitle = "إيقافه يتيح تقليب الصفحات أفقياً من اليمين إلى اليسار",
                        checked = prefs.isVerticalScrollMode,
                        onCheckedChange = { viewModel.setVerticalScrollMode(it) }
                    )
                }
            }

            // 2. Wird Split Options
            item {
                SettingsSectionCard(title = "خيارات تقسيم الورد") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SplitMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.defaultSplitMode == mode,
                                onClick = { viewModel.setDefaultSplitMode(mode) },
                                label = {
                                    Text(if (mode == SplitMode.PAGES) "توازن بالصفحات" else "توازن بحجم النص")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    SettingsSwitchRow(
                        title = "عدم قطع الآية عند نهاية الورد",
                        subtitle = "الوقوف دائماً عند تمام آية مكتملة في نهاية الورد اليومي",
                        checked = prefs.avoidCuttingAyah,
                        onCheckedChange = { viewModel.setAvoidCuttingAyah(it) }
                    )
                    SettingsSwitchRow(
                        title = "تأكيد تلقائي عند بلوغ آخر صفحة",
                        subtitle = "إظهار شريط إتمام ورد اليوم فور الوصول إلى نهايته",
                        checked = prefs.autoCompleteWirdOnLastPage,
                        onCheckedChange = { viewModel.setAutoCompleteWird(it) }
                    )
                }
            }

            // 3. Offline Daily Local Reminders (with exact custom TimePicker)
            item {
                val primaryTimeAr = WirdReminderScheduler.formatArabicTime12h(
                    prefs.primaryReminderHour,
                    prefs.primaryReminderMinute
                )
                val secondaryTimeAr = WirdReminderScheduler.formatArabicTime12h(
                    prefs.secondaryReminderHour,
                    prefs.secondaryReminderMinute
                )
                val reminderPresets = remember {
                    listOf(
                        Triple("الفجر", 5, 30),
                        Triple("الضحى", 8, 0),
                        Triple("العصر", 16, 0),
                        Triple("قبل النوم", 21, 30)
                    )
                }

                SettingsSectionCard(title = "التنبيهات اليومية المحلية") {
                    SettingsSwitchRow(
                        title = "تذكير يومي بالورد",
                        subtitle = "الساعة $primaryTimeAr — يعمل بدون إنترنت ويستمر بعد إعادة التشغيل",
                        checked = prefs.primaryReminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                runWithNotificationPermission {
                                    viewModel.setPrimaryReminder(true, prefs.primaryReminderHour, prefs.primaryReminderMinute)
                                }
                            } else {
                                viewModel.setPrimaryReminder(false, prefs.primaryReminderHour, prefs.primaryReminderMinute)
                            }
                        }
                    )

                    // Prominent custom exact-time selector row
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPrimaryTimePicker = true }
                            .testTag("settings_pick_primary_time_row"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, extra.gold.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccessTime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "وقت التذكير اليومي المخصص",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = primaryTimeAr,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { showPrimaryTimePicker = true },
                                modifier = Modifier.testTag("settings_primary_time_picker_button")
                            ) {
                                Text("اختيار الوقت")
                            }
                        }
                    }

                    if (prefs.primaryReminderEnabled) {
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
                                text = "التذكير القادم: ${
                                    WirdReminderScheduler.formatNextReminderSummaryAr(
                                        prefs.primaryReminderHour,
                                        prefs.primaryReminderMinute
                                    )
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "أوقات مقترحة سريعة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ReminderPresetChipsRow(
                        selectedHour = prefs.primaryReminderHour,
                        selectedMinute = prefs.primaryReminderMinute,
                        presets = reminderPresets,
                        onSelectPreset = { h, m ->
                            runWithNotificationPermission {
                                viewModel.setPrimaryReminder(true, h, m)
                            }
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    SettingsSwitchRow(
                        title = "تذكير مسائي احتياطي",
                        subtitle = "يُرسل الساعة $secondaryTimeAr فقط إذا لم يُتمم ورد اليوم بعد",
                        checked = prefs.secondaryReminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                runWithNotificationPermission {
                                    viewModel.setSecondaryReminder(true, prefs.secondaryReminderHour, prefs.secondaryReminderMinute)
                                }
                            } else {
                                viewModel.setSecondaryReminder(false, prefs.secondaryReminderHour, prefs.secondaryReminderMinute)
                            }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSecondaryTimePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_secondary_time_picker_button")
                        ) {
                            Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("وقت المسائي ($secondaryTimeAr)", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                runWithNotificationPermission {
                                    viewModel.sendTestReminderNotification()
                                }
                            },
                            modifier = Modifier
                                .weight(0.95f)
                                .testTag("settings_test_reminder_button")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تجربة الإشعار", maxLines = 1)
                        }
                    }
                }
            }

            // 4. Offline Audio Pack & Mushaf Text Integrity
            item {
                SettingsSectionCard(title = "التلاوة الصوتية وسلامة النص القرآني") {
                    Text(
                        text = "القارئ الحالي: ${tilawaState.reciterName} (${
                            ArabicNormalizer.toArabicDigits(tilawaState.availableSurahCount)
                        } سورة ${if (tilawaState.isUsingBundledDefault) "عبر الإنترنت" else "متاحة"})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (tilawaState.isUsingBundledDefault) {
                            "تعمل تلاوة الشيخ سعد الغامدي (١١٤ سورة كاملة) عبر الاتصال بالإنترنت لتقليل حجم التطبيق مع مزامنة دقيقة للآيات، ويمكنك اختيارياً استيراد مجلد محلي للاستماع بدون إنترنت."
                        } else {
                            "تعمل الحزمة المحلية مع مزامنة الآيات وتلاوة الشيخ سعد الغامدي عبر الإنترنت كاحتياط."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onPickLocalAudioFolder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_import_audio_pack_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("استيراد مجلد تلاوة محلي (Opus / MP3)")
                    }
                    if (!tilawaState.isUsingBundledDefault && tilawaState.bundledSurahCount > 0) {
                        OutlinedButton(
                            onClick = { viewModel.resetToDefaultReciter() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_reset_default_reciter_button")
                        ) {
                            Text("استعادة القارئ الافتراضي (الشيخ سعد الغامدي)")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "التحقق التشفيري من النص العثماني (SHA-256)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "البصمة: ${QuranIntegrityVerifier.formatShortFingerprint(uiState.verifiedSha256)} • الآيات المحمّلة: ${
                                    ArabicNormalizer.toArabicDigits(uiState.bundledAyahCount)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onImportMushafTextPack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_import_mushaf_pack_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("استيراد قاعدة مصحف المدينة الكاملة (JSON محلي)")
                    }
                }
            }

            // 5. Local JSON Backup & Restore
            item {
                SettingsSectionCard(title = "النسخ الاحتياطي المحلي (JSON)") {
                    Text(
                        text = "احفظ تقدم ختماتك، علاماتك المرجعية وملاحظاتك في ملف محلي على جهازك، أو استعدها في أي وقت دون الحاجة للإنترنت.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_backup_button")
                        ) {
                            Icon(Icons.Filled.FileUpload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تصدير نسخة")
                        }
                        OutlinedButton(
                            onClick = onImportBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_import_backup_button")
                        ) {
                            Icon(Icons.Filled.FileDownload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استيراد نسخة")
                        }
                    }
                }
            }

            // 6. Strict 100% Offline Privacy Guarantee
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, extra.parchmentBorder.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = "عمل محلي ١٠٠٪",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "المصحف والختمة بدون إنترنت • التلاوة عبر الاتصال",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "النص القرآني الكامل وخطط الختمة تعمل بدون إنترنت، ويُستخدم الاتصال فقط لبث التلاوة الصوتية دون إثقال حجم ملف التطبيق. لا إعلانات ولا تتبع لبياناتك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                    viewModel.setPrimaryReminder(true, pickedHour, pickedMinute)
                }
            }
        )
    }

    if (showSecondaryTimePicker) {
        WirdiTimePickerDialog(
            title = "اختيار وقت التذكير المسائي",
            initialHour = prefs.secondaryReminderHour,
            initialMinute = prefs.secondaryReminderMinute,
            onDismiss = { showSecondaryTimePicker = false },
            onConfirm = { pickedHour, pickedMinute ->
                showSecondaryTimePicker = false
                runWithNotificationPermission {
                    viewModel.setSecondaryReminder(true, pickedHour, pickedMinute)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatArabicTime(hour: Int, minute: Int): String {
    val h = hour.toString().padStart(2, '0')
    val m = minute.toString().padStart(2, '0')
    return ArabicNormalizer.toArabicDigits("$h:$m")
}
