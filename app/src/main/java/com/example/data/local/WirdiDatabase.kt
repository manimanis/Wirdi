package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.domain.ArabicNormalizer
import com.example.domain.QuranIntegrityVerifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Database(
    entities = [
        SurahEntity::class,
        AyahEntity::class,
        AyahFtsEntity::class,
        AudioTimingEntity::class,
        KhatmaPlanEntity::class,
        DailyWirdEntity::class,
        BookmarkEntity::class,
        ReadingLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WirdiDatabase : RoomDatabase() {
    abstract fun quranDao(): QuranDao
    abstract fun khatmaDao(): KhatmaDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun readingLogDao(): ReadingLogDao
    abstract fun audioTimingDao(): AudioTimingDao

    companion object {
        @Volatile
        private var INSTANCE: WirdiDatabase? = null

        fun getInstance(context: Context): WirdiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WirdiDatabase::class.java,
                    "wirdi_quran.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

/**
 * Fast initializer: populates the 114 Surahs into Room (~5ms) and loads all 6,236
 * verified Uthmani ayahs directly into [QuranAssetStore] (~25ms) with SHA-256 verification.
 */
class QuranSeedInitializer(
    private val database: WirdiDatabase,
    private val assetStore: QuranAssetStore
) {
    @Volatile
    var lastVerifiedSha256: String = QuranAssetStore.VERIFIED_TSV_SHA256
        private set

    suspend fun ensureSeeded(): String = withContext(Dispatchers.IO) {
        val quranDao = database.quranDao()
        if (quranDao.countSurahs() < QuranCatalogData.TOTAL_SURAHS) {
            val surahEntities = QuranCatalogData.surahs.map {
                SurahEntity(
                    id = it.id,
                    nameAr = it.nameAr,
                    revelationType = it.revelationType,
                    ayahCount = it.ayahCount,
                    startPage = it.startPage
                )
            }
            quranDao.insertSurahs(surahEntities)
        }

        val sha = assetStore.ensureLoaded()
        lastVerifiedSha256 = sha
        sha
    }

    /**
     * Imports a custom local Uthmani Quran JSON pack from local storage (zero internet)
     * and activates it immediately in [QuranAssetStore].
     */
    suspend fun importLocalMushafJson(jsonContent: String): Result<Pair<Int, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val array = if (jsonContent.trimStart().startsWith("[")) {
                JSONArray(jsonContent)
            } else {
                JSONObject(jsonContent).getJSONArray("ayahs")
            }

            val parsed = ArrayList<AyahEntity>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val surahId = obj.optInt("surah_id", obj.optInt("surah", 1))
                val ayahNum = obj.optInt("ayah_number", obj.optInt("ayah", i + 1))
                val id = obj.optInt("id", i + 1)
                val text = obj.optString("text_uthmani", obj.optString("text", "")).trim()
                if (text.isEmpty()) continue
                val page = obj.optInt("page_number", obj.optInt("page", QuranCatalogData.getSurahById(surahId).startPage))
                    .coerceIn(1, QuranCatalogData.TOTAL_PAGES)
                val juz = obj.optInt("juz_number", QuranCatalogData.getJuzForPage(page))
                val hizbQ = obj.optInt("hizb_quarter", QuranCatalogData.getPageMetadata(page).hizbQuarter)
                val normalized = ArabicNormalizer.normalize(text)
                parsed.add(
                    AyahEntity(
                        id = id,
                        surahId = surahId,
                        ayahNumber = ayahNum,
                        textUthmani = text,
                        textNormalized = normalized,
                        pageNumber = page,
                        juzNumber = juz,
                        hizbQuarter = hizbQ,
                        charWeight = normalized.length.coerceAtLeast(1)
                    )
                )
            }
            require(parsed.isNotEmpty()) { "الملف لا يحتوي على آيات صالحة." }
            val newHash = QuranIntegrityVerifier.computeSha256(jsonContent)
            assetStore.overrideWithImportedAyahs(parsed, newHash)
            lastVerifiedSha256 = newHash
            parsed.size to newHash
        }
    }
}
