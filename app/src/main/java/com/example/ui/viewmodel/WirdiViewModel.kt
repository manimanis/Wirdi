package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.RepeatModeOption
import com.example.audio.SleepTimerOption
import com.example.audio.TilawaController
import com.example.audio.TilawaUiState
import com.example.data.local.AyahEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.DailyWirdEntity
import com.example.data.local.KhatmaPlanEntity
import com.example.data.local.QuranCatalogData
import com.example.data.local.ReadingLogEntity
import com.example.data.local.SurahEntity
import com.example.data.preferences.AyahDisplayMode
import com.example.data.preferences.MushafNightPalette
import com.example.data.preferences.QuranFontStyle
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.WirdiThemeMode
import com.example.data.repository.WirdiRepository
import com.example.domain.HijriDateFormatter
import com.example.domain.SplitMode
import com.example.reminders.WirdReminderReceiver
import com.example.reminders.WirdReminderScheduler
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardSummary(
    val todayEpochDay: Long,
    val activePlan: KhatmaPlanEntity?,
    val allWirds: List<DailyWirdEntity>,
    val currentWird: DailyWirdEntity?,
    val missedWirds: List<DailyWirdEntity>,
    val completedWirdCount: Int,
    val completedPagesCount: Int,
    val totalPlannedPages: Int,
    val globalProgressFraction: Float,
    val remainingDays: Int,
    val currentStreakDays: Int,
    val totalPagesReadEver: Int,
    val totalAudioMinutesEver: Int,
    val completedKhatmasCount: Int
)

data class WirdiUiState(
    val isInitialized: Boolean = false,
    val verifiedSha256: String = "",
    val bundledAyahCount: Int = 0,
    val preferences: UserPreferences = UserPreferences(),
    val surahs: List<SurahEntity> = emptyList(),
    val allPlans: List<KhatmaPlanEntity> = emptyList(),
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val readingLogs: List<ReadingLogEntity> = emptyList(),
    val dashboard: DashboardSummary = DashboardSummary(
        todayEpochDay = HijriDateFormatter.todayEpochDay(),
        activePlan = null,
        allWirds = emptyList(),
        currentWird = null,
        missedWirds = emptyList(),
        completedWirdCount = 0,
        completedPagesCount = 0,
        totalPlannedPages = QuranCatalogData.TOTAL_PAGES,
        globalProgressFraction = 0f,
        remainingDays = 0,
        currentStreakDays = 0,
        totalPagesReadEver = 0,
        totalAudioMinutesEver = 0,
        completedKhatmasCount = 0
    ),
    val currentMushafPage: Int = 1,
    val showKhatmaCompletionDua: Boolean = false,
    val snackbarMessage: String? = null
)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class WirdiViewModel(
    private val appContext: Context,
    private val repository: WirdiRepository,
    val tilawaController: TilawaController
) : ViewModel() {

    private val _ephemeral = MutableStateFlow(EphemeralState())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<AyahEntity>> = _searchQuery
        .debounce(180L)
        .flatMapLatest { query ->
            flow {
                if (query.trim().length < 2) {
                    emit(emptyList())
                } else {
                    emit(repository.searchAyahs(query))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tilawaState: StateFlow<TilawaUiState> = tilawaController.state

    private val coreDataFlow = combine(
        repository.preferences.preferencesFlow,
        repository.surahsFlow,
        repository.activePlanFlow,
        repository.activeWirdsFlow,
        repository.allPlansFlow
    ) { prefs, surahs, activePlan, activeWirds, allPlans ->
        CoreBundle(prefs, surahs, activePlan, activeWirds, allPlans)
    }

    private val auxiliaryDataFlow = combine(
        repository.bookmarksFlow,
        repository.readingLogsFlow,
        repository.ayahCountFlow,
        _ephemeral
    ) { bookmarks, logs, ayahCount, ephemeral ->
        AuxBundle(bookmarks, logs, ayahCount, ephemeral)
    }

    val uiState: StateFlow<WirdiUiState> = combine(coreDataFlow, auxiliaryDataFlow) { core, aux ->
        val today = HijriDateFormatter.todayEpochDay()
        val summary = buildDashboardSummary(
            today = today,
            activePlan = core.activePlan,
            wirds = core.activeWirds,
            allPlans = core.allPlans,
            logs = aux.logs
        )
        WirdiUiState(
            isInitialized = aux.ephemeral.isInitialized,
            verifiedSha256 = aux.ephemeral.sha256,
            bundledAyahCount = aux.ayahCount,
            preferences = core.prefs,
            surahs = core.surahs,
            allPlans = core.allPlans,
            bookmarks = aux.bookmarks,
            readingLogs = aux.logs,
            dashboard = summary,
            currentMushafPage = aux.ephemeral.currentMushafPage ?: core.prefs.lastReadPage,
            showKhatmaCompletionDua = aux.ephemeral.showKhatmaCompletionDua,
            snackbarMessage = aux.ephemeral.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WirdiUiState()
    )

    init {
        viewModelScope.launch {
            val sha = repository.initializeDatabase()
            val prefs = repository.preferences.getCurrent()
            _ephemeral.update {
                it.copy(
                    isInitialized = true,
                    sha256 = sha,
                    currentMushafPage = prefs.lastReadPage
                )
            }
            // Auto-sync Mushaf page smoothly whenever active recitation moves to a new page
            tilawaController.state
                .map { it.isPlaying to it.currentPageNumber }
                .distinctUntilChanged()
                .collect { (isPlaying, audioPage) ->
                    if (isPlaying && audioPage in 1..QuranCatalogData.TOTAL_PAGES) {
                        if (audioPage != _ephemeral.value.currentMushafPage) {
                            setCurrentMushafPage(audioPage)
                        }
                    }
                }
        }
    }

    fun observePageAyahs(page: Int) = repository.observeAyahsForPage(page)

    fun getImmediateAyahsForPage(page: Int): List<AyahEntity> = repository.getImmediateAyahsForPage(page)

    fun setCurrentMushafPage(page: Int) {
        val clamped = page.coerceIn(1, QuranCatalogData.TOTAL_PAGES)
        _ephemeral.update { it.copy(currentMushafPage = clamped) }
        viewModelScope.launch {
            repository.preferences.setLastReadPage(clamped)
            // Optional auto-complete when reaching the last page of today's Wird
            val state = uiState.value
            val currentWird = state.dashboard.currentWird
            if (state.preferences.autoCompleteWirdOnLastPage &&
                currentWird != null &&
                !currentWird.isCompleted &&
                clamped == currentWird.endPage
            ) {
                // Keep manual confirmation prominent, or auto-complete only if user explicitly navigated through the Wird
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun createKhatmaPlan(
        title: String,
        totalDays: Int,
        startDateEpochDay: Long,
        startPage: Int,
        splitMode: SplitMode
    ) {
        viewModelScope.launch {
            repository.createKhatmaPlan(
                title = title,
                totalDays = totalDays,
                startDateEpochDay = startDateEpochDay,
                startPage = startPage,
                splitMode = splitMode
            )
            _ephemeral.update {
                it.copy(
                    currentMushafPage = startPage.coerceIn(1, QuranCatalogData.TOTAL_PAGES),
                    snackbarMessage = "تم إنشاء خطة الختمة بنجاح، بارك الله في همّتك"
                )
            }
        }
    }

    fun toggleWirdCompletion(wird: DailyWirdEntity, completed: Boolean) {
        viewModelScope.launch {
            val finishedKhatma = repository.setWirdCompleted(wird, completed)
            _ephemeral.update {
                it.copy(
                    showKhatmaCompletionDua = finishedKhatma,
                    snackbarMessage = when {
                        finishedKhatma -> "مبارك! أتممت الختمة المباركة بحمد الله"
                        completed -> "تم تسجيل إتمام ورد اليوم بنجاح"
                        else -> "تم إلغاء تأكيد الورد"
                    }
                )
            }
        }
    }

    fun recalibrateActivePlan(
        newRemainingDays: Int,
        splitMode: SplitMode,
        startDateEpochDay: Long = HijriDateFormatter.todayEpochDay()
    ) {
        viewModelScope.launch {
            repository.recalibrateActivePlanDuration(newRemainingDays, splitMode, startDateEpochDay)
            showMessage("تم تحديث خطة الختمة وإعادة توزيع الصفحات المتبقية")
        }
    }

    fun handleMissedCatchUp() {
        viewModelScope.launch {
            repository.applyCatchUpMissedWirds()
            showMessage("تمت جدولة قضاء الأوراد الفائتة ابتداءً من اليوم")
        }
    }

    fun handleMissedRedistribute() {
        viewModelScope.launch {
            repository.applyRedistributeRemainingWirds()
            showMessage("تمت إعادة توزيع الصفحات المتبقية على الأيام المتبقية بالتوازن")
        }
    }

    fun markAllPreviousWirdsCompleted() {
        viewModelScope.launch {
            val (count, finishedKhatma) = repository.markPreviousWirdsCompleted()
            if (count > 0) {
                val prefs = repository.preferences.getCurrent()
                _ephemeral.update {
                    it.copy(
                        currentMushafPage = prefs.lastReadPage,
                        showKhatmaCompletionDua = finishedKhatma,
                        snackbarMessage = if (finishedKhatma) {
                            "مبارك! أتممت الختمة المباركة بحمد الله"
                        } else {
                            "تم تسجيل إتمام ${com.example.domain.ArabicNormalizer.toArabicDigits(count)} ورد سابق بنجاح"
                        }
                    )
                }
            }
        }
    }

    fun addBookmark(pageNumber: Int, ayahId: Int?, label: String, note: String) {
        viewModelScope.launch {
            repository.addBookmark(pageNumber, ayahId, label, note)
            showMessage("تم حفظ العلامة المرجعية")
        }
    }

    fun updateBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch {
            repository.updateBookmark(bookmark)
            showMessage("تم تحديث الملاحظة")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(id)
            showMessage("تم حذف العلامة المرجعية")
        }
    }

    // --- Preferences ---
    fun setThemeMode(mode: WirdiThemeMode) {
        viewModelScope.launch { repository.preferences.setThemeMode(mode) }
    }

    fun setMushafNightMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setMushafNightMode(enabled)
            if (!enabled && uiState.value.preferences.themeMode == WirdiThemeMode.OLED_DARK) {
                repository.preferences.setThemeMode(WirdiThemeMode.PAPER_DAY)
            }
        }
    }

    fun toggleMushafNightMode() {
        val prefs = uiState.value.preferences
        val currentlyDarkInMushaf = prefs.mushafNightMode || prefs.themeMode == WirdiThemeMode.OLED_DARK
        setMushafNightMode(!currentlyDarkInMushaf)
    }

    fun setMushafNightPalette(palette: MushafNightPalette) {
        viewModelScope.launch { repository.preferences.setMushafNightPalette(palette) }
    }

    fun setMushafNightDimming(level: Float) {
        viewModelScope.launch { repository.preferences.setMushafNightDimming(level) }
    }

    fun setBottomBarHidden(hidden: Boolean) {
        viewModelScope.launch { repository.preferences.setBottomBarHidden(hidden) }
    }

    fun setAyahDisplayMode(mode: AyahDisplayMode) {
        viewModelScope.launch { repository.preferences.setAyahDisplayMode(mode) }
    }

    fun setQuranFontStyle(style: QuranFontStyle) {
        viewModelScope.launch { repository.preferences.setQuranFontStyle(style) }
    }

    fun setMushafFontSize(sizeSp: Float) {
        viewModelScope.launch { repository.preferences.setMushafFontSize(sizeSp) }
    }

    fun setVerticalScrollMode(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setVerticalScrollMode(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setKeepScreenOn(enabled) }
    }

    fun setAvoidCuttingAyah(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAvoidCuttingAyah(enabled) }
    }

    fun setDefaultSplitMode(mode: SplitMode) {
        viewModelScope.launch { repository.preferences.setDefaultSplitMode(mode) }
    }

    fun setAutoCompleteWird(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAutoCompleteWird(enabled) }
    }

    fun setPrimaryReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.preferences.setPrimaryReminder(enabled, hour, minute)
            val updated = repository.preferences.getCurrent()
            WirdReminderScheduler.syncReminders(appContext, updated)
            val formatted = WirdReminderScheduler.formatArabicTime12h(updated.primaryReminderHour, updated.primaryReminderMinute)
            showMessage(
                if (enabled) "تم تفعيل التذكير اليومي الساعة $formatted"
                else "تم إيقاف التذكير اليومي"
            )
        }
    }

    fun setSecondaryReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.preferences.setSecondaryReminder(enabled, hour, minute)
            val updated = repository.preferences.getCurrent()
            WirdReminderScheduler.syncReminders(appContext, updated)
            val formatted = WirdReminderScheduler.formatArabicTime12h(updated.secondaryReminderHour, updated.secondaryReminderMinute)
            showMessage(
                if (enabled) "تم تفعيل التذكير المسائي الساعة $formatted"
                else "تم إيقاف التذكير المسائي"
            )
        }
    }

    fun sendTestReminderNotification() {
        viewModelScope.launch {
            val todayWird = uiState.value.dashboard.currentWird
                ?: WirdReminderReceiver.fetchTodaysWird(appContext)
            val sent = WirdReminderReceiver.showWirdNotification(
                context = appContext,
                isSecondary = false,
                todayWird = todayWird,
                isTest = true
            )
            showMessage(
                if (sent) "تم إرسال إشعار تجريبي للورد اليومي"
                else "يرجى السماح بصلاحية الإشعارات أولاً"
            )
        }
    }

    // --- Local Offline Packs & Backups ---
    fun importLocalAudioPack(treeUri: Uri) {
        viewModelScope.launch {
            val result = tilawaController.scanLocalAudioPack(treeUri, persistPreference = true)
            showMessage(result.getOrElse { it.message ?: "تعذر تحميل حزمة الصوت المحلية" })
        }
    }

    fun importSingleSurahAudio(surahId: Int, uri: Uri, displayName: String) {
        viewModelScope.launch {
            tilawaController.attachSingleSurahAudioFile(surahId, uri, displayName)
        }
    }

    fun importMushafTextPack(uri: Uri) {
        viewModelScope.launch {
            val res = repository.importMushafTextPack(uri)
            res.onSuccess { (count, newHash) ->
                _ephemeral.update {
                    it.copy(
                        sha256 = newHash,
                        snackbarMessage = "تم استيراد $count آية والتحقق من بصمتها الرقمية بنجاح"
                    )
                }
            }.onFailure { err ->
                showMessage(err.message ?: "تعذر استيراد ملف المصحف")
            }
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val res = repository.exportLocalBackup(uri)
            res.onSuccess {
                showMessage("تم تصدير النسخة الاحتياطية المحلية بنجاح")
            }.onFailure {
                showMessage(it.message ?: "فشل تصدير النسخة الاحتياطية")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val res = repository.importLocalBackup(uri)
            showMessage(res.getOrElse { it.message ?: "فشل استيراد النسخة الاحتياطية" })
        }
    }

    // --- Tilawa convenience ---
    fun togglePlayPauseForCurrentPage() {
        tilawaController.togglePlayPauseForPage(uiState.value.currentMushafPage)
    }

    fun playTodaysWirdAudio() {
        val wird = uiState.value.dashboard.currentWird
        if (wird != null) {
            tilawaController.playTodaysWird(wird)
        } else {
            tilawaController.playFromPage(uiState.value.currentMushafPage)
        }
    }

    fun playFromSurahAyah(surahId: Int, ayahNumber: Int) {
        tilawaController.playSurah(surahId, ayahNumber, isWirdMode = false)
    }

    fun resetToDefaultReciter() {
        viewModelScope.launch {
            tilawaController.resetToBundledDefault()
        }
    }

    fun toggleCompatibilityAudioEngine() {
        tilawaController.toggleCompatibilityAudioEngine()
    }

    fun dismissTilawaStatus() {
        tilawaController.clearStatusMessage()
    }

    fun playFatihaQuickStart() {
        setCurrentMushafPage(1)
        tilawaController.playSurah(surahId = 1, startAyah = 1, isWirdMode = false)
    }

    fun setAudioSpeed(speed: Float) = tilawaController.setPlaybackSpeed(speed)
    fun setAudioRepeat(option: RepeatModeOption) = tilawaController.setRepeatOption(option)
    fun setAudioSleepTimer(option: SleepTimerOption) = tilawaController.setSleepTimer(option)

    fun dismissKhatmaCompletionDua() {
        _ephemeral.update { it.copy(showKhatmaCompletionDua = false) }
    }

    fun clearSnackbar() {
        _ephemeral.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _ephemeral.update { it.copy(snackbarMessage = msg) }
    }

    private fun buildDashboardSummary(
        today: Long,
        activePlan: KhatmaPlanEntity?,
        wirds: List<DailyWirdEntity>,
        allPlans: List<KhatmaPlanEntity>,
        logs: List<ReadingLogEntity>
    ): DashboardSummary {
        val completedWirds = wirds.filter { it.isCompleted }
        val completedPages = completedWirds.sumOf { (it.endPage - it.startPage + 1).coerceAtLeast(0) }
        val totalPlannedPages = if (activePlan != null) {
            (QuranCatalogData.TOTAL_PAGES - activePlan.startPage + 1).coerceAtLeast(1)
        } else {
            QuranCatalogData.TOTAL_PAGES
        }
        val missed = wirds.filter { !it.isCompleted && it.scheduledDate < today }
        val currentWird = wirds.firstOrNull { it.scheduledDate == today }
            ?: wirds.firstOrNull { !it.isCompleted }
            ?: wirds.lastOrNull()

        val remainingDays = wirds.count { !it.isCompleted }
        val globalFraction = (completedPages.toFloat() / totalPlannedPages.toFloat()).coerceIn(0f, 1f)

        // Compute consecutive reading streak from reading_logs (days with pagesRead > 0)
        val activeDates = logs.filter { it.pagesRead > 0 }.map { it.date }.toSet()
        var streak = 0
        var cursor = if (today in activeDates) today else today - 1
        while (cursor in activeDates) {
            streak++
            cursor--
        }

        val totalPagesReadEver = logs.sumOf { it.pagesRead }
        val totalAudioMinutesEver = logs.sumOf { it.audioSecondsListened } / 60
        val completedKhatmasCount = allPlans.count { it.status == "COMPLETED" }

        return DashboardSummary(
            todayEpochDay = today,
            activePlan = activePlan,
            allWirds = wirds,
            currentWird = currentWird,
            missedWirds = missed,
            completedWirdCount = completedWirds.size,
            completedPagesCount = completedPages,
            totalPlannedPages = totalPlannedPages,
            globalProgressFraction = globalFraction,
            remainingDays = remainingDays,
            currentStreakDays = streak,
            totalPagesReadEver = totalPagesReadEver,
            totalAudioMinutesEver = totalAudioMinutesEver,
            completedKhatmasCount = completedKhatmasCount
        )
    }

    private data class EphemeralState(
        val isInitialized: Boolean = false,
        val sha256: String = "",
        val currentMushafPage: Int? = null,
        val showKhatmaCompletionDua: Boolean = false,
        val snackbarMessage: String? = null
    )

    private data class CoreBundle(
        val prefs: UserPreferences,
        val surahs: List<SurahEntity>,
        val activePlan: KhatmaPlanEntity?,
        val activeWirds: List<DailyWirdEntity>,
        val allPlans: List<KhatmaPlanEntity>
    )

    private data class AuxBundle(
        val bookmarks: List<BookmarkEntity>,
        val logs: List<ReadingLogEntity>,
        val ayahCount: Int,
        val ephemeral: EphemeralState
    )

    class Factory(
        private val appContext: Context,
        private val repository: WirdiRepository,
        private val tilawaController: TilawaController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WirdiViewModel(appContext, repository, tilawaController) as T
        }
    }
}
