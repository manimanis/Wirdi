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
    val reciterName: String = "لا توجد حزمة صوتية مضافة",
    val availableSurahCount: Int = 0,
    val isPlaying: Boolean = false,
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
 * Coordinates Media3 MediaController with local offline SAF audio packs (Opus/MP3/M4A/OGG),
 * verse-level SQLite timing synchronization, Wird-bounded auto-stop, repeat loops, and sleep timer.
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

    private val surahAudioUris = mutableMapOf<Int, Uri>()
    private var currentSurahTimings: List<AudioTimingEntity> = emptyList()
    private var currentRepeatCompletedCount = 0
    private var currentActiveTimingIndex = -1
    private var boundEndSurahId: Int? = null

    private var positionPollJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var listeningSecondsAccumulator = 0

    init {
        connectMediaController()
        scope.launch {
            val prefs = repository.preferences.getCurrent()
            _state.update {
                it.copy(
                    playbackSpeed = prefs.audioPlaybackSpeed,
                    reciterName = prefs.audioPackReciterName
                )
            }
            prefs.audioPackTreeUri?.let { uriStr ->
                scanLocalAudioPack(Uri.parse(uriStr), persistPreference = false)
            }
        }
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
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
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
                loadTimingsForSurah(nextSurahId)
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

            surahAudioUris.clear()
            surahAudioUris.putAll(found)

            if (persistPreference) {
                repository.preferences.setAudioPack(treeUri.toString(), folderName)
            }

            _state.update {
                it.copy(
                    hasLocalAudioPack = found.isNotEmpty(),
                    reciterName = if (found.isNotEmpty()) folderName else "المجلد لا يحتوي ملفات صوتية مرقمة (001..114)",
                    availableSurahCount = found.size,
                    statusMessage = if (found.isNotEmpty()) {
                        "تم تحميل حزمة «$folderName» (${found.size} سورة)"
                    } else {
                        "لم يتم العثور على ملفات صوتية مرقمة مثل 001.opus أو 001.mp3"
                    }
                )
            }

            if (found.isNotEmpty()) {
                "تم تحميل حزمة التلاوة «$folderName» (${found.size} سورة) بنجاح."
            } else {
                "المجلد المحدد لا يحتوي على ملفات سور مرقمة (001.opus .. 114.opus)."
            }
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

    fun playTodaysWird(wird: DailyWirdEntity) {
        val startSurah = QuranCatalogData.getPrimarySurahForPage(wird.startPage).id
        val endSurah = QuranCatalogData.getPrimarySurahForPage(wird.endPage).id
        val range = (startSurah..endSurah).filter { surahAudioUris.containsKey(it) }
        if (range.isEmpty()) {
            _state.update {
                it.copy(
                    statusMessage = "يرجى استيراد حزمة التلاوة الصوتية من جهازك (ملفات Opus/MP3 محلية بدون إنترنت)"
                )
            }
            return
        }
        boundEndSurahId = range.last()
        queueAndPlay(surahIds = range, startAyah = 1, isWirdBounded = true)
    }

    fun playSurah(surahId: Int, startAyah: Int = 1, isWirdMode: Boolean = false) {
        if (!surahAudioUris.containsKey(surahId)) {
            _state.update {
                it.copy(
                    currentSurahId = surahId,
                    currentSurahName = QuranCatalogData.getSurahById(surahId).nameAr,
                    currentAyahNumber = startAyah,
                    statusMessage = "ملف سورة ${QuranCatalogData.getSurahById(surahId).nameAr} غير موجود في الحزمة المحلية"
                )
            }
            return
        }
        val queue = (surahId..114).filter { surahAudioUris.containsKey(it) }
        boundEndSurahId = null
        queueAndPlay(surahIds = queue, startAyah = startAyah, isWirdBounded = isWirdMode)
    }

    private fun queueAndPlay(surahIds: List<Int>, startAyah: Int, isWirdBounded: Boolean) {
        val controller = mediaController ?: return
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
        _state.update {
            it.copy(
                isWirdBoundedMode = isWirdBounded,
                currentSurahId = firstSurahId,
                currentSurahName = firstSurah.nameAr,
                currentAyahNumber = startAyah,
                currentPageNumber = firstSurah.startPage,
                statusMessage = null
            )
        }

        controller.setMediaItems(items)
        controller.setPlaybackParameters(PlaybackParameters(_state.value.playbackSpeed, 1.0f))
        controller.prepare()
        controller.play()

        scope.launch {
            loadTimingsForSurah(firstSurahId)
            val targetTiming = currentSurahTimings.firstOrNull { it.ayahNumber == startAyah }
            if (targetTiming != null) {
                controller.seekTo(targetTiming.startMs)
            }
        }
    }

    private fun loadTimingsForSurah(surahId: Int) {
        val surah = QuranCatalogData.getSurahById(surahId)
        _state.update {
            it.copy(
                currentSurahId = surahId,
                currentSurahName = surah.nameAr,
                currentPageNumber = surah.startPage
            )
        }
        scope.launch {
            currentSurahTimings = repository.getAudioTimingsForSurah(_state.value.reciterName, surahId)
            currentActiveTimingIndex = -1
            currentRepeatCompletedCount = 0
        }
    }

    fun togglePlayPause(fallbackSurahId: Int? = null) {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.mediaItemCount > 0) {
            controller.play()
        } else {
            playSurah(fallbackSurahId ?: _state.value.currentSurahId)
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekBy(deltaMs: Long) {
        val controller = mediaController ?: return
        val target = (controller.currentPosition + deltaMs).coerceIn(0L, controller.duration.coerceAtLeast(0L))
        controller.seekTo(target)
    }

    fun nextAyahOrSurah() {
        val controller = mediaController ?: return
        if (currentSurahTimings.isNotEmpty() && currentActiveTimingIndex in 0 until currentSurahTimings.lastIndex) {
            val next = currentSurahTimings[currentActiveTimingIndex + 1]
            controller.seekTo(next.startMs)
            _state.update { it.copy(currentAyahNumber = next.ayahNumber) }
        } else if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun previousAyahOrSurah() {
        val controller = mediaController ?: return
        if (currentSurahTimings.isNotEmpty() && currentActiveTimingIndex > 0) {
            val prev = currentSurahTimings[currentActiveTimingIndex - 1]
            controller.seekTo(prev.startMs)
            _state.update { it.copy(currentAyahNumber = prev.ayahNumber) }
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
                        if (tickCounter >= 5) { // 5 * 200ms = 1 second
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
                delay(200L)
            }
        }
    }

    private fun handleVerseSyncAndRepeat(controller: MediaController, positionMs: Long) {
        if (currentSurahTimings.isEmpty()) return
        val idx = currentSurahTimings.indexOfFirst { positionMs in it.startMs..it.endMs }
        if (idx >= 0) {
            val timing = currentSurahTimings[idx]
            if (idx != currentActiveTimingIndex) {
                currentActiveTimingIndex = idx
                _state.update { it.copy(currentAyahNumber = timing.ayahNumber) }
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
                if (positionMs >= loopEndTiming.endMs - 220L) {
                    if (repeatOpt == RepeatModeOption.INFINITE || currentRepeatCompletedCount + 1 < repeatOpt.count) {
                        currentRepeatCompletedCount++
                        controller.seekTo(loopStartTiming.startMs)
                    } else {
                        currentRepeatCompletedCount = 0
                    }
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
