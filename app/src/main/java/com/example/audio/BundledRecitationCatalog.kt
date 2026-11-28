package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.data.local.AudioTimingEntity
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Provides online HTTPS streaming URLs for all 114 Surahs recited by Sheikh Saad Al-Ghamdi
 * (الشيخ سعد الغامدي) — keeping audio files out of the APK so the install stays lightweight —
 * while parsing the tiny bundled 114-Surah / 6,236-Ayah timing map for instant verse-by-verse
 * highlighting and automatic page-turning synchronization.
 */
object BundledRecitationCatalog {
    const val DEFAULT_RECITER_ID = "saad_al_ghamdi_stream"
    const val DEFAULT_RECITER_NAME = "الشيخ سعد الغامدي"
    const val TIMINGS_ASSET_FILE = "saad_ghamdi_timings.tsv"

    // Primary stream (mp3quran.net) matches saad_ghamdi_timings.tsv millisecond timestamps exactly
    private const val PRIMARY_STREAM_BASE = "https://server7.mp3quran.net/s_gmd"
    // Mirror fallback if primary host is temporarily unreachable on a carrier network
    private const val FALLBACK_STREAM_BASE = "https://download.quranicaudio.com/quran/sa3d_al-ghaamidi/complete"

    fun getPrimaryStreamUrl(surahId: Int): String =
        "$PRIMARY_STREAM_BASE/%03d.mp3".format(surahId.coerceIn(1, 114))

    fun getFallbackStreamUrl(surahId: Int): String =
        "$FALLBACK_STREAM_BASE/%03d.mp3".format(surahId.coerceIn(1, 114))

    fun buildDefaultOnlineSurahUris(): Map<Int, Uri> {
        val result = linkedMapOf<Int, Uri>()
        for (surahId in 1..114) {
            result[surahId] = Uri.parse(getPrimaryStreamUrl(surahId))
        }
        return result
    }

    fun isRemoteUri(uri: Uri?): Boolean {
        val scheme = uri?.scheme?.lowercase()
        return scheme == "https" || scheme == "http"
    }

    fun loadAllBundledTimings(context: Context): Map<Int, List<AudioTimingEntity>> {
        val grouped = HashMap<Int, ArrayList<AudioTimingEntity>>(114)
        runCatching {
            context.assets.open(TIMINGS_ASSET_FILE).use { raw ->
                BufferedReader(InputStreamReader(raw, Charsets.UTF_8), 32 * 1024).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        if (line.isNotEmpty()) {
                            val t1 = line.indexOf('\t')
                            val t2 = if (t1 > 0) line.indexOf('\t', t1 + 1) else -1
                            val t3 = if (t2 > 0) line.indexOf('\t', t2 + 1) else -1
                            if (t1 > 0 && t2 > 0 && t3 > 0) {
                                val surahId = line.substring(0, t1).toIntOrNull()
                                val ayahNum = line.substring(t1 + 1, t2).toIntOrNull()
                                val startMs = line.substring(t2 + 1, t3).toLongOrNull()
                                val endMs = line.substring(t3 + 1).toLongOrNull()
                                if (surahId != null && ayahNum != null && startMs != null && endMs != null) {
                                    grouped.getOrPut(surahId) { ArrayList() }.add(
                                        AudioTimingEntity(
                                            reciterId = DEFAULT_RECITER_ID,
                                            surahId = surahId,
                                            ayahNumber = ayahNum,
                                            fileRef = "%03d.mp3".format(surahId),
                                            startMs = startMs,
                                            endMs = endMs
                                        )
                                    )
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                }
            }
        }
        return grouped
    }
}
