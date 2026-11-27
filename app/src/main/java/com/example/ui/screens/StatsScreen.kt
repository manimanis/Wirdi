package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.ArabicNormalizer
import com.example.domain.HijriDateFormatter
import com.example.domain.WirdPlannerEngine
import com.example.ui.theme.LocalWirdiColors
import com.example.ui.viewmodel.WirdiUiState
import java.util.Calendar

@Composable
fun StatsScreen(
    uiState: WirdiUiState,
    onShowKhatmaDua: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalWirdiColors.current
    val dash = uiState.dashboard
    val nowCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) }

    val completedDaySet = remember(uiState.readingLogs) {
        uiState.readingLogs.filter { it.pagesRead > 0 }.map { it.date }.toSet()
    }
    val estReadingMinutes = remember(dash.totalPagesReadEver) {
        WirdPlannerEngine.estimateMinutesForPages(dash.totalPagesReadEver)
    }
    val (leadingEmpty, monthEpochDays) = remember(displayYear, displayMonth) {
        HijriDateFormatter.getMonthGrid(displayYear, displayMonth)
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
                            text = "الإنجاز والإحصائيات",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "متابعة مواظبتك اليومية وسجل ختماتك المباركة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onShowKhatmaDua,
                        modifier = Modifier.testTag("stats_khatma_dua_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("دعاء الختم")
                    }
                }
            }

            // 2x2 Key Metrics Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            icon = Icons.Filled.LocalFireDepartment,
                            iconTint = extra.gold,
                            value = "${ArabicNormalizer.toArabicDigits(dash.currentStreakDays)} يوم",
                            label = "سلسلة الأيام المتتالية",
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            icon = Icons.Filled.MenuBook,
                            iconTint = MaterialTheme.colorScheme.primary,
                            value = "${ArabicNormalizer.toArabicDigits(dash.totalPagesReadEver)} صفحة",
                            label = "إجمالي الصفحات المقروءة",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            icon = Icons.Filled.Headphones,
                            iconTint = MaterialTheme.colorScheme.primary,
                            value = "${ArabicNormalizer.toArabicDigits(estReadingMinutes + dash.totalAudioMinutesEver)} دقيقة",
                            label = "وقت القراءة والاستماع",
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            icon = Icons.Filled.EmojiEvents,
                            iconTint = extra.gold,
                            value = "${ArabicNormalizer.toArabicDigits(dash.completedKhatmasCount)}",
                            label = "الختمات المكتملة",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Monthly Completed Days Calendar Heatmap
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stats_monthly_calendar"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    if (displayMonth == 0) {
                                        displayMonth = 11; displayYear--
                                    } else {
                                        displayMonth--
                                    }
                                }
                            ) { Text("‹", style = MaterialTheme.typography.headlineSmall) }

                            Text(
                                text = HijriDateFormatter.formatMonthYearGregorian(displayYear, displayMonth),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )

                            IconButton(
                                onClick = {
                                    if (displayMonth == 11) {
                                        displayMonth = 0; displayYear++
                                    } else {
                                        displayMonth++
                                    }
                                }
                            ) { Text("›", style = MaterialTheme.typography.headlineSmall) }
                        }

                        // Arabic Weekday Headers
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت").forEach { dayName ->
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Calendar Rows (7 columns)
                        val totalCells = leadingEmpty + monthEpochDays.size
                        val rowCount = (totalCells + 6) / 7
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (r in 0 until rowCount) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    for (c in 0 until 7) {
                                        val idx = r * 7 + c
                                        val dayIdx = idx - leadingEmpty
                                        if (dayIdx in monthEpochDays.indices) {
                                            val epoch = monthEpochDays[dayIdx]
                                            val isCompleted = epoch in completedDaySet
                                            val isToday = epoch == dash.todayEpochDay
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isCompleted -> MaterialTheme.colorScheme.primary
                                                            isToday -> extra.goldContainer
                                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = ArabicNormalizer.toArabicDigits(dayIdx + 1),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (isCompleted || isToday) FontWeight.Bold else FontWeight.Normal
                                                    ),
                                                    color = when {
                                                        isCompleted -> MaterialTheme.colorScheme.onPrimary
                                                        isToday -> extra.gold
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(MaterialTheme.colorScheme.primary, "يوم مُنجز")
                            LegendDot(extra.goldContainer, "اليوم")
                        }
                    }
                }
            }

            // Khatma History List
            item {
                Text(
                    text = "سجل الختمات (${ArabicNormalizer.toArabicDigits(uiState.allPlans.size)})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (uiState.allPlans.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لم تبدأ أي ختمة بعد. انتقل إلى «خطة الختمة» لاختيار مدة الختمة المناسبة لك.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.allPlans, key = { it.id }) { plan ->
                    val statusLabel = when (plan.status) {
                        "COMPLETED" -> "مكتملة بحمد الله"
                        "ACTIVE" -> "جارية حالياً"
                        else -> "مؤرشفة"
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${ArabicNormalizer.toArabicDigits(plan.totalDays)} يوماً • البدء: ${
                                        HijriDateFormatter.formatHijriArabic(plan.startDate)
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when (plan.status) {
                                    "COMPLETED" -> extra.goldContainer
                                    "ACTIVE" -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (plan.status) {
                                        "COMPLETED" -> extra.gold
                                        "ACTIVE" -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
