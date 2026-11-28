package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.backup.LocalBackupManager
import com.example.data.local.AudioTimingEntity
import com.example.data.local.AyahEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.DailyWirdEntity
import com.example.data.local.KhatmaPlanEntity
import com.example.data.local.QuranAssetStore
import com.example.data.local.QuranCatalogData
import com.example.data.local.QuranSeedInitializer
import com.example.data.local.ReadingLogEntity
import com.example.data.local.SurahEntity
import com.example.data.local.WirdiDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.ArabicNormalizer
import com.example.domain.HijriDateFormatter
import com.example.domain.PageWeightInfo
import com.example.domain.SplitMode
import com.example.domain.WirdPlannerEngine
import com.example.domain.WirdSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class WirdiRepository(
    private val context: Context,
    private val database: WirdiDatabase,
    private val quranAssetStore: QuranAssetStore,
    private val seedInitializer: QuranSeedInitializer,
    val preferences: UserPreferencesRepository,
    private val backupManager: LocalBackupManager
) {
    private val quranDao = database.quranDao()
    private val khatmaDao = database.khatmaDao()
    private val bookmarkDao = database.bookmarkDao()
    private val readingLogDao = database.readingLogDao()
    private val audioTimingDao = database.audioTimingDao()

    val surahsFlow: Flow<List<SurahEntity>> = quranDao.observeAllSurahs()
    val ayahCountFlow: Flow<Int> = quranAssetStore.ayahCount
    val activePlanFlow: Flow<KhatmaPlanEntity?> = khatmaDao.observeActivePlan()
    val allPlansFlow: Flow<List<KhatmaPlanEntity>> = khatmaDao.observeAllPlans()
    val bookmarksFlow: Flow<List<BookmarkEntity>> = bookmarkDao.observeBookmarks()
    val readingLogsFlow: Flow<List<ReadingLogEntity>> = readingLogDao.observeLogs()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeWirdsFlow: Flow<List<DailyWirdEntity>> = activePlanFlow.flatMapLatest { plan ->
        if (plan == null) flowOf(emptyList()) else khatmaDao.observeWirdsForPlan(plan.id)
    }

    suspend fun initializeDatabase(): String = seedInitializer.ensureSeeded()

    fun getVerifiedSha256(): String = quranAssetStore.verifiedSha256

    fun observeAyahsForPage(page: Int): Flow<List<AyahEntity>> =
        quranAssetStore.version.map { quranAssetStore.getAyahsForPage(page) }

    fun getImmediateAyahsForPage(page: Int): List<AyahEntity> =
        quranAssetStore.getAyahsForPage(page)

    fun getPageForAyah(surahId: Int, ayahNumber: Int): Int? =
        quranAssetStore.getPageForAyah(surahId, ayahNumber)

    fun getFirstAyahOnPage(page: Int): AyahEntity? =
        quranAssetStore.getFirstAyahOnPage(page)

    fun getLastAyahOnPage(page: Int): AyahEntity? =
        quranAssetStore.getLastAyahOnPage(page)

    suspend fun getAyahsForPage(page: Int): List<AyahEntity> = withContext(Dispatchers.IO) {
        quranAssetStore.ensureLoaded()
        quranAssetStore.getAyahsForPage(page)
    }

    suspend fun searchAyahs(query: String): List<AyahEntity> = withContext(Dispatchers.IO) {
        quranAssetStore.ensureLoaded()
        quranAssetStore.search(query)
    }

    suspend fun createKhatmaPlan(
        title: String,
        totalDays: Int,
        startDateEpochDay: Long,
        startPage: Int,
        splitMode: SplitMode
    ): Long = withContext(Dispatchers.IO) {
        khatmaDao.archiveActivePlans()
        val clampedStartPage = startPage.coerceIn(1, QuranCatalogData.TOTAL_PAGES)
        val remainingPages = QuranCatalogData.TOTAL_PAGES - clampedStartPage + 1
        val effectiveDays = totalDays.coerceIn(WirdPlannerEngine.MIN_DAYS, WirdPlannerEngine.MAX_DAYS)
            .coerceAtMost(remainingPages)

        val planId = khatmaDao.insertPlan(
            KhatmaPlanEntity(
                title = title.ifBlank { "ختمة ${ArabicNormalizer.toArabicDigits(effectiveDays)} يوماً" },
                totalDays = effectiveDays,
                splitMode = splitMode.dbValue,
                startDate = startDateEpochDay,
                startPage = clampedStartPage,
                status = "ACTIVE"
            )
        )

        val segments = WirdPlannerEngine.generateSchedule(
            totalDays = effectiveDays,
            startDateEpochDay = startDateEpochDay,
            startPage = clampedStartPage,
            endPage = QuranCatalogData.TOTAL_PAGES,
            splitMode = splitMode,
            pageWeights = getEffectivePageWeights()
        )

        khatmaDao.insertWirds(
            segments.map { seg ->
                DailyWirdEntity(
                    planId = planId,
                    dayIndex = seg.dayIndex,
                    scheduledDate = seg.scheduledDate,
                    startPage = seg.startPage,
                    endPage = seg.endPage,
                    startAyahId = seg.startAyahId,
                    endAyahId = seg.endAyahId
                )
            }
        )
        preferences.setLastReadPage(clampedStartPage)
        planId
    }

    /**
     * Marks a daily Wird as completed or uncompleted.
     * Returns true if this action just completed the entire Khatma!
     */
    suspend fun setWirdCompleted(wird: DailyWirdEntity, completed: Boolean): Boolean = withContext(Dispatchers.IO) {
        val updated = wird.copy(
            isCompleted = completed,
            completedAt = if (completed) System.currentTimeMillis() else null
        )
        khatmaDao.updateWird(updated)

        if (completed) {
            val today = HijriDateFormatter.todayEpochDay()
            val logDate = if (wird.scheduledDate <= today) wird.scheduledDate else today
            val pagesCount = (wird.endPage - wird.startPage + 1).coerceAtLeast(1)
            val existingLog = readingLogDao.getLogForDate(logDate)
            readingLogDao.upsertLog(
                ReadingLogEntity(
                    date = logDate,
                    pagesRead = (existingLog?.pagesRead ?: 0) + pagesCount,
                    audioSecondsListened = existingLog?.audioSecondsListened ?: 0
                )
            )
        }

        val allWirds = khatmaDao.getWirdsForPlan(wird.planId)
        val allDone = allWirds.isNotEmpty() && allWirds.all { it.isCompleted }
        val activePlan = khatmaDao.getActivePlan()
        if (activePlan != null && activePlan.id == wird.planId && allDone) {
            khatmaDao.updatePlan(activePlan.copy(status = "COMPLETED"))
            return@withContext true
        }
        false
    }

    /**
     * Marks all uncompleted previous Wirds (scheduled before today) as completed in one action.
     * Returns pair of (markedCount, completedEntireKhatma).
     */
    suspend fun markPreviousWirdsCompleted(): Pair<Int, Boolean> = withContext(Dispatchers.IO) {
        val plan = khatmaDao.getActivePlan() ?: return@withContext (0 to false)
        val today = HijriDateFormatter.todayEpochDay()
        val allWirds = khatmaDao.getWirdsForPlan(plan.id)
        val previousPending = allWirds.filter { !it.isCompleted && it.scheduledDate < today }
        if (previousPending.isEmpty()) return@withContext (0 to false)

        val nowMs = System.currentTimeMillis()
        previousPending.forEach { wird ->
            khatmaDao.updateWird(wird.copy(isCompleted = true, completedAt = nowMs))
            val pagesCount = (wird.endPage - wird.startPage + 1).coerceAtLeast(1)
            val existingLog = readingLogDao.getLogForDate(wird.scheduledDate)
            readingLogDao.upsertLog(
                ReadingLogEntity(
                    date = wird.scheduledDate,
                    pagesRead = (existingLog?.pagesRead ?: 0) + pagesCount,
                    audioSecondsListened = existingLog?.audioSecondsListened ?: 0
                )
            )
        }

        val refreshed = khatmaDao.getWirdsForPlan(plan.id)
        val nextWird = refreshed.firstOrNull { it.scheduledDate == today }
            ?: refreshed.firstOrNull { !it.isCompleted }
        if (nextWird != null) {
            preferences.setLastReadPage(nextWird.startPage)
        }

        val allDone = refreshed.isNotEmpty() && refreshed.all { it.isCompleted }
        if (allDone) {
            khatmaDao.updatePlan(plan.copy(status = "COMPLETED"))
        }
        previousPending.size to allDone
    }

    /** Dynamic duration recalculation mid-Khatma over remaining unread pages. */
    suspend fun recalibrateActivePlanDuration(
        newRemainingDays: Int,
        splitMode: SplitMode,
        startDateEpochDay: Long = HijriDateFormatter.todayEpochDay()
    ) = withContext(Dispatchers.IO) {
        val plan = khatmaDao.getActivePlan() ?: return@withContext
        val allWirds = khatmaDao.getWirdsForPlan(plan.id)
        val completed = allWirds.filter { it.isCompleted }
        val uncompleted = allWirds.filter { !it.isCompleted }
        if (uncompleted.isEmpty()) return@withContext

        val nextUnreadPage = uncompleted.minOf { it.startPage }
        val newSegments = WirdPlannerEngine.recalculateRemaining(
            completedCount = completed.size,
            nextUnreadPage = nextUnreadPage,
            newRemainingDays = newRemainingDays,
            startDateEpochDay = startDateEpochDay,
            splitMode = splitMode,
            pageWeights = getEffectivePageWeights()
        )
        khatmaDao.deleteUncompletedWirds(plan.id)
        khatmaDao.insertWirds(
            newSegments.map { seg ->
                DailyWirdEntity(
                    planId = plan.id,
                    dayIndex = seg.dayIndex,
                    scheduledDate = seg.scheduledDate,
                    startPage = seg.startPage,
                    endPage = seg.endPage,
                    startAyahId = seg.startAyahId,
                    endAyahId = seg.endAyahId
                )
            }
        )
        val totalNewDays = completed.size + newSegments.size
        val updatedStartDate = if (completed.isEmpty()) startDateEpochDay else plan.startDate
        khatmaDao.updatePlan(
            plan.copy(
                totalDays = totalNewDays,
                splitMode = splitMode.dbValue,
                startDate = updatedStartDate
            )
        )
    }

    /** Missed-day option 1: "قضاء الورد" — keeps exact pages of missed Wirds and shifts dates to start today. */
    suspend fun applyCatchUpMissedWirds() = withContext(Dispatchers.IO) {
        val plan = khatmaDao.getActivePlan() ?: return@withContext
        val uncompleted = khatmaDao.getWirdsForPlan(plan.id).filter { !it.isCompleted }
        if (uncompleted.isEmpty()) return@withContext

        val today = HijriDateFormatter.todayEpochDay()
        val shifted = WirdPlannerEngine.shiftForCatchUp(
            uncompletedSegments = uncompleted.map {
                WirdSegment(
                    dayIndex = it.dayIndex,
                    scheduledDate = it.scheduledDate,
                    startPage = it.startPage,
                    endPage = it.endPage,
                    startAyahId = it.startAyahId,
                    endAyahId = it.endAyahId
                )
            },
            todayEpochDay = today
        )
        uncompleted.sortedBy { it.dayIndex }.zip(shifted).forEach { (entity, seg) ->
            khatmaDao.updateWird(entity.copy(scheduledDate = seg.scheduledDate))
        }
    }

    /** Missed-day option 2: "إعادة التوزيع" — redistributes all unread pages over the remaining scheduled days. */
    suspend fun applyRedistributeRemainingWirds() = withContext(Dispatchers.IO) {
        val plan = khatmaDao.getActivePlan() ?: return@withContext
        val allWirds = khatmaDao.getWirdsForPlan(plan.id)
        val uncompleted = allWirds.filter { !it.isCompleted }
        if (uncompleted.isEmpty()) return@withContext

        val today = HijriDateFormatter.todayEpochDay()
        val lastScheduled = allWirds.maxOfOrNull { it.scheduledDate } ?: today
        val remainingDaysUntilOriginalEnd = ((lastScheduled - today) + 1L).toInt().coerceAtLeast(1)
        recalibrateActivePlanDuration(
            newRemainingDays = remainingDaysUntilOriginalEnd,
            splitMode = SplitMode.fromDb(plan.splitMode)
        )
    }

    suspend fun addBookmark(pageNumber: Int, ayahId: Int?, label: String, note: String) {
        bookmarkDao.insertBookmark(
            BookmarkEntity(
                ayahId = ayahId,
                pageNumber = pageNumber.coerceIn(1, QuranCatalogData.TOTAL_PAGES),
                label = label.ifBlank { "صفحة ${ArabicNormalizer.toArabicDigits(pageNumber)}" },
                note = note.trim()
            )
        )
    }

    suspend fun updateBookmark(bookmark: BookmarkEntity) {
        bookmarkDao.updateBookmark(bookmark)
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteBookmarkById(id)
    }

    suspend fun recordAudioListeningSeconds(secondsDelta: Int) = withContext(Dispatchers.IO) {
        if (secondsDelta <= 0) return@withContext
        val today = HijriDateFormatter.todayEpochDay()
        val existing = readingLogDao.getLogForDate(today)
        readingLogDao.upsertLog(
            ReadingLogEntity(
                date = today,
                pagesRead = existing?.pagesRead ?: 0,
                audioSecondsListened = (existing?.audioSecondsListened ?: 0) + secondsDelta
            )
        )
    }

    suspend fun saveAudioTimings(reciterId: String, timings: List<AudioTimingEntity>) = withContext(Dispatchers.IO) {
        audioTimingDao.deleteTimingsForReciter(reciterId)
        if (timings.isNotEmpty()) {
            audioTimingDao.insertTimings(timings)
        }
    }

    suspend fun getAudioTimingsForSurah(reciterId: String, surahId: Int): List<AudioTimingEntity> {
        return audioTimingDao.getTimingsForSurah(reciterId, surahId)
    }

    suspend fun exportLocalBackup(uri: Uri): Result<Int> = backupManager.exportToUri(uri)

    suspend fun importLocalBackup(uri: Uri): Result<String> = backupManager.importFromUri(uri)

    private suspend fun getEffectivePageWeights(): List<PageWeightInfo> {
        quranAssetStore.ensureLoaded()
        return quranAssetStore.getPageWeights()
    }

    suspend fun importMushafTextPack(uri: Uri): Result<Pair<Int, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use {
                it.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("تعذر فتح ملف المصحف.")
            seedInitializer.importLocalMushafJson(content).getOrThrow()
        }
    }
}
