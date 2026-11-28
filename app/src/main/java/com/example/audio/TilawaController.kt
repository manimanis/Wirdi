package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.AudioTimingEntity
import com.example.data.local.DailyWirdEntity
import com.example.data.local.QuranCatalogData
import com.example.data.repository.WirdiRepository
import com.example.domain.ArabicNormalizer
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class RepeatModeOption(val count: Int, val labelAr: String) {
    ONCE(1, "١×"),
    THREE(3, "٣×"),
    FIVE(5, "٥×"),
    INFINITE(-1, "∞")
}

enum class SleepTimerOption(val minutes: Int, val labelAr: String) {
    OFF(0, "إيقاف"),
    MIN_15(15, "١٥ د"),
    MIN_30(30, "٣٠ د"),
    MIN_45(45, "٤٥ د"),
    END_OF_SURAH(-1, "نهاية السورة"),
    END_OF_WIRD(-2, "نهاية الورد")
}

data class TilawaUiState(
    val hasLocalAudioPack: Boolean = false,
    val isUsingBundledDefault: Boolean = true,
    val reciterName: String = BundledRecitationCatalog.DEFAULT_RECITER_NAME,
    val availableSurahCount: Int = 0,
    val bundledSurahCount: Int = 0,
    val isPlaying: Boolean = false,
    val hasActivePlayback: Boolean = false,
    val isWirdBoundedMode: Boolean = false,
    val currentSurahId: Int = 1,
    val currentSurahName: String = "الفاتحة",
    val currentAyahNumber: Int = 1,
    val currentPageNumber: Int = 1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val repeatOption: RepeatModeOption = RepeatModeOption.ONCE,
    val repeatRangeStartAyah: Int? = null,
    val repeatRangeEndAyah: Int? = null,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingSeconds: Int? = null,
    val statusMessage: String? = null
)

/**
 * Coordinates Media3 MediaController with the bundled offline Saad Al-Ghamdi recitation
 * (and optional user-imported SAF audio folders), exact verse-by-verse millisecond timing sync,
 * automatic Mushaf page turning, Wird-bounded auto-stop, repeat loops, and sleep timer.
 */
class TilawaController(
    private val context: Context,
    private val repository: WirdiRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(TilawaUiState())
    val state: StateFlow<TilawaUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val bundledAudioUris = mutableMapOf<Int, Uri>()
    private val surahAudioUris = mutableMapOf<Int, Uri>()

    @Volatile
    private var bundledTimingsBySurah: Map<Int, List<AudioTimingEntity>> = emptyMap()

    private var currentSurahTimings: List<AudioTimingEntity> = emptyList()
    private var currentRepeatCompletedCount = 0
    private var currentActiveTimingIndex = -1
    private var boundEndSurahId: Int? = null
    private var boundEndAyahNumber: Int? = null

    private var pendingPlayAction: (() -> Unit)? = null
    private var positionPollJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var listeningSecondsAccumulator = 0

    init {
        loadBundledDefaultCatalogSync()
        connectMediaController()
        scope.launch {
            // Load full 114-surah Saad Al-Ghamdi timing table in background (~10ms)
            val timings = withContext(Dispatchers.IO) {
                BundledRecitationCatalog.loadAllBundledTimings(context)
            }
            bundledTimingsBySurah = timings

            val prefs = repository.preferences.getCurrent()
            _state.update {
                it.copy(playbackSpeed = prefs.audioPlaybackSpeed)
            }
            mediaController?.setPlaybackParameters(PlaybackParameters(prefs.audioPlaybackSpeed, 1.0f))

            if (!prefs.audioPackTreeUri.isNullOrBlank()) {
                scanLocalAudioPack(Uri.parse(prefs.audioPackTreeUri), persistPreference = false)
            }
        }
    }

    private fun loadBundledDefaultCatalogSync() {
        val discovered = BundledRecitationCatalog.discoverBundledSurahUris(context)
        bundledAudioUris.clear()
        bundledAudioUris.putAll(discovered)
        surahAudioUris.clear()
        surahAudioUris.putAll(discovered)

        _state.update {
            it.copy(
                hasLocalAudioPack = discovered.isNotEmpty(),
                isUsingBundledDefault = true,
                reciterName = BundledRecitationCatalog.DEFAULT_RECITER_NAME,
                availableSurahCount = discovered.size,
                bundledSurahCount = discovered.size
            )
        }
    }

    private fun ensureBundledTimingsLoadedSync(): Map<Int, List<AudioTimingEntity>> {
        if (bundledTimingsBySurah.isEmpty()) {
            bundledTimingsBySurah = BundledRecitationCatalog.loadAllBundledTimings(context)
        }
        return bundledTimingsBySurah
    }

    private fun connectMediaController() {
        val token = SessionToken(context, ComponentName(context, TilawaPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    controller.setPlaybackParameters(PlaybackParameters(_state.value.playbackSpeed, 1.0f))
                    startPositionPoller()
                    pendingPlayAction?.let { action ->
                        pendingPlayAction = null
                        action()
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    hasActivePlayback = it.hasActivePlayback || isPlaying
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val prevSurah = _state.value.currentSurahId
            val nextSurahId = mediaItem?.mediaId?.toIntOrNull()
            if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_SURAH &&
                nextSurahId != null && nextSurahId != prevSurah
            ) {
                mediaController?.pause()
                setSleepTimer(SleepTimerOption.OFF)
                _state.update { it.copy(statusMessage = "توقفت التلاوة عند نهاية السورة") }
                return
            }
            if (nextSurahId != null) {
                onTransitionToSurah(nextSurahId)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        statusMessage = if (it.isWirdBoundedMode) {
                            "أتممت الاستماع لورد اليوم بحمد الله"
                        } else {
                            null
                        }
                    )
                }
                if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_WIRD ||
                    _state.value.sleepTimerOption == SleepTimerOption.END_OF_SURAH
                ) {
                    setSleepTimer(SleepTimerOption.OFF)
                }
            }
        }
    }

    /**
     * Imports a local offline reciter pack from internal storage / SD card via SAF tree URI.
     * Supports numbered audio files: 001.opus..114.opus, 001.mp3..114.mp3, .m4a, .ogg, .wav
     * and optional timings.json for verse-by-verse synchronization.
     */
    suspend fun scanLocalAudioPack(
        treeUri: Uri,
        persistPreference: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("تعذر الوصول إلى مجلد التلاوة المحدد.")
            val folderName = root.name?.takeIf { it.isNotBlank() } ?: "قارئ محلي"

            val found = mutableMapOf<Int, Uri>()
            var timingsFile: DocumentFile? = null

            val regexSurahNum = Regex("(\\d{1,3})")
            val supportedExt = setOf("opus", "ogg", "mp3", "m4a", "aac", "wav", "flac")

            root.listFiles().forEach { doc ->
                val name = doc.name ?: return@forEach
                val lower = name.lowercase()
                if (lower == "timings.json" || lower == "audio_timings.json") {
                    timingsFile = doc
                } else {
                    val ext = lower.substringAfterLast('.', "")
                    if (ext in supportedExt) {
                        val num = regexSurahNum.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        if (num != null && num in 1..114) {
                            found[num] = doc.uri
                        }
                    }
                }
            }

            if (timingsFile != null) {
                parseAndStoreTimings(folderName, timingsFile!!)
            }

            if (found.isNotEmpty()) {
                // Keep bundled Saad Al-Ghamdi surahs as fallback for any missing Surah
                surahAudioUris.clear()
                surahAudioUris.putAll(bundledAudioUris)
                surahAudioUris.putAll(found)

                if (persistPreference) {
                    repository.preferences.setAudioPack(treeUri.toString(), folderName)
                }

                _state.update {
                    it.copy(
                        hasLocalAudioPack = true,
                        isUsingBundledDefault = false,
                        reciterName = folderName,
                        availableSurahCount = surahAudioUris.size,
                        statusMessage = "تم تحميل حزمة «$folderName» (${ArabicNormalizer.toArabicDigits(found.size)} سورة)"
                    )
                }
                "تم تحميل حزمة التلاوة «$folderName» (${ArabicNormalizer.toArabicDigits(found.size)} سورة) بنجاح."
            } else {
                "المجلد المحدد لا يحتوي على ملفات سور مرقمة (001.opus .. 114.opus)."
            }
        }
    }

    /** Restores the built-in offline Saad Al-Ghamdi recitation as the active reciter. */
    suspend fun resetToBundledDefault() {
        mediaController?.pause()
        repository.preferences.setAudioPack(null, BundledRecitationCatalog.DEFAULT_RECITER_NAME)
        loadBundledDefaultCatalogSync()
        _state.update {
            it.copy(
                hasActivePlayback = false,
                statusMessage = "تمت العودة لتلاوة ${BundledRecitationCatalog.DEFAULT_RECITER_NAME} المدمجة"
            )
        }
    }

    /** Also allows importing a single local audio file directly for the currently viewed Surah. */
    suspend fun attachSingleSurahAudioFile(surahId: Int, fileUri: Uri, displayName: String) {
        surahAudioUris[surahId] = fileUri
        val reciter = displayName.substringBeforeLast('.').ifBlank { "تلاوة محلية" }
        _state.update {
            it.copy(
                hasLocalAudioPack = true,
                reciterName = reciter,
                availableSurahCount = surahAudioUris.size,
                statusMessage = "تم ربط ملف التلاوة بسورة ${QuranCatalogData.getSurahById(surahId).nameAr}"
            )
        }
        playSurah(surahId = surahId, startAyah = 1, isWirdMode = false)
    }

    private suspend fun parseAndStoreTimings(reciterId: String, file: DocumentFile) {
        runCatching {
            val text = context.contentResolver.openInputStream(file.uri)?.use {
                it.bufferedReader(Charsets.UTF_8).readText()
            } ?: return
            val arr = if (text.trimStart().startsWith("[")) {
                JSONArray(text)
            } else {
                JSONObject(text).getJSONArray("timings")
            }
            val list = ArrayList<AudioTimingEntity>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    AudioTimingEntity(
                        reciterId = reciterId,
                        surahId = obj.getInt("surah_id"),
                        ayahNumber = obj.getInt("ayah_number"),
                        fileRef = obj.optString("file_ref", ""),
                        startMs = obj.getLong("start_ms"),
                        endMs = obj.getLong("end_ms")
                    )
                )
            }
            repository.saveAudioTimings(reciterId, list)
        }
    }

    fun hasAudioForSurah(surahId: Int): Boolean = surahAudioUris.containsKey(surahId)

    /**
     * Starts offline recitation directly from the first Ayah of the currently viewed Mushaf page,
     * seeking immediately to its exact timestamp and synchronizing highlights & page turns.
     */
    fun playFromPage(pageNumber: Int) {
        val clamped = pageNumber.coerceIn(1, QuranCatalogData.TOTAL_PAGES)
        val ayahsOnPage = repository.getImmediateAyahsForPage(clamped)
        val startAyah = ayahsOnPage.firstOrNull { surahAudioUris.containsKey(it.surahId) }
            ?: ayahsOnPage.firstOrNull()

        if (startAyah != null) {
            playSurah(surahId = startAyah.surahId, startAyah = startAyah.ayahNumber, isWirdMode = false)
        } else {
            val fallbackSurah = QuranCatalogData.getPrimarySurahForPage(clamped).id
            playSurah(surahId = fallbackSurah, startAyah = 1, isWirdMode = false)
        }
    }

    fun playTodaysWird(wird: DailyWirdEntity) {
        val firstAyah = repository.getFirstAyahOnPage(wird.startPage)
        val lastAyah = repository.getLastAyahOnPage(wird.endPage)
        val startSurah = firstAyah?.surahId ?: QuranCatalogData.getPrimarySurahForPage(wird.startPage).id
        val startAyahNum = firstAyah?.ayahNumber ?: 1
        val endSurah = lastAyah?.surahId ?: QuranCatalogData.getPrimarySurahForPage(wird.endPage).id
        val endAyahNum = lastAyah?.ayahNumber

        val range = (startSurah..endSurah).filter { surahAudioUris.containsKey(it) }
        if (range.isEmpty()) {
            val surahName = QuranCatalogData.getSurahById(startSurah).nameAr
            _state.update {
                it.copy(
                    statusMessage = missingSurahMessage(surahName)
                )
            }
            return
        }
        boundEndSurahId = endSurah
        boundEndAyahNumber = endAyahNum
        val effectiveStartAyah = if (range.first() == startSurah) startAyahNum else 1
        queueAndPlay(surahIds = range, startAyah = effectiveStartAyah, isWirdBounded = true)
    }

    fun playSurah(surahId: Int, startAyah: Int = 1, isWirdMode: Boolean = false) {
        if (!surahAudioUris.containsKey(surahId)) {
            val surahName = QuranCatalogData.getSurahById(surahId).nameAr
            _state.update {
                it.copy(
                    currentSurahId = surahId,
                    currentSurahName = surahName,
                    currentAyahNumber = startAyah,
                    statusMessage = missingSurahMessage(surahName)
                )
            }
            return
        }
        val queue = (surahId..114).filter { surahAudioUris.containsKey(it) }
        boundEndSurahId = null
        boundEndAyahNumber = null
        queueAndPlay(surahIds = queue, startAyah = startAyah, isWirdBounded = isWirdMode)
    }

    private fun missingSurahMessage(surahName: String): String {
        val countAr = ArabicNormalizer.toArabicDigits(bundledAudioUris.size)
        return "سورة $surahName غير مدمجة في الحزمة المصغرة (تلاوة سعد الغامدي تشمل $countAr سورة: الفاتحة والبقرة وأبرز السور وجزء عمّ) — يمكنك استيراد مجلد محلي لبقية السور"
    }

    private suspend fun resolveTimingsForSurah(surahId: Int): List<AudioTimingEntity> {
        val reciter = _state.value.reciterName
        if (!_state.value.isUsingBundledDefault) {
            val custom = repository.getAudioTimingsForSurah(reciter, surahId)
            if (custom.isNotEmpty()) return custom
        }
        val bundled = ensureBundledTimingsLoadedSync()
        return bundled[surahId].orEmpty()
    }

    private fun queueAndPlay(surahIds: List<Int>, startAyah: Int, isWirdBounded: Boolean) {
        val controller = mediaController
        if (controller == null) {
            pendingPlayAction = { queueAndPlay(surahIds, startAyah, isWirdBounded) }
            return
        }

        val items = surahIds.mapNotNull { id ->
            val uri = surahAudioUris[id] ?: return@mapNotNull null
            val surah = QuranCatalogData.getSurahById(id)
            MediaItem.Builder()
                .setMediaId(id.toString())
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("سورة ${surah.nameAr}")
                        .setArtist(_state.value.reciterName)
                        .setAlbumTitle(if (isWirdBounded) "وِردي — ورد اليوم" else "وِردي — المصحف المرتل")
                        .build()
                )
                .build()
        }
        if (items.isEmpty()) return

        val firstSurahId = surahIds.first()
        val firstSurah = QuranCatalogData.getSurahById(firstSurahId)

        scope.launch {
            val timings = withContext(Dispatchers.IO) { resolveTimingsForSurah(firstSurahId) }
            currentSurahTimings = timings
            currentRepeatCompletedCount = 0

            val targetTimingIdx = timings.indexOfFirst { it.ayahNumber == startAyah }
            currentActiveTimingIndex = if (targetTimingIdx >= 0) targetTimingIdx else 0
            // Play Bismillah naturally when starting from Ayah 1; seek directly to exact ms for mid-surah ayahs
            val startPosMs = if (startAyah > 1 && targetTimingIdx >= 0) {
                timings[targetTimingIdx].startMs
            } else {
                0L
            }
            val exactPage = repository.getPageForAyah(firstSurahId, startAyah) ?: firstSurah.startPage

            _state.update {
                it.copy(
                    isWirdBoundedMode = isWirdBounded,
                    hasActivePlayback = true,
                    currentSurahId = firstSurahId,
                    currentSurahName = firstSurah.nameAr,
                    currentAyahNumber = startAyah,
                    currentPageNumber = exactPage,
                    statusMessage = null
                )
            }

            controller.setMediaItems(items, /* startIndex = */ 0, /* startPositionMs = */ startPosMs)
            controller.setPlaybackParameters(PlaybackParameters(_state.value.playbackSpeed, 1.0f))
            controller.prepare()
            controller.play()
        }
    }

    private fun onTransitionToSurah(surahId: Int) {
        val surah = QuranCatalogData.getSurahById(surahId)
        val firstPage = repository.getPageForAyah(surahId, 1) ?: surah.startPage
        _state.update {
            it.copy(
                currentSurahId = surahId,
                currentSurahName = surah.nameAr,
                currentAyahNumber = 1,
                currentPageNumber = firstPage
            )
        }
        scope.launch {
            currentSurahTimings = withContext(Dispatchers.IO) { resolveTimingsForSurah(surahId) }
            currentActiveTimingIndex = 0
            currentRepeatCompletedCount = 0
        }
    }

    /**
     * Toggles Play/Pause synchronized with the Mushaf page currently on screen:
     * - If playing -> pauses.
     * - If paused on the same page -> resumes cleanly.
     * - If idle or user navigated to another page while paused -> starts reciting from currentPage!
     */
    fun togglePlayPauseForPage(currentPage: Int) {
        val controller = mediaController
        if (controller == null) {
            pendingPlayAction = { togglePlayPauseForPage(currentPage) }
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.mediaItemCount > 0 && _state.value.currentPageNumber == currentPage) {
            controller.play()
        } else {
            playFromPage(currentPage)
        }
    }

    fun togglePlayPause(fallbackSurahId: Int? = null) {
        val controller = mediaController
        if (controller == null) {
            pendingPlayAction = { togglePlayPause(fallbackSurahId) }
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.mediaItemCount > 0) {
            controller.play()
        } else {
            playSurah(fallbackSurahId ?: _state.value.currentSurahId)
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(target)
        syncStateToPosition(target)
    }

    fun seekBy(deltaMs: Long) {
        val controller = mediaController ?: return
        val target = (controller.currentPosition + deltaMs).coerceIn(0L, controller.duration.coerceAtLeast(0L))
        controller.seekTo(target)
        syncStateToPosition(target)
    }

    fun nextAyahOrSurah() {
        val controller = mediaController ?: return
        if (currentSurahTimings.isNotEmpty() && currentActiveTimingIndex in 0 until currentSurahTimings.lastIndex) {
            val nextIdx = currentActiveTimingIndex + 1
            val next = currentSurahTimings[nextIdx]
            currentActiveTimingIndex = nextIdx
            controller.seekTo(next.startMs)
            val page = repository.getPageForAyah(next.surahId, next.ayahNumber) ?: _state.value.currentPageNumber
            _state.update {
                it.copy(
                    currentAyahNumber = next.ayahNumber,
                    currentPageNumber = page
                )
            }
        } else if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun previousAyahOrSurah() {
        val controller = mediaController ?: return
        if (currentSurahTimings.isNotEmpty() && currentActiveTimingIndex > 0) {
            val prevIdx = currentActiveTimingIndex - 1
            val prev = currentSurahTimings[prevIdx]
            currentActiveTimingIndex = prevIdx
            controller.seekTo(prev.startMs)
            val page = repository.getPageForAyah(prev.surahId, prev.ayahNumber) ?: _state.value.currentPageNumber
            _state.update {
                it.copy(
                    currentAyahNumber = prev.ayahNumber,
                    currentPageNumber = page
                )
            }
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        mediaController?.setPlaybackParameters(PlaybackParameters(clamped, 1.0f))
        _state.update { it.copy(playbackSpeed = clamped) }
        scope.launch { repository.preferences.setAudioPlaybackSpeed(clamped) }
    }

    fun setRepeatOption(option: RepeatModeOption) {
        currentRepeatCompletedCount = 0
        _state.update { it.copy(repeatOption = option) }
        mediaController?.repeatMode = if (option == RepeatModeOption.INFINITE && currentSurahTimings.isEmpty()) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
    }

    fun setRepeatRange(startAyah: Int?, endAyah: Int?) {
        currentRepeatCompletedCount = 0
        _state.update {
            it.copy(repeatRangeStartAyah = startAyah, repeatRangeEndAyah = endAyah)
        }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        _state.update {
            it.copy(
                sleepTimerOption = option,
                sleepRemainingSeconds = if (option.minutes > 0) option.minutes * 60 else null
            )
        }
        if (option.minutes > 0) {
            sleepTimerJob = scope.launch {
                var remaining = option.minutes * 60
                while (remaining > 0 && isActive) {
                    delay(1000L)
                    remaining--
                    _state.update { it.copy(sleepRemainingSeconds = remaining) }
                }
                if (isActive) {
                    mediaController?.pause()
                    _state.update {
                        it.copy(
                            sleepTimerOption = SleepTimerOption.OFF,
                            sleepRemainingSeconds = null,
                            statusMessage = "توقفت التلاوة تلقائياً بانتهاء مؤقت النوم"
                        )
                    }
                }
            }
        }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    private fun startPositionPoller() {
        positionPollJob?.cancel()
        positionPollJob = scope.launch {
            var tickCounter = 0
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.coerceAtLeast(0L)
                    val playing = controller.isPlaying

                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = playing
                        )
                    }

                    if (playing) {
                        handleVerseSyncAndRepeat(controller, pos)
                        tickCounter++
                        if (tickCounter >= 10) { // 10 * 100ms = 1 second
                            tickCounter = 0
                            listeningSecondsAccumulator++
                            if (listeningSecondsAccumulator >= 15) {
                                val delta = listeningSecondsAccumulator
                                listeningSecondsAccumulator = 0
                                repository.recordAudioListeningSeconds(delta)
                            }
                        }
                    }
                }
                delay(100L)
            }
        }
    }

    private fun findTimingIndexForPosition(positionMs: Long): Int {
        val timings = currentSurahTimings
        if (timings.isEmpty()) return -1
        if (positionMs < timings.first().startMs) return 0
        // Binary search for the last ayah whose startMs <= positionMs (O(log N), gap-free)
        var lo = 0
        var hi = timings.lastIndex
        var ans = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (timings[mid].startMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    private fun syncStateToPosition(positionMs: Long) {
        val idx = findTimingIndexForPosition(positionMs)
        if (idx >= 0) {
            currentActiveTimingIndex = idx
            val timing = currentSurahTimings[idx]
            val page = repository.getPageForAyah(timing.surahId, timing.ayahNumber) ?: _state.value.currentPageNumber
            _state.update {
                it.copy(
                    currentAyahNumber = timing.ayahNumber,
                    currentPageNumber = page
                )
            }
        }
    }

    private fun handleVerseSyncAndRepeat(controller: MediaController, positionMs: Long) {
        val idx = findTimingIndexForPosition(positionMs)
        if (idx < 0) return

        val timing = currentSurahTimings[idx]
        if (idx != currentActiveTimingIndex) {
            currentActiveTimingIndex = idx
            val page = repository.getPageForAyah(timing.surahId, timing.ayahNumber) ?: _state.value.currentPageNumber
            _state.update {
                it.copy(
                    currentAyahNumber = timing.ayahNumber,
                    currentPageNumber = page
                )
            }
        }

        // Stop cleanly at the exact final Ayah of today's Wird when in Wird-bounded listening mode
        if (_state.value.isWirdBoundedMode &&
            boundEndSurahId == timing.surahId &&
            boundEndAyahNumber != null &&
            timing.ayahNumber >= boundEndAyahNumber!! &&
            positionMs >= timing.endMs - 140L
        ) {
            controller.pause()
            if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_WIRD) {
                setSleepTimer(SleepTimerOption.OFF)
            }
            _state.update {
                it.copy(
                    isPlaying = false,
                    statusMessage = "أتممت الاستماع لورد اليوم بحمد الله"
                )
            }
            return
        }

        // Check repeat loop at end of ayah / ayah range
        val repeatOpt = _state.value.repeatOption
        val rangeStart = _state.value.repeatRangeStartAyah
        val rangeEnd = _state.value.repeatRangeEndAyah
        if (repeatOpt != RepeatModeOption.ONCE) {
            val loopEndTiming = if (rangeEnd != null) {
                currentSurahTimings.firstOrNull { it.ayahNumber == rangeEnd } ?: timing
            } else {
                timing
            }
            val loopStartTiming = if (rangeStart != null) {
                currentSurahTimings.firstOrNull { it.ayahNumber == rangeStart } ?: timing
            } else {
                timing
            }
            if (positionMs >= loopEndTiming.endMs - 160L) {
                if (repeatOpt == RepeatModeOption.INFINITE || currentRepeatCompletedCount + 1 < repeatOpt.count) {
                    currentRepeatCompletedCount++
                    controller.seekTo(loopStartTiming.startMs)
                } else {
                    currentRepeatCompletedCount = 0
                }
            }
        }
    }

    fun release() {
        positionPollJob?.cancel()
        sleepTimerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }
}
