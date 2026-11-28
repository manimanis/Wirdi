package com.example.audio

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import com.example.data.local.AudioTimingEntity
import com.example.data.local.DailyWirdEntity
import com.example.data.local.QuranCatalogData
import com.example.data.repository.WirdiRepository
import com.example.domain.ArabicNormalizer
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
    val hasLocalAudioPack: Boolean = true,
    val isUsingBundledDefault: Boolean = true,
    val isUsingCompatibilityPlayer: Boolean = false,
    val isBuffering: Boolean = false,
    val reciterName: String = BundledRecitationCatalog.DEFAULT_RECITER_NAME,
    val availableSurahCount: Int = 114,
    val bundledSurahCount: Int = 114,
    val isPlaying: Boolean = false,
    val hasActivePlayback: Boolean = false,
    val isWirdBoundedMode: Boolean = false,
    val isMissingSurahNotice: Boolean = false,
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
 * Coordinates online HTTPS Tilawa streaming (all 114 Surahs of Sheikh Saad Al-Ghamdi without
 * bundling audio files in the APK) as well as optional user-imported local SAF audio packs,
 * with exact millisecond verse highlighting, automatic Mushaf page turning, Wird-bounded
 * auto-stop, repeat loops, and sleep timer.
 *
 * Uses a dual-engine architecture hardened for Xiaomi / Redmi / MediaTek / MIUI devices:
 * 1. Primary: In-process ExoPlayer with software-first audio decoder selection + mirror fallback.
 * 2. Compatibility Engine: Native Android [MediaPlayer] (default on Xiaomi/Redmi/POCO and
 *    automatic fallback if ExoPlayer errors or stalls).
 */
class TilawaController(
    private val context: Context,
    private val repository: WirdiRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(TilawaUiState())
    val state: StateFlow<TilawaUiState> = _state.asStateFlow()

    private var directPlayer: ExoPlayer? = null
    private var useNativeFallbackEngine: Boolean = isXiaomiFamilyDevice()
    private var fallbackAttemptStage: Int = 0
    private var useFallbackStreamMirror: Boolean = false
    private var audioFocusRequest: AudioFocusRequest? = null

    private val defaultOnlineUris = mutableMapOf<Int, Uri>()
    private val surahAudioUris = mutableMapOf<Int, Uri>()

    @Volatile
    private var bundledTimingsBySurah: Map<Int, List<AudioTimingEntity>> = emptyMap()

    private var currentSurahTimings: List<AudioTimingEntity> = emptyList()
    private var currentRepeatCompletedCount = 0
    private var currentActiveTimingIndex = -1
    private var boundEndSurahId: Int? = null
    private var boundEndAyahNumber: Int? = null

    private var activeQueueSurahIds: List<Int> = emptyList()
    private var activeQueueIndex: Int = 0
    private var activeQueueIsWirdBounded: Boolean = false

    private var positionPollJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var playbackWatchdogJob: Job? = null
    private var listeningSecondsAccumulator = 0

    private val nativeEngine = NativeTilawaEngine(
        context = context,
        onBufferingChanged = { buffering ->
            _state.update { it.copy(isBuffering = buffering) }
        },
        onPreparedPlaying = { durMs, startPosMs ->
            val mutedHint = mutedVolumeWarningOrNull()
            _state.update {
                it.copy(
                    isPlaying = true,
                    isBuffering = false,
                    hasActivePlayback = true,
                    isUsingCompatibilityPlayer = true,
                    durationMs = durMs,
                    positionMs = startPosMs,
                    isMissingSurahNotice = false,
                    statusMessage = mutedHint
                )
            }
            startPositionPoller()
        },
        onTrackCompleted = {
            handleNativeTrackCompleted()
        },
        onError = { what, extra ->
            handlePlaybackFailure("رمز $what/$extra")
        }
    )

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (isActiveEnginePlaying()) {
                    pauseActiveEngine()
                }
            }
        }
    }

    init {
        _state.update { it.copy(isUsingCompatibilityPlayer = useNativeFallbackEngine) }
        loadDefaultOnlineCatalogSync()
        scope.launch {
            val timings = withContext(Dispatchers.IO) {
                BundledRecitationCatalog.loadAllBundledTimings(context)
            }
            bundledTimingsBySurah = timings

            val prefs = repository.preferences.getCurrent()
            _state.update {
                it.copy(playbackSpeed = prefs.audioPlaybackSpeed)
            }
            directPlayer?.setPlaybackParameters(PlaybackParameters(prefs.audioPlaybackSpeed, 1.0f))

            if (!prefs.audioPackTreeUri.isNullOrBlank()) {
                scanLocalAudioPack(Uri.parse(prefs.audioPackTreeUri), persistPreference = false)
            }
        }
    }

    /**
     * Creates or returns the single shared ExoPlayer instance on the main thread.
     * Prioritizes AOSP/Google software audio decoders over vendor MediaTek hardware decoders.
     */
    @OptIn(UnstableApi::class)
    fun getOrCreatePlayer(): ExoPlayer {
        directPlayer?.let { return it }

        val softwareFirstCodecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val allCodecs = MediaCodecUtil.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (mimeType.startsWith("audio/")) {
                allCodecs.sortedBy { info ->
                    val lower = info.name.lowercase()
                    when {
                        info.softwareOnly ||
                            lower.startsWith("c2.android.") ||
                            lower.startsWith("omx.google.") -> 0
                        lower.contains("mtk") || lower.contains("mediatek") -> 2
                        else -> 1
                    }
                }
            } else {
                allCodecs
            }
        }

        val renderersFactory = DefaultRenderersFactory(context.applicationContext)
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(softwareFirstCodecSelector)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val created = ExoPlayer.Builder(context.applicationContext, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        created.volume = 1.0f
        created.addListener(playerListener)
        created.setPlaybackParameters(PlaybackParameters(_state.value.playbackSpeed, 1.0f))
        directPlayer = created
        startPositionPoller()
        return created
    }

    private fun hasNetworkConnection(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun requestMediaAudioFocusBestEffort() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }.onFailure { err ->
            Log.w(TAG, "Best-effort AudioFocus request ignored: ${err.message}")
        }
    }

    private fun abandonMediaAudioFocus() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusChangeListener)
            }
        }
    }

    private fun mutedVolumeWarningOrNull(): String? {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
        val vol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return if (vol <= 0) {
            "تنبيه: صوت الوسائط في جهازك صامت (٠)، يرجى رفع الصوت لسماع التلاوة"
        } else {
            null
        }
    }

    private fun loadDefaultOnlineCatalogSync() {
        val online = BundledRecitationCatalog.buildDefaultOnlineSurahUris()
        defaultOnlineUris.clear()
        defaultOnlineUris.putAll(online)
        surahAudioUris.clear()
        surahAudioUris.putAll(online)

        _state.update {
            it.copy(
                hasLocalAudioPack = true,
                isUsingBundledDefault = true,
                reciterName = BundledRecitationCatalog.DEFAULT_RECITER_NAME,
                availableSurahCount = online.size,
                bundledSurahCount = online.size
            )
        }
    }

    private fun resolveEffectiveUri(surahId: Int): Uri? {
        val configured = surahAudioUris[surahId] ?: return null
        // If using the default online Saad Al-Ghamdi stream and primary host failed, switch to mirror
        if (useFallbackStreamMirror && configured == defaultOnlineUris[surahId]) {
            return Uri.parse(BundledRecitationCatalog.getFallbackStreamUrl(surahId))
        }
        return configured
    }

    private fun ensureBundledTimingsLoadedSync(): Map<Int, List<AudioTimingEntity>> {
        if (bundledTimingsBySurah.isEmpty()) {
            bundledTimingsBySurah = BundledRecitationCatalog.loadAllBundledTimings(context)
        }
        return bundledTimingsBySurah
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (useNativeFallbackEngine) return
            if (isPlaying) {
                playbackWatchdogJob?.cancel()
            }
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    isBuffering = if (isPlaying) false else it.isBuffering,
                    hasActivePlayback = it.hasActivePlayback || isPlaying
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (useNativeFallbackEngine) return
            val prevSurah = _state.value.currentSurahId
            val nextSurahId = mediaItem?.mediaId?.toIntOrNull()
            if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_SURAH &&
                nextSurahId != null && nextSurahId != prevSurah
            ) {
                directPlayer?.pause()
                setSleepTimer(SleepTimerOption.OFF)
                _state.update { it.copy(statusMessage = "توقفت التلاوة عند نهاية السورة", isMissingSurahNotice = false) }
                return
            }
            if (nextSurahId != null && nextSurahId != prevSurah) {
                val idxInQueue = activeQueueSurahIds.indexOf(nextSurahId)
                if (idxInQueue >= 0) activeQueueIndex = idxInQueue
                onTransitionToSurah(nextSurahId)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (useNativeFallbackEngine) return
            when (playbackState) {
                Player.STATE_BUFFERING -> _state.update { it.copy(isBuffering = true) }
                Player.STATE_READY -> _state.update { it.copy(isBuffering = false) }
                Player.STATE_ENDED -> {
                    playbackWatchdogJob?.cancel()
                    _state.update { it.copy(isBuffering = false) }
                    onPlaybackQueueEnded()
                }
                else -> Unit
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (useNativeFallbackEngine) return
            playbackWatchdogJob?.cancel()
            Log.e(TAG, "ExoPlayer error (${error.errorCodeName}): ${error.message}", error)
            handlePlaybackFailure(error.errorCodeName)
        }
    }

    /**
     * Multi-stage recovery on stream/playback errors:
     * Stage 1: Switch between primary & fallback HTTPS stream mirror (for online Saad Al-Ghamdi).
     * Stage 2: Switch playback engine (Native MediaPlayer <-> Software-First ExoPlayer).
     * Stage 3: Surface a clear, readable Arabic status message.
     */
    private fun handlePlaybackFailure(errorDetail: String) {
        val surahId = activeQueueSurahIds.getOrNull(activeQueueIndex) ?: _state.value.currentSurahId
        val uri = resolveEffectiveUri(surahId)

        if (BundledRecitationCatalog.isRemoteUri(uri) && !hasNetworkConnection()) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isMissingSurahNotice = false,
                    statusMessage = "لا يوجد اتصال بالإنترنت. يرجى تفعيل الشبكة لتشغيل التلاوة أو استيراد مجلد صوتي محلي."
                )
            }
            return
        }

        val isDefaultStream = surahAudioUris[surahId] == defaultOnlineUris[surahId]
        val remainingQueue = if (activeQueueIndex in activeQueueSurahIds.indices) {
            activeQueueSurahIds.subList(activeQueueIndex, activeQueueSurahIds.size)
        } else {
            listOf(surahId)
        }

        if (fallbackAttemptStage == 0 && isDefaultStream) {
            fallbackAttemptStage = 1
            useFallbackStreamMirror = !useFallbackStreamMirror
            Log.w(TAG, "Retrying surah $surahId via alternate HTTPS mirror (useFallbackMirror=$useFallbackStreamMirror)")
            queueAndPlay(
                surahIds = remainingQueue,
                startAyah = _state.value.currentAyahNumber,
                isWirdBounded = activeQueueIsWirdBounded,
                resetFallbackState = false
            )
            return
        }

        if (fallbackAttemptStage <= 1) {
            fallbackAttemptStage = 2
            useNativeFallbackEngine = !useNativeFallbackEngine
            Log.w(TAG, "Switching playback engine to useNativeFallbackEngine=$useNativeFallbackEngine after error ($errorDetail)")
            _state.update { it.copy(isUsingCompatibilityPlayer = useNativeFallbackEngine) }
            queueAndPlay(
                surahIds = remainingQueue,
                startAyah = _state.value.currentAyahNumber,
                isWirdBounded = activeQueueIsWirdBounded,
                resetFallbackState = false
            )
            return
        }

        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isMissingSurahNotice = false,
                statusMessage = "تعذر تشغيل التلاوة عبر الإنترنت ($errorDetail). تحقق من اتصال الشبكة ثم أعد المحاولة."
            )
        }
    }

    private fun onPlaybackQueueEnded() {
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isMissingSurahNotice = false,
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

    private fun handleNativeTrackCompleted() {
        if (!useNativeFallbackEngine) return
        if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_SURAH) {
            setSleepTimer(SleepTimerOption.OFF)
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isMissingSurahNotice = false,
                    statusMessage = "توقفت التلاوة عند نهاية السورة"
                )
            }
            return
        }
        if (_state.value.repeatOption == RepeatModeOption.INFINITE && currentSurahTimings.isEmpty()) {
            val surahId = activeQueueSurahIds.getOrNull(activeQueueIndex) ?: _state.value.currentSurahId
            startNativeSurahPlayback(surahId, 0L)
            return
        }
        val nextIdx = activeQueueIndex + 1
        if (nextIdx in activeQueueSurahIds.indices) {
            activeQueueIndex = nextIdx
            val nextSurahId = activeQueueSurahIds[nextIdx]
            onTransitionToSurah(nextSurahId)
            startNativeSurahPlayback(nextSurahId, 0L)
        } else {
            onPlaybackQueueEnded()
        }
    }

    private fun startNativeSurahPlayback(surahId: Int, startPosMs: Long) {
        val uri = resolveEffectiveUri(surahId) ?: return
        if (BundledRecitationCatalog.isRemoteUri(uri) && !hasNetworkConnection()) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isMissingSurahNotice = false,
                    statusMessage = "لا يوجد اتصال بالإنترنت. يرجى تفعيل الشبكة لتشغيل التلاوة أو استيراد مجلد صوتي محلي."
                )
            }
            return
        }

        requestMediaAudioFocusBestEffort()
        nativeEngine.playUri(
            uri = uri,
            startPosMs = startPosMs,
            speed = _state.value.playbackSpeed
        )
    }

    /**
     * Switches between Software-First ExoPlayer and Native Android MediaPlayer compatibility mode.
     */
    fun toggleCompatibilityAudioEngine() {
        val wasPlaying = isActiveEnginePlaying() || _state.value.hasActivePlayback
        val targetSurah = _state.value.currentSurahId
        val targetAyah = _state.value.currentAyahNumber
        val wasWird = _state.value.isWirdBoundedMode

        pauseActiveEngine()
        nativeEngine.release()
        directPlayer?.stop()

        useNativeFallbackEngine = !useNativeFallbackEngine
        val label = if (useNativeFallbackEngine) {
            "تم التبديل إلى محرك الصوت التوافقي (MediaPlayer)"
        } else {
            "تم التبديل إلى محرك البث الافتراضي (ExoPlayer)"
        }
        _state.update {
            it.copy(
                isUsingCompatibilityPlayer = useNativeFallbackEngine,
                isPlaying = false,
                isBuffering = false,
                isMissingSurahNotice = false,
                statusMessage = label
            )
        }
        if (wasPlaying && surahAudioUris.containsKey(targetSurah)) {
            playSurah(surahId = targetSurah, startAyah = targetAyah, isWirdMode = wasWird)
        }
    }

    /**
     * Imports a local offline reciter pack from internal storage / SD card via SAF tree URI.
     * Any Surahs missing from the local folder still fall back seamlessly to online streaming.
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
            val supportedExt = setOf("m4a", "mp3", "opus", "ogg", "aac", "wav", "flac")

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
                surahAudioUris.clear()
                surahAudioUris.putAll(defaultOnlineUris)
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
                        isMissingSurahNotice = false,
                        statusMessage = "تم تحميل حزمة «$folderName» (${ArabicNormalizer.toArabicDigits(found.size)} سورة محلية)"
                    )
                }
                "تم تحميل حزمة التلاوة «$folderName» (${ArabicNormalizer.toArabicDigits(found.size)} سورة) بنجاح."
            } else {
                "المجلد المحدد لا يحتوي على ملفات سور مرقمة (001.mp3 .. 114.mp3)."
            }
        }
    }

    /** Restores Sheikh Saad Al-Ghamdi online streaming (all 114 Surahs) as active reciter. */
    suspend fun resetToBundledDefault() {
        pauseActiveEngine()
        nativeEngine.release()
        directPlayer?.stop()
        useFallbackStreamMirror = false
        repository.preferences.setAudioPack(null, BundledRecitationCatalog.DEFAULT_RECITER_NAME)
        loadDefaultOnlineCatalogSync()
        _state.update {
            it.copy(
                hasActivePlayback = false,
                isPlaying = false,
                isBuffering = false,
                isMissingSurahNotice = false,
                statusMessage = "تمت العودة لتلاوة ${BundledRecitationCatalog.DEFAULT_RECITER_NAME} عبر الإنترنت (١١٤ سورة)"
            )
        }
    }

    /** Also allows attaching a single local audio file directly for the currently viewed Surah. */
    suspend fun attachSingleSurahAudioFile(surahId: Int, fileUri: Uri, displayName: String) {
        surahAudioUris[surahId] = fileUri
        val reciter = displayName.substringBeforeLast('.').ifBlank { "تلاوة محلية" }
        _state.update {
            it.copy(
                hasLocalAudioPack = true,
                reciterName = reciter,
                availableSurahCount = surahAudioUris.size,
                isMissingSurahNotice = false,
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
        if (range.isEmpty()) return
        boundEndSurahId = endSurah
        boundEndAyahNumber = endAyahNum
        val effectiveStartAyah = if (range.first() == startSurah) startAyahNum else 1
        queueAndPlay(surahIds = range, startAyah = effectiveStartAyah, isWirdBounded = true)
    }

    fun playSurah(surahId: Int, startAyah: Int = 1, isWirdMode: Boolean = false) {
        val queue = (surahId..114).filter { surahAudioUris.containsKey(it) }
        if (queue.isEmpty()) return
        boundEndSurahId = null
        boundEndAyahNumber = null
        queueAndPlay(surahIds = queue, startAyah = startAyah, isWirdBounded = isWirdMode)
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

    private fun queueAndPlay(
        surahIds: List<Int>,
        startAyah: Int,
        isWirdBounded: Boolean,
        resetFallbackState: Boolean = true
    ) {
        if (surahIds.isEmpty()) return
        val firstSurahId = surahIds.first()
        val firstUri = resolveEffectiveUri(firstSurahId)

        if (BundledRecitationCatalog.isRemoteUri(firstUri) && !hasNetworkConnection()) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isMissingSurahNotice = false,
                    statusMessage = "تحتاج التلاوة عبر الإنترنت إلى اتصال بالشبكة. يرجى تفعيل الإنترنت أو استيراد مجلد تلاوة محلي."
                )
            }
            return
        }

        if (resetFallbackState) {
            fallbackAttemptStage = 0
        }
        activeQueueSurahIds = surahIds
        activeQueueIndex = 0
        activeQueueIsWirdBounded = isWirdBounded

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
            val mutedHint = mutedVolumeWarningOrNull()

            _state.update {
                it.copy(
                    isWirdBoundedMode = isWirdBounded,
                    hasActivePlayback = true,
                    isBuffering = BundledRecitationCatalog.isRemoteUri(firstUri),
                    isMissingSurahNotice = false,
                    currentSurahId = firstSurahId,
                    currentSurahName = firstSurah.nameAr,
                    currentAyahNumber = startAyah,
                    currentPageNumber = exactPage,
                    statusMessage = mutedHint
                )
            }

            if (useNativeFallbackEngine) {
                directPlayer?.pause()
                startNativeSurahPlayback(firstSurahId, startPosMs)
            } else {
                nativeEngine.release()
                val player = getOrCreatePlayer()
                val items = surahIds.mapNotNull { id ->
                    val uri = resolveEffectiveUri(id) ?: return@mapNotNull null
                    val surah = QuranCatalogData.getSurahById(id)
                    MediaItem.Builder()
                        .setMediaId(id.toString())
                        .setUri(uri)
                        .setRequestMetadata(
                            MediaItem.RequestMetadata.Builder()
                                .setMediaUri(uri)
                                .build()
                        )
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle("سورة ${surah.nameAr}")
                                .setArtist(_state.value.reciterName)
                                .setAlbumTitle(if (isWirdBounded) "وِردي — ورد اليوم" else "وِردي — المصحف المرتل")
                                .build()
                        )
                        .build()
                }
                if (items.isEmpty()) return@launch

                requestMediaAudioFocusBestEffort()
                player.volume = 1.0f
                player.setMediaItems(items, /* startIndex = */ 0, /* startPositionMs = */ startPosMs)
                player.setPlaybackParameters(PlaybackParameters(_state.value.playbackSpeed, 1.0f))
                player.prepare()
                player.play()

                // Network-aware watchdog: if ExoPlayer stalls after 6.5s despite playWhenReady, recover
                playbackWatchdogJob?.cancel()
                playbackWatchdogJob = scope.launch {
                    delay(6500L)
                    val p = directPlayer
                    if (!useNativeFallbackEngine && p != null && p.playWhenReady) {
                        val stalled = !p.isPlaying && p.playbackState != Player.STATE_ENDED
                        if (stalled) {
                            Log.w(TAG, "ExoPlayer stream stalled (state=${p.playbackState}); triggering recovery")
                            handlePlaybackFailure("STREAM_TIMEOUT")
                        }
                    }
                }
            }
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

    private fun isActiveEnginePlaying(): Boolean {
        return if (useNativeFallbackEngine) {
            nativeEngine.isPlaying
        } else {
            directPlayer?.isPlaying == true
        }
    }

    private fun pauseActiveEngine() {
        playbackWatchdogJob?.cancel()
        if (useNativeFallbackEngine) {
            nativeEngine.pause()
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
        } else {
            directPlayer?.pause()
            _state.update { it.copy(isBuffering = false) }
        }
    }

    private fun seekActiveEngine(targetMs: Long) {
        val clamped = targetMs.coerceAtLeast(0L)
        if (useNativeFallbackEngine) {
            nativeEngine.seekTo(clamped)
        } else {
            directPlayer?.seekTo(clamped)
        }
    }

    fun togglePlayPauseForPage(currentPage: Int) {
        if (isActiveEnginePlaying()) {
            pauseActiveEngine()
            return
        }
        if (useNativeFallbackEngine) {
            if (nativeEngine.isPrepared && _state.value.currentPageNumber == currentPage) {
                requestMediaAudioFocusBestEffort()
                if (nativeEngine.resume()) {
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            isMissingSurahNotice = false,
                            statusMessage = mutedVolumeWarningOrNull()
                        )
                    }
                    return
                }
            }
            playFromPage(currentPage)
            return
        }

        val player = getOrCreatePlayer()
        if (player.mediaItemCount > 0 &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED &&
            _state.value.currentPageNumber == currentPage
        ) {
            requestMediaAudioFocusBestEffort()
            player.volume = 1.0f
            player.play()
            mutedVolumeWarningOrNull()?.let { hint ->
                _state.update { it.copy(statusMessage = hint, isMissingSurahNotice = false) }
            }
        } else {
            playFromPage(currentPage)
        }
    }

    fun togglePlayPause(fallbackSurahId: Int? = null) {
        if (isActiveEnginePlaying()) {
            pauseActiveEngine()
            return
        }
        if (useNativeFallbackEngine) {
            if (nativeEngine.isPrepared) {
                requestMediaAudioFocusBestEffort()
                if (nativeEngine.resume()) {
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            isMissingSurahNotice = false,
                            statusMessage = mutedVolumeWarningOrNull()
                        )
                    }
                    return
                }
            }
            playSurah(fallbackSurahId ?: _state.value.currentSurahId)
            return
        }

        val player = getOrCreatePlayer()
        if (player.mediaItemCount > 0 &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED
        ) {
            requestMediaAudioFocusBestEffort()
            player.volume = 1.0f
            player.play()
            mutedVolumeWarningOrNull()?.let { hint ->
                _state.update { it.copy(statusMessage = hint, isMissingSurahNotice = false) }
            }
        } else {
            playSurah(fallbackSurahId ?: _state.value.currentSurahId)
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        seekActiveEngine(target)
        syncStateToPosition(target)
    }

    fun seekBy(deltaMs: Long) {
        val currentPos = if (useNativeFallbackEngine) {
            nativeEngine.currentPositionMs
        } else {
            directPlayer?.currentPosition ?: return
        }
        val duration = if (useNativeFallbackEngine) {
            nativeEngine.durationMs
        } else {
            directPlayer?.duration ?: 0L
        }
        val target = (currentPos + deltaMs).coerceIn(0L, duration.coerceAtLeast(0L))
        seekActiveEngine(target)
        syncStateToPosition(target)
    }

    fun nextAyahOrSurah() {
        if (currentSurahTimings.isNotEmpty() && currentActiveTimingIndex in 0 until currentSurahTimings.lastIndex) {
            val nextIdx = currentActiveTimingIndex + 1
            val next = currentSurahTimings[nextIdx]
            currentActiveTimingIndex = nextIdx
            seekActiveEngine(next.startMs)
            val page = repository.getPageForAyah(next.surahId, next.ayahNumber) ?: _state.value.currentPageNumber
            _state.update {
                it.copy(
                    currentAyahNumber = next.ayahNumber,
                    currentPageNumber = page
                )
            }
        } else if (useNativeFallbackEngine) {
            val nextQueueIdx = activeQueueIndex + 1
            if (nextQueueIdx in activeQueueSurahIds.indices) {
                activeQueueIndex = nextQueueIdx
                val nextSurahId = activeQueueSurahIds[nextQueueIdx]
                onTransitionToSurah(nextSurahId)
                startNativeSurahPlayback(nextSurahId, 0L)
            }
        } else if (directPlayer?.hasNextMediaItem() == true) {
            directPlayer?.seekToNextMediaItem()
        }
    }

    fun previousAyahOrSurah() {
        if (currentSurahTimings.isNotEmpty() && currentActiveTimingIndex > 0) {
            val prevIdx = currentActiveTimingIndex - 1
            val prev = currentSurahTimings[prevIdx]
            currentActiveTimingIndex = prevIdx
            seekActiveEngine(prev.startMs)
            val page = repository.getPageForAyah(prev.surahId, prev.ayahNumber) ?: _state.value.currentPageNumber
            _state.update {
                it.copy(
                    currentAyahNumber = prev.ayahNumber,
                    currentPageNumber = page
                )
            }
        } else if (useNativeFallbackEngine) {
            val prevQueueIdx = activeQueueIndex - 1
            if (prevQueueIdx in activeQueueSurahIds.indices) {
                activeQueueIndex = prevQueueIdx
                val prevSurahId = activeQueueSurahIds[prevQueueIdx]
                onTransitionToSurah(prevSurahId)
                startNativeSurahPlayback(prevSurahId, 0L)
            } else {
                seekActiveEngine(0L)
            }
        } else if (directPlayer?.hasPreviousMediaItem() == true) {
            directPlayer?.seekToPreviousMediaItem()
        } else {
            seekActiveEngine(0L)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        directPlayer?.setPlaybackParameters(PlaybackParameters(clamped, 1.0f))
        nativeEngine.setSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
        scope.launch { repository.preferences.setAudioPlaybackSpeed(clamped) }
    }

    fun setRepeatOption(option: RepeatModeOption) {
        currentRepeatCompletedCount = 0
        _state.update { it.copy(repeatOption = option) }
        directPlayer?.repeatMode = if (option == RepeatModeOption.INFINITE && currentSurahTimings.isEmpty()) {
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
                    pauseActiveEngine()
                    _state.update {
                        it.copy(
                            sleepTimerOption = SleepTimerOption.OFF,
                            sleepRemainingSeconds = null,
                            isMissingSurahNotice = false,
                            statusMessage = "توقفت التلاوة تلقائياً بانتهاء مؤقت النوم"
                        )
                    }
                }
            }
        }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null, isMissingSurahNotice = false) }
    }

    private fun startPositionPoller() {
        if (positionPollJob?.isActive == true) return
        positionPollJob = scope.launch {
            var tickCounter = 0
            while (isActive) {
                val pos: Long
                val dur: Long
                val playing: Boolean
                if (useNativeFallbackEngine) {
                    pos = nativeEngine.currentPositionMs
                    dur = nativeEngine.durationMs
                    playing = nativeEngine.isPlaying
                } else {
                    val p = directPlayer
                    pos = p?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    dur = p?.duration?.coerceAtLeast(0L) ?: 0L
                    playing = p?.isPlaying == true
                }

                if (directPlayer != null || nativeEngine.isActive) {
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = playing
                        )
                    }

                    if (playing) {
                        handleVerseSyncAndRepeat(pos)
                        tickCounter++
                        if (tickCounter >= 10) {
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

    private fun handleVerseSyncAndRepeat(positionMs: Long) {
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
            pauseActiveEngine()
            if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_WIRD) {
                setSleepTimer(SleepTimerOption.OFF)
            }
            _state.update {
                it.copy(
                    isPlaying = false,
                    isMissingSurahNotice = false,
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
                    seekActiveEngine(loopStartTiming.startMs)
                } else {
                    currentRepeatCompletedCount = 0
                }
            }
        }
    }

    fun release() {
        playbackWatchdogJob?.cancel()
        positionPollJob?.cancel()
        sleepTimerJob?.cancel()
        abandonMediaAudioFocus()
        nativeEngine.release()
        directPlayer?.release()
        directPlayer = null
    }

    companion object {
        private const val TAG = "TilawaController"

        private fun isXiaomiFamilyDevice(): Boolean {
            val mfg = Build.MANUFACTURER.orEmpty().lowercase()
            val brand = Build.BRAND.orEmpty().lowercase()
            return mfg.contains("xiaomi") ||
                brand.contains("xiaomi") ||
                brand.contains("redmi") ||
                brand.contains("poco")
        }
    }
}
