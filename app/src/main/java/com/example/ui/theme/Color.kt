package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// --- Day / Mushaf Paper (نهاري ورقي) ---
val PaperBg = Color(0xFFFAF6EE)
val PaperSurface = Color(0xFFF3ECDE)
val PaperCard = Color(0xFFFFFDF9)
val PaperEmerald = Color(0xFF0E5A43)
val PaperEmeraldDark = Color(0xFF083A2B)
val PaperEmeraldContainer = Color(0xFFD6ECE3)
val PaperGold = Color(0xFFB5861F)
val PaperGoldSoft = Color(0xFFF4E6C4)
val PaperInk = Color(0xFF18241E)
val PaperInkMuted = Color(0xFF4D5D55)
val PaperOutline = Color(0xFFD9CEB8)

// --- Warm Sepia (ليلي دافئ) ---
val SepiaBg = Color(0xFFEFE3CC)
val SepiaSurface = Color(0xFFE4D3B4)
val SepiaCard = Color(0xFFF5ECDA)
val SepiaEmerald = Color(0xFF21543C)
val SepiaEmeraldDark = Color(0xFF163B2A)
val SepiaEmeraldContainer = Color(0xFFD1DFCF)
val SepiaGold = Color(0xFF9E6E14)
val SepiaGoldSoft = Color(0xFFE8D5AD)
val SepiaInk = Color(0xFF2B2016)
val SepiaInkMuted = Color(0xFF5D4B3A)
val SepiaOutline = Color(0xFFCBB692)

// --- OLED Dark (داكن OLED) ---
val OledBg = Color(0xFF000000)
val OledSurface = Color(0xFF101513)
val OledCard = Color(0xFF161C19)
val OledEmerald = Color(0xFF4FB989)
val OledEmeraldDark = Color(0xFF0C3E2E)
val OledEmeraldContainer = Color(0xFF133629)
val OledGold = Color(0xFFE2BF68)
val OledGoldSoft = Color(0xFF2E2614)
val OledInk = Color(0xFFECE7DB)
val OledInkMuted = Color(0xFFA2AEA7)
val OledOutline = Color(0xFF29352F)

// --- Dedicated Mushaf Night Reading: Soft Charcoal (فحمي هادئ لتقليل إجهاد العين) ---
val NightCharcoalBg = Color(0xFF0B0E0D)
val NightCharcoalSurface = Color(0xFF131816)
val NightCharcoalCard = Color(0xFF171D1A)
val NightCharcoalPaper = Color(0xFF121614)
val NightCharcoalEmerald = Color(0xFF56B38A)
val NightCharcoalEmeraldContainer = Color(0xFF163529)
val NightCharcoalGold = Color(0xFFD2B26B)
val NightCharcoalGoldSoft = Color(0xFF282214)
val NightCharcoalInk = Color(0xFFDDD3BF)       // Warm parchment ivory — eliminates harsh white glare
val NightCharcoalInkMuted = Color(0xFF9AA39C)
val NightCharcoalOutline = Color(0xFF2B3530)
val NightCharcoalBorder = Color(0xFF473E28)

// --- Dedicated Mushaf Night Reading: True OLED (أسود OLED للظلام الدامس) ---
val NightOledPaper = Color(0xFF060807)
val NightOledInk = Color(0xFFD6CEBE)
val NightOledGold = Color(0xFFC8A960)
val NightOledBorder = Color(0xFF3A321F)

// Dedicated Ayah end-number colors (refined manuscript teal-emerald, distinct from verse ink & gold borders)
val PaperAyahNumber = Color(0xFF156B5C)
val SepiaAyahNumber = Color(0xFF1E6352)
val OledAyahNumber = Color(0xFF56C2A8)
val NightCharcoalAyahNumber = Color(0xFF5FB89F)
val NightOledAyahNumber = Color(0xFF52A890)

// Semantic status colors
val AlertAmberLight = Color(0xFF9A5B00)
val AlertAmberContainerLight = Color(0xFFFFEED6)
val AlertAmberDark = Color(0xFFFFB74D)
val AlertAmberContainerDark = Color(0xFF33240C)

@Immutable
data class WirdiExtraColors(
    val gold: Color,
    val goldContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val mushafPaper: Color,
    val parchmentBorder: Color,
    val ayahHighlight: Color,
    val ayahNumberColor: Color,
    val alertAccent: Color,
    val alertContainer: Color,
    val isDark: Boolean
)
