package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.ArabicNormalizer
import com.example.domain.KhatmaDuaProvider
import com.example.ui.theme.LocalWirdiColors
import com.example.ui.theme.QuranFontFamily
import kotlin.math.min

/**
 * Geometric 8-pointed Islamic Rub el Hizb emblem drawn cleanly on Canvas.
 */
@Composable
fun RubElHizbEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    color: Color = LocalWirdiColors.current.gold,
    centerText: String? = null,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val side = min(this.size.width, this.size.height) * 0.64f
            val topLeft = Offset((this.size.width - side) / 2f, (this.size.height - side) / 2f)
            val stroke = Stroke(width = 1.6.dp.toPx())
            drawRect(color = color, topLeft = topLeft, size = Size(side, side), style = stroke)
            rotate(degrees = 45f) {
                drawRect(color = color, topLeft = topLeft, size = Size(side, side), style = stroke)
            }
        }
        if (centerText != null) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = textColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Rich deep-emerald hero container with subtle geometric gold corner lattice on Canvas.
 */
@Composable
fun EmeraldHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val extra = LocalWirdiColors.current
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(extra.heroStart, extra.heroEnd)
                )
            )
            .drawBehind {
                val patternColor = extra.gold.copy(alpha = 0.14f)
                val stroke = Stroke(width = 1.dp.toPx())
                // Decorative geometric star watermark on the far edge
                val radius = size.height * 0.42f
                val cx = size.width * 0.14f
                val cy = size.height * 0.25f
                val rectSide = radius * 1.1f
                drawRect(
                    color = patternColor,
                    topLeft = Offset(cx - rectSide / 2f, cy - rectSide / 2f),
                    size = Size(rectSide, rectSide),
                    style = stroke
                )
                rotate(45f, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = patternColor,
                        topLeft = Offset(cx - rectSide / 2f, cy - rectSide / 2f),
                        size = Size(rectSide, rectSide),
                        style = stroke
                    )
                }
                // Hairline inner manuscript gold frame
                val inset = 8.dp.toPx()
                drawRoundRect(
                    color = extra.gold.copy(alpha = 0.26f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            .padding(20.dp)
    ) {
        Column(content = content)
    }
}

/**
 * Illuminated Madinah-style Surah header cartouche with gold geometric borders.
 */
@Composable
fun SurahHeaderCartouche(
    surahName: String,
    revelationType: String,
    ayahCount: Int,
    modifier: Modifier = Modifier,
    quranFontFamily: FontFamily = QuranFontFamily
) {
    val extra = LocalWirdiColors.current
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(extra.goldContainer.copy(alpha = if (extra.isDark) 0.55f else 0.65f))
            .border(1.2.dp, extra.parchmentBorder, RoundedCornerShape(14.dp))
            .drawBehind {
                val inset = 4.dp.toPx()
                drawRoundRect(
                    color = extra.gold.copy(alpha = 0.55f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = revelationType,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "سُورَةُ $surahName",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = quranFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = primary,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = "${ArabicNormalizer.toArabicDigits(ayahCount)} آية",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Circular progress ring for Khatma / daily Wird percentage.
 */
@Composable
fun KhatmaProgressRing(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    trackColor: Color = Color.White.copy(alpha = 0.22f),
    indicatorColor: Color = LocalWirdiColors.current.gold,
    textColor: Color = Color.White
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 6.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = indicatorColor,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Manuscript double-line divider with centered diamond ornament.
 */
@Composable
fun ManuscriptDivider(modifier: Modifier = Modifier) {
    val gold = LocalWirdiColors.current.parchmentBorder
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val midY = size.height / 2f
        val midX = size.width / 2f
        val gap = 14.dp.toPx()
        drawLine(gold.copy(alpha = 0.7f), Offset(0f, midY), Offset(midX - gap, midY), 1.dp.toPx())
        drawLine(gold.copy(alpha = 0.7f), Offset(midX + gap, midY), Offset(size.width, midY), 1.dp.toPx())
        val d = 5.dp.toPx()
        val diamond = Path().apply {
            moveTo(midX, midY - d)
            lineTo(midX + d, midY)
            lineTo(midX, midY + d)
            lineTo(midX - d, midY)
            close()
        }
        drawPath(diamond, color = gold)
    }
}

/**
 * Serene celebration & Khatma Completion Supplication dialog (دعاء ختم القرآن الكريم).
 */
@Composable
fun KhatmaDuaDialog(
    isCelebration: Boolean,
    onDismiss: () -> Unit,
    onStartNewKhatma: (() -> Unit)? = null
) {
    val extra = LocalWirdiColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = extra.mushafPaper,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .border(1.5.dp, extra.parchmentBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RubElHizbEmblem(
                    size = 48.dp,
                    color = extra.gold,
                    centerText = "۞",
                    textColor = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isCelebration) "هنيئاً لك إتمام الختمة المباركة" else "دعاء ختم القرآن الكريم",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                if (isCelebration) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "تقبّل الله منك تلاوتك وجعل القرآن الكريم ربيع قلبك ونور صدرك",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                ManuscriptDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KhatmaDuaProvider.paragraphs.forEach { paragraph ->
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = QuranFontFamily,
                                fontSize = 20.sp,
                                lineHeight = 36.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("close_khatma_dua_button")
                    ) {
                        Text("إغلاق")
                    }
                    if (onStartNewKhatma != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onStartNewKhatma()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_new_khatma_after_dua_button")
                        ) {
                            Text("بدء ختمة جديدة")
                        }
                    }
                }
            }
        }
    }
}
