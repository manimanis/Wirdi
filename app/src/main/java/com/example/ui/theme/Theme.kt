package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.preferences.MushafNightPalette
import com.example.data.preferences.WirdiThemeMode

private val PaperDayScheme = lightColorScheme(
    primary = PaperEmerald,
    onPrimary = Color.White,
    primaryContainer = PaperEmeraldContainer,
    onPrimaryContainer = PaperEmeraldDark,
    secondary = PaperGold,
    onSecondary = Color.White,
    secondaryContainer = PaperGoldSoft,
    onSecondaryContainer = PaperInk,
    tertiary = PaperEmeraldDark,
    background = PaperBg,
    onBackground = PaperInk,
    surface = PaperCard,
    onSurface = PaperInk,
    surfaceVariant = PaperSurface,
    onSurfaceVariant = PaperInkMuted,
    outline = PaperOutline,
    outlineVariant = PaperOutline
)

private val WarmSepiaScheme = lightColorScheme(
    primary = SepiaEmerald,
    onPrimary = Color(0xFFFFFBF2),
    primaryContainer = SepiaEmeraldContainer,
    onPrimaryContainer = SepiaEmeraldDark,
    secondary = SepiaGold,
    onSecondary = Color(0xFFFFFBF2),
    secondaryContainer = SepiaGoldSoft,
    onSecondaryContainer = SepiaInk,
    tertiary = SepiaEmeraldDark,
    background = SepiaBg,
    onBackground = SepiaInk,
    surface = SepiaCard,
    onSurface = SepiaInk,
    surfaceVariant = SepiaSurface,
    onSurfaceVariant = SepiaInkMuted,
    outline = SepiaOutline,
    outlineVariant = SepiaOutline
)

private val OledDarkScheme = darkColorScheme(
    primary = OledEmerald,
    onPrimary = Color(0xFF042218),
    primaryContainer = OledEmeraldContainer,
    onPrimaryContainer = Color(0xFFC4F0DA),
    secondary = OledGold,
    onSecondary = Color(0xFF281D03),
    secondaryContainer = OledGoldSoft,
    onSecondaryContainer = Color(0xFFF7E4AC),
    tertiary = OledEmerald,
    background = OledBg,
    onBackground = OledInk,
    surface = OledCard,
    onSurface = OledInk,
    surfaceVariant = OledSurface,
    onSurfaceVariant = OledInkMuted,
    outline = OledOutline,
    outlineVariant = OledOutline
)

private val MushafNightCharcoalScheme = darkColorScheme(
    primary = NightCharcoalEmerald,
    onPrimary = Color(0xFF052016),
    primaryContainer = NightCharcoalEmeraldContainer,
    onPrimaryContainer = Color(0xFFBCE6D1),
    secondary = NightCharcoalGold,
    onSecondary = Color(0xFF261C05),
    secondaryContainer = NightCharcoalGoldSoft,
    onSecondaryContainer = Color(0xFFEBDCAC),
    tertiary = NightCharcoalEmerald,
    background = NightCharcoalBg,
    onBackground = NightCharcoalInk,
    surface = NightCharcoalCard,
    onSurface = NightCharcoalInk,
    surfaceVariant = NightCharcoalSurface,
    onSurfaceVariant = NightCharcoalInkMuted,
    outline = NightCharcoalOutline,
    outlineVariant = NightCharcoalOutline
)

private val MushafNightOledScheme = darkColorScheme(
    primary = NightCharcoalEmerald,
    onPrimary = Color(0xFF031A12),
    primaryContainer = OledEmeraldContainer,
    onPrimaryContainer = Color(0xFFB5E3CC),
    secondary = NightOledGold,
    onSecondary = Color(0xFF221903),
    secondaryContainer = OledGoldSoft,
    onSecondaryContainer = Color(0xFFE5D4A0),
    tertiary = NightCharcoalEmerald,
    background = OledBg,
    onBackground = NightOledInk,
    surface = OledSurface,
    onSurface = NightOledInk,
    surfaceVariant = OledCard,
    onSurfaceVariant = OledInkMuted,
    outline = OledOutline,
    outlineVariant = OledOutline
)

private val PaperExtra = WirdiExtraColors(
    gold = PaperGold,
    goldContainer = PaperGoldSoft,
    heroStart = Color(0xFF0E5A43),
    heroEnd = Color(0xFF073426),
    mushafPaper = Color(0xFFFCF8F0),
    parchmentBorder = Color(0xFFCBB279),
    ayahHighlight = Color(0x38D4AF37),
    ayahNumberColor = PaperAyahNumber,
    alertAccent = AlertAmberLight,
    alertContainer = AlertAmberContainerLight,
    isDark = false
)

private val SepiaExtra = WirdiExtraColors(
    gold = SepiaGold,
    goldContainer = SepiaGoldSoft,
    heroStart = Color(0xFF22543D),
    heroEnd = Color(0xFF153827),
    mushafPaper = Color(0xFFF3E8D2),
    parchmentBorder = Color(0xFFB5935A),
    ayahHighlight = Color(0x38B8860B),
    ayahNumberColor = SepiaAyahNumber,
    alertAccent = AlertAmberLight,
    alertContainer = Color(0xFFEBD4AE),
    isDark = false
)

private val OledExtra = WirdiExtraColors(
    gold = OledGold,
    goldContainer = OledGoldSoft,
    heroStart = Color(0xFF0D4433),
    heroEnd = Color(0xFF062018),
    mushafPaper = Color(0xFF0A0D0C),
    parchmentBorder = Color(0xFF5A4B28),
    ayahHighlight = Color(0x35E2BF68),
    ayahNumberColor = OledAyahNumber,
    alertAccent = AlertAmberDark,
    alertContainer = AlertAmberContainerDark,
    isDark = true
)

private val MushafNightCharcoalExtra = WirdiExtraColors(
    gold = NightCharcoalGold,
    goldContainer = NightCharcoalGoldSoft,
    heroStart = Color(0xFF0E3C2D),
    heroEnd = Color(0xFF071F17),
    mushafPaper = NightCharcoalPaper,
    parchmentBorder = NightCharcoalBorder,
    ayahHighlight = Color(0x2ED2B26B),
    ayahNumberColor = NightCharcoalAyahNumber,
    alertAccent = AlertAmberDark,
    alertContainer = AlertAmberContainerDark,
    isDark = true
)

private val MushafNightOledExtra = WirdiExtraColors(
    gold = NightOledGold,
    goldContainer = OledGoldSoft,
    heroStart = Color(0xFF0A3326),
    heroEnd = Color(0xFF041711),
    mushafPaper = NightOledPaper,
    parchmentBorder = NightOledBorder,
    ayahHighlight = Color(0x2CC8A960),
    ayahNumberColor = NightOledAyahNumber,
    alertAccent = AlertAmberDark,
    alertContainer = AlertAmberContainerDark,
    isDark = true
)

val LocalWirdiColors = staticCompositionLocalOf { PaperExtra }

@Composable
fun WirdiTheme(
    themeMode: WirdiThemeMode = WirdiThemeMode.PAPER_DAY,
    mushafNightOverride: MushafNightPalette? = null,
    content: @Composable () -> Unit
) {
    val colorScheme = when (mushafNightOverride) {
        MushafNightPalette.SOFT_CHARCOAL -> MushafNightCharcoalScheme
        MushafNightPalette.TRUE_OLED -> MushafNightOledScheme
        null -> when (themeMode) {
            WirdiThemeMode.PAPER_DAY -> PaperDayScheme
            WirdiThemeMode.WARM_SEPIA -> WarmSepiaScheme
            WirdiThemeMode.OLED_DARK -> OledDarkScheme
        }
    }
    val extraColors = when (mushafNightOverride) {
        MushafNightPalette.SOFT_CHARCOAL -> MushafNightCharcoalExtra
        MushafNightPalette.TRUE_OLED -> MushafNightOledExtra
        null -> when (themeMode) {
            WirdiThemeMode.PAPER_DAY -> PaperExtra
            WirdiThemeMode.WARM_SEPIA -> SepiaExtra
            WirdiThemeMode.OLED_DARK -> OledExtra
        }
    }

    CompositionLocalProvider(LocalWirdiColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WirdiTypography,
            content = content
        )
    }
}
