package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranDao {
    @Query("SELECT * FROM surahs ORDER BY id ASC")
    fun observeAllSurahs(): Flow<List<SurahEntity>>

    @Query("SELECT COUNT(*) FROM surahs")
    suspend fun countSurahs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSurahs(surahs: List<SurahEntity>)

    @Query("SELECT COUNT(*) FROM ayahs")
    suspend fun countAyahs(): Int

    @Query("SELECT COUNT(*) FROM ayahs")
    fun observeAyahCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyahs(ayahs: List<AyahEntity>)

    @Query("SELECT * FROM ayahs WHERE page_number = :page ORDER BY id ASC")
    fun observeAyahsByPage(page: Int): Flow<List<AyahEntity>>

    @Query("SELECT * FROM ayahs WHERE page_number = :page ORDER BY id ASC")
    suspend fun getAyahsByPage(page: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs ORDER BY id ASC")
    suspend fun getAllAyahs(): List<AyahEntity>

    @Query(
        """
        SELECT ayahs.* FROM ayahs
        JOIN ayahs_fts ON ayahs.id = ayahs_fts.rowid
        WHERE ayahs_fts MATCH :ftsQuery
        ORDER BY ayahs.id ASC
        LIMIT 80
        """
    )
    suspend fun searchAyahsFts(ftsQuery: String): List<AyahEntity>

    @Query(
        """
        SELECT * FROM ayahs
        WHERE text_normalized LIKE '%' || :normalizedQuery || '%'
        ORDER BY id ASC
        LIMIT 80
        """
    )
    suspend fun searchAyahsLike(normalizedQuery: String): List<AyahEntity>

    @Query(
        """
        SELECT page_number AS pageNumber,
               MIN(id) AS startAyahId,
               MAX(id) AS endAyahId,
               SUM(char_weight) AS charWeight
        FROM ayahs
        GROUP BY page_number
        ORDER BY page_number ASC
        """
    )
    suspend fun getPageWeights(): List<PageWeightRow>
}

data class PageWeightRow(
    val pageNumber: Int,
    val startAyahId: Int,
    val endAyahId: Int,
    val charWeight: Int
)

@Dao
interface KhatmaDao {
    @Query("SELECT * FROM khatma_plans WHERE status = 'ACTIVE' ORDER BY created_at DESC LIMIT 1")
    fun observeActivePlan(): Flow<KhatmaPlanEntity?>

    @Query("SELECT * FROM khatma_plans WHERE status = 'ACTIVE' ORDER BY created_at DESC LIMIT 1")
    suspend fun getActivePlan(): KhatmaPlanEntity?

    @Query("SELECT * FROM khatma_plans ORDER BY created_at DESC")
    fun observeAllPlans(): Flow<List<KhatmaPlanEntity>>

    @Query("SELECT * FROM khatma_plans ORDER BY created_at DESC")
    suspend fun getAllPlans(): List<KhatmaPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: KhatmaPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: KhatmaPlanEntity)

    @Query("UPDATE khatma_plans SET status = 'ARCHIVED' WHERE status = 'ACTIVE'")
    suspend fun archiveActivePlans()

    @Query("SELECT * FROM daily_wirds WHERE plan_id = :planId ORDER BY day_index ASC")
    fun observeWirdsForPlan(planId: Long): Flow<List<DailyWirdEntity>>

    @Query("SELECT * FROM daily_wirds WHERE plan_id = :planId ORDER BY day_index ASC")
    suspend fun getWirdsForPlan(planId: Long): List<DailyWirdEntity>

    @Query("SELECT * FROM daily_wirds ORDER BY plan_id ASC, day_index ASC")
    suspend fun getAllWirds(): List<DailyWirdEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWirds(wirds: List<DailyWirdEntity>)

    @Update
    suspend fun updateWird(wird: DailyWirdEntity)

    @Query("DELETE FROM daily_wirds WHERE plan_id = :planId AND is_completed = 0")
    suspend fun deleteUncompletedWirds(planId: Long)

    @Query("DELETE FROM khatma_plans")
    suspend fun clearAllPlans()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY created_at DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY created_at DESC")
    suspend fun getAllBookmarks(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Update
    suspend fun updateBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)

    @Query("DELETE FROM bookmarks")
    suspend fun clearBookmarks()
}

@Dao
interface ReadingLogDao {
    @Query("SELECT * FROM reading_logs ORDER BY date DESC")
    fun observeLogs(): Flow<List<ReadingLogEntity>>

    @Query("SELECT * FROM reading_logs ORDER BY date DESC")
    suspend fun getAllLogs(): List<ReadingLogEntity>

    @Query("SELECT * FROM reading_logs WHERE date = :epochDay LIMIT 1")
    suspend fun getLogForDate(epochDay: Long): ReadingLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: ReadingLogEntity)

    @Query("DELETE FROM reading_logs")
    suspend fun clearLogs()
}

@Dao
interface AudioTimingDao {
    @Query("SELECT * FROM audio_timings WHERE reciter_id = :reciterId AND surah_id = :surahId ORDER BY ayah_number ASC")
    suspend fun getTimingsForSurah(reciterId: String, surahId: Int): List<AudioTimingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimings(timings: List<AudioTimingEntity>)

    @Query("DELETE FROM audio_timings WHERE reciter_id = :reciterId")
    suspend fun deleteTimingsForReciter(reciterId: String)
}
