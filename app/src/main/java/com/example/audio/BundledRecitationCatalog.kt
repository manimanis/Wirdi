package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.data.local.AudioTimingEntity
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Discovers the offline bundled Saad Al-Ghamdi (سعد الغامدي) Opus recitation assets
 * and parses the complete 114-Surah / 6,236-Ayah timing map from app assets.
 */
object BundledRecitationCatalog {
    const val DEFAULT_RECITER_ID = "saad_al_ghamdi_bundled"
    const val DEFAULT_RECITER_NAME = "الشيخ سعد الغامدي"
    const val AUDIO_ASSET_DIR = "audio/saad_ghamdi"
    const val TIMINGS_ASSET_FILE = "saad_ghamdi_timings.tsv"

    private val surahFileRegex = Regex("^(\\d{3})\\.(ogg|opus|mp3|m4a)$", RegexOption.IGNORE_CASE)

    fun discoverBundledSurahUris(context: Context): Map<Int, Uri> {
        val result = linkedMapOf<Int, Uri>()
        val files = runCatching { context.assets.list(AUDIO_ASSET_DIR) }.getOrNull().orEmpty()
        files.sorted().forEach { name ->
            val match = surahFileRegex.matchEntire(name) ?: return@forEach
            val surahId = match.groupValues[1].toIntOrNull() ?: return@forEach
            if (surahId in 1..114) {
                result[surahId] = Uri.parse("asset:///$AUDIO_ASSET_DIR/$name")
            }
        }
        return result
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
                                            fileRef = "%03d.ogg".format(surahId),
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
