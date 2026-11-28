package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log

/**
 * Lightweight native Android [MediaPlayer] playback engine supporting both online HTTPS
 * streaming URLs and local SAF [Uri] audio packs. Used as the default compatibility engine
 * on Xiaomi / Redmi / POCO devices and as an automatic fallback for ExoPlayer.
 */
class NativeTilawaEngine(
    private val context: Context,
    private val onBufferingChanged: (Boolean) -> Unit,
    private val onPreparedPlaying: (durationMs: Long, startPosMs: Long) -> Unit,
    private val onTrackCompleted: () -> Unit,
    private val onError: (what: Int, extra: Int) -> Unit
) {
    private var mediaPlayer: MediaPlayer? = null
    private var prepared: Boolean = false
    private var currentSpeed: Float = 1.0f

    val isActive: Boolean
        get() = mediaPlayer != null

    val isPrepared: Boolean
        get() = prepared && mediaPlayer != null

    val isPlaying: Boolean
        get() = runCatching { prepared && (mediaPlayer?.isPlaying == true) }.getOrDefault(false)

    val currentPositionMs: Long
        get() = runCatching {
            if (prepared) (mediaPlayer?.currentPosition ?: 0).toLong().coerceAtLeast(0L) else 0L
        }.getOrDefault(0L)

    val durationMs: Long
        get() = runCatching {
            if (prepared) (mediaPlayer?.duration ?: 0).toLong().coerceAtLeast(0L) else 0L
        }.getOrDefault(0L)

    fun playUri(
        uri: Uri,
        startPosMs: Long,
        speed: Float
    ): Boolean {
        release()
        currentSpeed = speed.coerceIn(0.75f, 1.5f)
        val appContext = context.applicationContext

        return runCatching {
            onBufferingChanged(true)
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setVolume(1.0f, 1.0f)
            runCatching { mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK) }

            if (BundledRecitationCatalog.isRemoteUri(uri)) {
                mp.setDataSource(uri.toString())
            } else {
                mp.setDataSource(appContext, uri)
            }

            mp.setOnInfoListener { _, what, _ ->
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> onBufferingChanged(true)
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> onBufferingChanged(false)
                }
                false
            }

            mp.setOnPreparedListener { readyPlayer ->
                prepared = true
                onBufferingChanged(false)
                if (startPosMs > 0L) {
                    seekPlayer(readyPlayer, startPosMs)
                }
                readyPlayer.setVolume(1.0f, 1.0f)
                readyPlayer.start()
                if (currentSpeed != 1.0f) {
                    applySpeedToPlayer(readyPlayer, currentSpeed)
                }
                val dur = runCatching { readyPlayer.duration.toLong().coerceAtLeast(0L) }.getOrDefault(0L)
                onPreparedPlaying(dur, startPosMs)
            }

            mp.setOnCompletionListener {
                onBufferingChanged(false)
                onTrackCompleted()
            }

            mp.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "Native MediaPlayer error what=$what extra=$extra uri=$uri")
                prepared = false
                onBufferingChanged(false)
                release()
                onError(what, extra)
                true
            }

            mediaPlayer = mp
            mp.prepareAsync()
            true
        }.getOrElse { err ->
            Log.e(TAG, "Failed to initialize NativeTilawaEngine for $uri: ${err.message}", err)
            onBufferingChanged(false)
            release()
            onError(-1, -1)
            false
        }
    }

    fun pause() {
        runCatching {
            val mp = mediaPlayer ?: return
            if (prepared && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    fun resume(): Boolean {
        return runCatching {
            val mp = mediaPlayer ?: return false
            if (!prepared) return false
            mp.setVolume(1.0f, 1.0f)
            mp.start()
            if (currentSpeed != 1.0f) {
                applySpeedToPlayer(mp, currentSpeed)
            }
            true
        }.getOrDefault(false)
    }

    fun seekTo(positionMs: Long) {
        runCatching {
            val mp = mediaPlayer ?: return
            if (!prepared) return
            seekPlayer(mp, positionMs.coerceAtLeast(0L))
        }
    }

    fun setSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.75f, 1.5f)
        runCatching {
            val mp = mediaPlayer ?: return
            if (prepared) {
                val wasPlaying = mp.isPlaying
                applySpeedToPlayer(mp, currentSpeed)
                if (!wasPlaying && mp.isPlaying) {
                    mp.pause()
                }
            }
        }
    }

    fun release() {
        prepared = false
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { mp.setOnPreparedListener(null) }
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { mp.setOnInfoListener(null) }
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    private fun seekPlayer(mp: MediaPlayer, targetMs: Long) {
        val clamped = targetMs.coerceAtLeast(0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mp.seekTo(clamped, MediaPlayer.SEEK_CLOSEST)
        } else {
            mp.seekTo(clamped.toInt())
        }
    }

    private fun applySpeedToPlayer(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = mp.playbackParams
                params.speed = speed
                mp.playbackParams = params
            }.onFailure { err ->
                Log.w(TAG, "PlaybackParams speed ($speed) unsupported on device: ${err.message}")
            }
        }
    }

    companion object {
        private const val TAG = "NativeTilawaEngine"
    }
}
