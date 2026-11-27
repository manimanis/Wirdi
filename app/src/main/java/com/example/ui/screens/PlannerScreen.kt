package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyWirdEntity
import com.example.data.local.QuranCatalogData
import com.example.domain.ArabicNormalizer
import com.example.domain.HijriDateFormatter
import com.example.domain.SplitMode
import com.example.domain.WirdPlannerEngine
import com.example.ui.theme.LocalWirdiColors
import com.example.ui.viewmodel.WirdiUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    uiState: WirdiUiState,
    onCreatePlan: (title: String, days: Int, startDateEpochDay: Long, startPage: Int, mode: SplitMode) -> Unit,
    onRecalibrateActivePlan: (newRemainingDays: Int, startDateEpochDay: Long, mode: SplitMode) -> Unit,
    onOpenWirdInMushaf: (Int) -> Unit,
    onToggleWirdCompleted: (DailyWirdEntity, Boolean) -> Unit,
    onMarkAllPreviousDone: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extra = LocalWirdiColors.current
    val dash = uiState.dashboard
    val today = dash.todayEpochDay

    var selectedDays by remember { mutableIntStateOf(dash.activePlan?.totalDays ?: 14) }
    var customDaysInput by remember(selectedDays) { mutableStateOf(selectedDays.toString()) }
    var selectedStartEpochDay by remember { mutableLongStateOf(dash.activePlan?.startDate ?: today) }
    var startPage by remember { mutableIntStateOf(1) }
    var startPageInput by remember(startPage) { mutableStateOf(startPage.toString()) }
    var selectedSplitMode by remember { mutableStateOf(uiState.preferences.defaultSplitMode) }
    var planTitle by remember { mutableStateOf("") }
    var showNewPlanEditor by remember { mutableStateOf(dash.activePlan == null) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var applyDatePickerDirectlyToActivePlan by remember { mutableStateOf(false) }

    val startEpochDay = selectedStartEpochDay
    val expectedEndEpochDay = startEpochDay + (selectedDays - 1).coerceAtLeast(0)
    val preview = remember(selectedDays, startPage) {
        WirdPlannerEngine.previewPlan(totalDays = selectedDays, startPage = startPage)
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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "خطة الختمة",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "توزيع متوازن وعادل للقرآن الكريم (٦٠٤ صفحات)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (dash.activePlan != null) {
                        OutlinedButton(
                            onClick = { showNewPlanEditor = !showNewPlanEditor },
                            modifier = Modifier.testTag("toggle_plan_editor_button")
                        ) {
                            Icon(Icons.Filled.Tune, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showNewPlanEditor) "إخفاء الإعداد" else "تعديل / ختمة جديدة")
                        }
                    }
                }
            }

            // Configurator Card (First launch OR when user expands editor)
            if (showNewPlanEditor || dash.activePlan == null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("khatma_configurator_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "إعداد مدة الختمة (من ٣ إلى ٣٦٥ يوماً)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            // Quick Preset Chips: 7, 14, 21, 30, 60
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(7, 14, 21, 30, 60).forEach { days ->
                                    FilterChip(
                                        selected = selectedDays == days,
                                        onClick = { selectedDays = days },
                                        label = { Text("${ArabicNormalizer.toArabicDigits(days)} يوم") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("planner_preset_$days")
                                    )
                                }
                            }

                            // Custom Duration Input + Slider
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = customDaysInput,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(3)
                                        customDaysInput = digits
                                        digits.toIntOrNull()?.let { n ->
                                            if (n in WirdPlannerEngine.MIN_DAYS..WirdPlannerEngine.MAX_DAYS) {
                                                selectedDays = n
                                            }
                                        }
                                    },
                                    label = { Text("عدد الأيام") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .width(116.dp)
                                        .testTag("planner_custom_days_input")
                                )
                                Slider(
                                    value = selectedDays.toFloat(),
                                    onValueChange = { selectedDays = it.toInt().coerceIn(3, 365) },
                                    valueRange = 3f..120f,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Start Date Selector (Interactive Calendar Picker + Quick Presets + Day Stepper)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("يوم البدء", style = MaterialTheme.typography.labelLarge)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            applyDatePickerDirectlyToActivePlan = false
                                            showStartDatePicker = true
                                        }
                                        .testTag("planner_pick_start_date_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.EditCalendar,
                                                contentDescription = "اختيار يوم البدء من التقويم",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Column {
                                                Text(
                                                    text = HijriDateFormatter.formatGregorianArabic(startEpochDay),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${HijriDateFormatter.formatHijriArabic(startEpochDay)} • اضغط لاختيار أي يوم",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { selectedStartEpochDay -= 1L },
                                                modifier = Modifier.testTag("planner_start_date_prev_day")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Remove,
                                                    contentDescription = "اليوم السابق",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { selectedStartEpochDay += 1L },
                                                modifier = Modifier.testTag("planner_start_date_next_day")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = "اليوم التالي",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }

                                val presetOffsets = listOf(
                                    0L to "اليوم",
                                    1L to "غداً",
                                    2L to "بعد يومين",
                                    7L to "بعد أسبوع"
                                )
                                val isCustomDate = presetOffsets.none { (off, _) -> startEpochDay == today + off }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(presetOffsets) { (off, lbl) ->
                                        FilterChip(
                                            selected = startEpochDay == today + off,
                                            onClick = { selectedStartEpochDay = today + off },
                                            label = { Text(lbl) },
                                            modifier = Modifier.testTag("planner_start_preset_$off")
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = isCustomDate,
                                            onClick = {
                                                applyDatePickerDirectlyToActivePlan = false
                                                showStartDatePicker = true
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.CalendarMonth,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    if (isCustomDate) {
                                                        HijriDateFormatter.formatShortGregorianArabic(startEpochDay)
                                                    } else {
                                                        "تاريخ مخصص"
                                                    }
                                                )
                                            },
                                            modifier = Modifier.testTag("planner_start_custom_chip")
                                        )
                                    }
                                }
                            }

                            // Start Page / Surah Selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = startPageInput,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(3)
                                        startPageInput = digits
                                        digits.toIntOrNull()?.let { p ->
                                            if (p in 1..604) startPage = p
                                        }
                                    },
                                    label = { Text("صفحة البداية") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.width(126.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "البداية: سورة ${QuranCatalogData.getPrimarySurahForPage(startPage).nameAr}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "من الصفحة ${ArabicNormalizer.toArabicDigits(startPage)} إلى ٦٠٤",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Split Mode Radio Selector
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("أسلوب التقسيم:", style = MaterialTheme.typography.labelLarge)
                                SplitMode.entries.forEach { mode ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedSplitMode = mode },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selectedSplitMode == mode) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = selectedSplitMode == mode,
                                                onClick = { selectedSplitMode = mode }
                                            )
                                            Column {
                                                Text(mode.labelAr, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    mode.descAr,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = planTitle,
                                onValueChange = { planTitle = it },
                                label = { Text("اسم الختمة (اختياري، مثلاً: ختمة رمضان)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Immediate Live Preview Box
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("planner_live_preview_box"),
                                shape = RoundedCornerShape(14.dp),
                                color = extra.goldContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, extra.parchmentBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "معاينة الورد اليومي",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extra.gold
                                    )
                                    Text(
                                        text = preview.summaryArabic(),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = preview.distributionDetailArabic(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "من ${HijriDateFormatter.formatShortGregorianArabic(startEpochDay)} إلى ${
                                            HijriDateFormatter.formatShortGregorianArabic(expectedEndEpochDay)
                                        } (${HijriDateFormatter.formatHijriArabic(expectedEndEpochDay)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            // Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onCreatePlan(planTitle, selectedDays, startEpochDay, startPage, selectedSplitMode)
                                        showNewPlanEditor = false
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("planner_create_plan_button")
                                ) {
                                    Text("اعتماد خطة جديدة")
                                }
                                if (dash.activePlan != null && dash.remainingDays > 0) {
                                    OutlinedButton(
                                        onClick = {
                                            onRecalibrateActivePlan(selectedDays, startEpochDay, selectedSplitMode)
                                            showNewPlanEditor = false
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("planner_recalibrate_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("إعادة جدولة المتبقي")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (dash.activePlan != null) {
                // Compact Active Plan Start-Day Bar with 1-Tap Calendar Picker
                item {
                    val activePlan = dash.activePlan
                    val firstScheduled = dash.allWirds.firstOrNull()?.scheduledDate ?: activePlan.startDate
                    val lastScheduled = dash.allWirds.lastOrNull()?.scheduledDate ?: activePlan.startDate
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "بداية الختمة: ${HijriDateFormatter.formatGregorianArabic(firstScheduled)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${HijriDateFormatter.formatHijriArabic(firstScheduled)} • الختم: ${
                                        HijriDateFormatter.formatShortGregorianArabic(lastScheduled)
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (dash.remainingDays > 0) {
                                OutlinedButton(
                                    onClick = {
                                        selectedStartEpochDay = firstScheduled
                                        applyDatePickerDirectlyToActivePlan = true
                                        showStartDatePicker = true
                                    },
                                    modifier = Modifier.testTag("planner_change_active_start_date_button")
                                ) {
                                    Icon(Icons.Filled.EditCalendar, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تغيير يوم البدء")
                                }
                            }
                        }
                    }
                }
            }

            // Active Plan Daily Schedule List (Day 1 .. N)
            if (dash.allWirds.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "جدول الأوراد اليومية (${ArabicNormalizer.toArabicDigits(dash.allWirds.size)} يوماً)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        if (dash.missedWirds.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = onMarkAllPreviousDone,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("planner_mark_previous_done_button")
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "إتمام السابقة (${ArabicNormalizer.toArabicDigits(dash.missedWirds.size)})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                items(dash.allWirds, key = { it.id }) { wird ->
                    val isToday = wird.scheduledDate == today
                    val isMissed = !wird.isCompleted && wird.scheduledDate < today
                    val pageCount = (wird.endPage - wird.startPage + 1).coerceAtLeast(1)
                    val borderColor = when {
                        isToday -> MaterialTheme.colorScheme.primary
                        isMissed -> extra.alertAccent
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenWirdInMushaf(wird.startPage) }
                            .testTag("wird_schedule_day_${wird.dayIndex}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                isMissed -> extra.alertContainer.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(if (isToday) 1.5.dp else 1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { onToggleWirdCompleted(wird, !wird.isCompleted) },
                                modifier = Modifier.testTag("wird_toggle_done_${wird.dayIndex}")
                            ) {
                                Icon(
                                    imageVector = if (wird.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = if (wird.isCompleted) "إلغاء إتمام ورد اليوم ${wird.dayIndex}" else "تحديد ورد اليوم ${wird.dayIndex} كمكتمل",
                                    tint = if (wird.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "اليوم ${ArabicNormalizer.toArabicDigits(wird.dayIndex)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    val badgeText = when {
                                        wird.isCompleted -> "مكتمل"
                                        isToday -> "ورد اليوم"
                                        isMissed -> "سابق • غير مؤكد"
                                        else -> HijriDateFormatter.formatShortGregorianArabic(wird.scheduledDate)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            wird.isCompleted -> MaterialTheme.colorScheme.primaryContainer
                                            isToday -> extra.goldContainer
                                            isMissed -> extra.alertContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                wird.isCompleted -> MaterialTheme.colorScheme.onPrimaryContainer
                                                isToday -> extra.gold
                                                isMissed -> extra.alertAccent
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = QuranCatalogData.formatWirdSurahRange(wird.startPage, wird.endPage),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "الصفحات ${ArabicNormalizer.toArabicDigits(wird.startPage)}–${
                                        ArabicNormalizer.toArabicDigits(wird.endPage)
                                    } (${ArabicNormalizer.toArabicDigits(pageCount)} صفحة) • ${
                                        HijriDateFormatter.formatHijriArabic(wird.scheduledDate)
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!wird.isCompleted && (isMissed || isToday)) {
                                FilledTonalButton(
                                    onClick = { onToggleWirdCompleted(wird, true) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("wird_quick_done_${wird.dayIndex}")
                                ) {
                                    Text("تم ✓", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStartDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = HijriDateFormatter.epochDayToUtcMillis(selectedStartEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val pickedEpoch = HijriDateFormatter.utcMillisToEpochDay(millis)
                            selectedStartEpochDay = pickedEpoch
                            if (applyDatePickerDirectlyToActivePlan && dash.activePlan != null && dash.remainingDays > 0) {
                                onRecalibrateActivePlan(
                                    dash.remainingDays,
                                    pickedEpoch,
                                    SplitMode.fromDb(dash.activePlan.splitMode)
                                )
                            }
                        }
                        showStartDatePicker = false
                    },
                    modifier = Modifier.testTag("planner_date_picker_confirm")
                ) {
                    Text("تأكيد اليوم")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("إلغاء")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "اختر يوم بدء الختمة",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                    )
                }
            )
        }
    }
}
