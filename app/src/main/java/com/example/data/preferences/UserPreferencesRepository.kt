package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.SplitMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wirdi_prefs")

enum class WirdiThemeMode(val key: String, val labelAr: String) {
    PAPER_DAY("PAPER_DAY", "نهاري ورقي"),
    WARM_SEPIA("WARM_SEPIA", "ليلي دافئ"),
    OLED_DARK("OLED_DARK", "داكن OLED");

    companion object {
        fun fromKey(key: String?): WirdiThemeMode = entries.firstOrNull { it.key == key } ?: PAPER_DAY
    }
}

enum class AyahDisplayMode(val key: String, val labelAr: String, val shortLabelAr: String) {
    PARAGRAPH("PARAGRAPH", "فقرة مصحفية متصلة", "فقرة متصلة"),
    VERSE_PER_LINE("VERSE_PER_LINE", "آية في كل سطر", "آية في كل سطر");

    companion object {
        fun fromKey(key: String?): AyahDisplayMode = entries.firstOrNull { it.key == key } ?: PARAGRAPH
    }
}

enum class QuranFontStyle(val key: String, val labelAr: String, val descAr: String) {
    AMIRI_QURAN("AMIRI_QURAN", "أميري قرآن", "خط مصحفي عثماني تقليدي"),
    SCHEHERAZADE("SCHEHERAZADE", "شهرزاد النسخ", "نسخ واضح بتشكيل متناسق"),
    AMIRI("AMIRI", "أميري كلاسيكي", "نسخ مطبعي أنيق ومتوازن"),
    NOTO_NASKH("NOTO_NASKH", "نوتو نسخ", "وضوح عالٍ للقراءة السريعة"),
    LATEEF("LATEEF", "لطيف", "خط عربي انسيابي مريح");

    companion object {
        fun fromKey(key: String?): QuranFontStyle = entries.firstOrNull { it.key == key } ?: AMIRI_QURAN
    }
}

enum class MushafNightPalette(val key: String, val labelAr: String, val descAr: String) {
    SOFT_CHARCOAL("SOFT_CHARCOAL", "فحمي هادئ", "تباين ناعم يمنع إجهاد العين"),
    TRUE_OLED("TRUE_OLED", "أسود OLED", "خلفية حالكة للظلام الدامس");

    companion object {
        fun fromKey(key: String?): MushafNightPalette = entries.firstOrNull { it.key == key } ?: SOFT_CHARCOAL
    }
}

data class UserPreferences(
    val themeMode: WirdiThemeMode = WirdiThemeMode.PAPER_DAY,
    val mushafNightMode: Boolean = false,
    val mushafNightPalette: MushafNightPalette = MushafNightPalette.SOFT_CHARCOAL,
    val mushafNightDimming: Float = 0.08f,
    val isBottomBarHidden: Boolean = false,
    val ayahDisplayMode: AyahDisplayMode = AyahDisplayMode.PARAGRAPH,
    val quranFontStyle: QuranFontStyle = QuranFontStyle.AMIRI_QURAN,
    val mushafFontSizeSp: Float = 24f,
    val isVerticalScrollMode: Boolean = false,
    val keepScreenOn: Boolean = true,
    val avoidCuttingAyah: Boolean = true,
    val defaultSplitMode: SplitMode = SplitMode.PAGES,
    val autoCompleteWirdOnLastPage: Boolean = true,
    val lastReadPage: Int = 1,
    val primaryReminderEnabled: Boolean = false,
    val primaryReminderHour: Int = 5,
    val primaryReminderMinute: Int = 30,
    val secondaryReminderEnabled: Boolean = false,
    val secondaryReminderHour: Int = 21,
    val secondaryReminderMinute: Int = 0,
    val audioPackTreeUri: String? = null,
    val audioPackReciterName: String = "لا توجد حزمة صوتية مضافة",
    val audioPlaybackSpeed: Float = 1.0f
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MUSHAF_NIGHT_MODE = booleanPreferencesKey("mushaf_night_mode")
        val MUSHAF_NIGHT_PALETTE = stringPreferencesKey("mushaf_night_palette")
        val MUSHAF_NIGHT_DIMMING = floatPreferencesKey("mushaf_night_dimming")
        val BOTTOM_BAR_HIDDEN = booleanPreferencesKey("bottom_bar_hidden")
        val AYAH_DISPLAY_MODE = stringPreferencesKey("ayah_display_mode")
        val QURAN_FONT_STYLE = stringPreferencesKey("quran_font_style")
        val MUSHAF_FONT_SIZE = floatPreferencesKey("mushaf_font_size")
        val VERTICAL_SCROLL = booleanPreferencesKey("vertical_scroll")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AVOID_CUTTING_AYAH = booleanPreferencesKey("avoid_cutting_ayah")
        val DEFAULT_SPLIT_MODE = stringPreferencesKey("default_split_mode")
        val AUTO_COMPLETE_WIRD = booleanPreferencesKey("auto_complete_wird")
        val LAST_READ_PAGE = intPreferencesKey("last_read_page")
        val PRIMARY_REMINDER_ENABLED = booleanPreferencesKey("primary_reminder_enabled")
        val PRIMARY_REMINDER_HOUR = intPreferencesKey("primary_reminder_hour")
        val PRIMARY_REMINDER_MINUTE = intPreferencesKey("primary_reminder_minute")
        val SECONDARY_REMINDER_ENABLED = booleanPreferencesKey("secondary_reminder_enabled")
        val SECONDARY_REMINDER_HOUR = intPreferencesKey("secondary_reminder_hour")
        val SECONDARY_REMINDER_MINUTE = intPreferencesKey("secondary_reminder_minute")
        val AUDIO_PACK_URI = stringPreferencesKey("audio_pack_uri")
        val AUDIO_PACK_RECITER = stringPreferencesKey("audio_pack_reciter")
        val AUDIO_SPEED = floatPreferencesKey("audio_speed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = WirdiThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            mushafNightMode = prefs[Keys.MUSHAF_NIGHT_MODE] ?: false,
            mushafNightPalette = MushafNightPalette.fromKey(prefs[Keys.MUSHAF_NIGHT_PALETTE]),
            mushafNightDimming = (prefs[Keys.MUSHAF_NIGHT_DIMMING] ?: 0.08f).coerceIn(0f, 0.45f),
            isBottomBarHidden = prefs[Keys.BOTTOM_BAR_HIDDEN] ?: false,
            ayahDisplayMode = AyahDisplayMode.fromKey(prefs[Keys.AYAH_DISPLAY_MODE]),
            quranFontStyle = QuranFontStyle.fromKey(prefs[Keys.QURAN_FONT_STYLE]),
            mushafFontSizeSp = (prefs[Keys.MUSHAF_FONT_SIZE] ?: 24f).coerceIn(18f, 36f),
            isVerticalScrollMode = prefs[Keys.VERTICAL_SCROLL] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            avoidCuttingAyah = prefs[Keys.AVOID_CUTTING_AYAH] ?: true,
            defaultSplitMode = SplitMode.fromDb(prefs[Keys.DEFAULT_SPLIT_MODE] ?: SplitMode.PAGES.dbValue),
            autoCompleteWirdOnLastPage = prefs[Keys.AUTO_COMPLETE_WIRD] ?: true,
            lastReadPage = (prefs[Keys.LAST_READ_PAGE] ?: 1).coerceIn(1, 604),
            primaryReminderEnabled = prefs[Keys.PRIMARY_REMINDER_ENABLED] ?: false,
            primaryReminderHour = prefs[Keys.PRIMARY_REMINDER_HOUR] ?: 5,
            primaryReminderMinute = prefs[Keys.PRIMARY_REMINDER_MINUTE] ?: 30,
            secondaryReminderEnabled = prefs[Keys.SECONDARY_REMINDER_ENABLED] ?: false,
            secondaryReminderHour = prefs[Keys.SECONDARY_REMINDER_HOUR] ?: 21,
            secondaryReminderMinute = prefs[Keys.SECONDARY_REMINDER_MINUTE] ?: 0,
            audioPackTreeUri = prefs[Keys.AUDIO_PACK_URI],
            audioPackReciterName = prefs[Keys.AUDIO_PACK_RECITER] ?: "لا توجد حزمة صوتية مضافة",
            audioPlaybackSpeed = prefs[Keys.AUDIO_SPEED] ?: 1.0f
        )
    }

    suspend fun getCurrent(): UserPreferences = preferencesFlow.first()

    suspend fun setThemeMode(mode: WirdiThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setMushafNightMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MUSHAF_NIGHT_MODE] = enabled }
    }

    suspend fun setMushafNightPalette(palette: MushafNightPalette) {
        context.dataStore.edit { it[Keys.MUSHAF_NIGHT_PALETTE] = palette.key }
    }

    suspend fun setMushafNightDimming(level: Float) {
        context.dataStore.edit { it[Keys.MUSHAF_NIGHT_DIMMING] = level.coerceIn(0f, 0.45f) }
    }

    suspend fun setBottomBarHidden(hidden: Boolean) {
        context.dataStore.edit { it[Keys.BOTTOM_BAR_HIDDEN] = hidden }
    }

    suspend fun setAyahDisplayMode(mode: AyahDisplayMode) {
        context.dataStore.edit { it[Keys.AYAH_DISPLAY_MODE] = mode.key }
    }

    suspend fun setQuranFontStyle(style: QuranFontStyle) {
        context.dataStore.edit { it[Keys.QURAN_FONT_STYLE] = style.key }
    }

    suspend fun setMushafFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.MUSHAF_FONT_SIZE] = sizeSp.coerceIn(18f, 36f) }
    }

    suspend fun setVerticalScrollMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VERTICAL_SCROLL] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setAvoidCuttingAyah(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AVOID_CUTTING_AYAH] = enabled }
    }

    suspend fun setDefaultSplitMode(mode: SplitMode) {
        context.dataStore.edit { it[Keys.DEFAULT_SPLIT_MODE] = mode.dbValue }
    }

    suspend fun setAutoCompleteWird(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_COMPLETE_WIRD] = enabled }
    }

    suspend fun setLastReadPage(page: Int) {
        context.dataStore.edit { it[Keys.LAST_READ_PAGE] = page.coerceIn(1, 604) }
    }

    suspend fun setPrimaryReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.PRIMARY_REMINDER_ENABLED] = enabled
            it[Keys.PRIMARY_REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.PRIMARY_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSecondaryReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.SECONDARY_REMINDER_ENABLED] = enabled
            it[Keys.SECONDARY_REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.SECONDARY_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setAudioPack(treeUri: String?, reciterName: String) {
        context.dataStore.edit {
            if (treeUri == null) it.remove(Keys.AUDIO_PACK_URI) else it[Keys.AUDIO_PACK_URI] = treeUri
            it[Keys.AUDIO_PACK_RECITER] = reciterName
        }
    }

    suspend fun setAudioPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.AUDIO_SPEED] = speed }
    }
}
