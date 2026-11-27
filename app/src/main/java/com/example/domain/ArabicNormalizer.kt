package com.example.domain

/**
 * Arabic text normalizer for instant offline Quranic full-text search.
 * Removes diacritics (Tashkeel), Uthmani pause/recitation marks, tatweel,
 * and unifies Alif variants, Ta Marbuta, and Alif Maqsura.
 */
object ArabicNormalizer {

    // Diacritics, Quranic annotation marks (U+0610..U+061A, U+064B..U+065F, U+0670, U+06D6..U+06ED)
    private val DIACRITICS_REGEX = Regex(
        "[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06DC\u06DF-\u06E8\u06EA-\u06ED\u0640]"
    )
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val stripped = DIACRITICS_REGEX.replace(input, "")
        val sb = StringBuilder(stripped.length)
        for (ch in stripped) {
            when (ch) {
                '\u0622', '\u0623', '\u0625', '\u0671' -> sb.append('\u0627') // آ أ إ ٱ -> ا
                '\u0629' -> sb.append('\u0647') // ة -> ه
                '\u0649' -> sb.append('\u064A') // ى -> ي
                '\u0624' -> sb.append('\u0648') // ؤ -> و
                '\u0626' -> sb.append('\u064A') // ئ -> ي
                '\u06DD', '\u06DE', '\u06E9' -> Unit // Ignore end-of-ayah, rub-el-hizb, sajda symbols
                else -> sb.append(ch)
            }
        }
        return MULTI_SPACE_REGEX.replace(sb.toString().trim(), " ")
    }

    /**
     * Converts Western ASCII digits (0-9) to Eastern Arabic-Indic digits (٠-٩)
     * for authentic Arabic typography across Mushaf headers and verse medallions.
     */
    fun toArabicDigits(value: Int): String = toArabicDigits(value.toString())

    fun toArabicDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '0'..'9') {
                sb.append(('٠'.code + (ch - '0')).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Formats an ayah number inside an ornate Quranic verse-end medallion. */
    fun formatAyahEndMark(ayahNumber: Int): String = " ﴿${toArabicDigits(ayahNumber)}﴾ "
}
