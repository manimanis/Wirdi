package com.example

import com.example.data.local.QuranCatalogData
import com.example.domain.ArabicNormalizer
import com.example.domain.SplitMode
import com.example.domain.WirdPlannerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WirdPlannerEngineTest {

    @Test
    fun equitableDivision_exactSumNoGapsMaxDiffOne_acrossAllSpecDurations() {
        val durations = listOf(3, 7, 14, 15, 29, 30, 40, 100, 365)
        val baseEpochDay = 20_000L

        for (n in durations) {
            val segments = WirdPlannerEngine.generateSchedule(
                totalDays = n,
                startDateEpochDay = baseEpochDay,
                startPage = 1,
                endPage = 604,
                splitMode = SplitMode.PAGES
            )
            assertEquals("Expected $n daily segments", n, segments.size)
            assertEquals("First day must start at page 1 for N=$n", 1, segments.first().startPage)
            assertEquals("Last day must end at page 604 for N=$n", 604, segments.last().endPage)

            val totalPages = segments.sumOf { it.pageCount }
            assertEquals("Total pages must equal 604 for N=$n", 604, totalPages)

            // Contiguity: no gaps, no overlaps
            for (i in 1 until segments.size) {
                assertEquals(
                    "Gap or overlap between day $i and ${i + 1} for N=$n",
                    segments[i - 1].endPage + 1,
                    segments[i].startPage
                )
            }

            val minPages = segments.minOf { it.pageCount }
            val maxPages = segments.maxOf { it.pageCount }
            assertTrue("Max diff must be <= 1 for N=$n (min=$minPages, max=$maxPages)", maxPages - minPages <= 1)
        }
    }

    @Test
    fun equitableDivision_14Days_matchesExactSpecExample() {
        val segments = WirdPlannerEngine.generateSchedule(
            totalDays = 14,
            startDateEpochDay = 20_000L,
            startPage = 1,
            endPage = 604,
            splitMode = SplitMode.PAGES
        )
        assertEquals(14, segments.size)
        assertEquals(1, segments[0].startPage)
        assertEquals(44, segments[0].endPage)
        assertEquals(45, segments[1].startPage)
        assertEquals(87, segments[1].endPage)
        assertEquals(303, segments[7].startPage)
        assertEquals(346, segments[7].endPage)
        assertEquals(562, segments[13].startPage)
        assertEquals(604, segments[13].endPage)
        assertEquals(12, segments.count { it.pageCount == 43 })
        assertEquals(2, segments.count { it.pageCount == 44 })
    }

    @Test
    fun weightBalancedSplit_coversAll604PagesContiguously() {
        val segments = WirdPlannerEngine.generateSchedule(
            totalDays = 30,
            startDateEpochDay = 20_000L,
            startPage = 1,
            endPage = 604,
            splitMode = SplitMode.WEIGHT_AYAH,
            pageWeights = QuranCatalogData.defaultPageWeights()
        )
        assertEquals(30, segments.size)
        assertEquals(1, segments.first().startPage)
        assertEquals(604, segments.last().endPage)
        for (i in 1 until segments.size) {
            assertEquals(segments[i - 1].endPage + 1, segments[i].startPage)
        }
    }

    @Test
    fun recalibrationAndCatchUp_preserveExactRemainingPages() {
        val recalculated = WirdPlannerEngine.recalculateRemaining(
            completedCount = 5,
            nextUnreadPage = 217,
            newRemainingDays = 10,
            startDateEpochDay = 20_010L,
            splitMode = SplitMode.PAGES
        )
        assertEquals(10, recalculated.size)
        assertEquals(6, recalculated.first().dayIndex)
        assertEquals(217, recalculated.first().startPage)
        assertEquals(604, recalculated.last().endPage)
        assertEquals(604 - 217 + 1, recalculated.sumOf { it.pageCount })

        val shifted = WirdPlannerEngine.shiftForCatchUp(recalculated, todayEpochDay = 20_020L)
        assertEquals(20_020L, shifted.first().scheduledDate)
        assertEquals(20_029L, shifted.last().scheduledDate)
        assertEquals(recalculated.map { it.startPage to it.endPage }, shifted.map { it.startPage to it.endPage })
    }

    @Test
    fun arabicNormalizer_stripsTashkeelAndUnifiesVariants() {
        assertEquals(
            "بسم الله الرحمن الرحيم",
            ArabicNormalizer.normalize("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ")
        )
        assertEquals("اهدي", ArabicNormalizer.normalize("أَهْدَى"))
        assertEquals("الصلاه", ArabicNormalizer.normalize("الصَّلَاةَ"))
        assertEquals("١٤", ArabicNormalizer.toArabicDigits(14))
    }

    @Test
    fun quranCatalog_matchesMadinahMushafTotals() {
        assertEquals(114, QuranCatalogData.surahs.size)
        assertEquals(6236, QuranCatalogData.surahs.sumOf { it.ayahCount })
        assertEquals(30, QuranCatalogData.ajzaa.size)
        assertEquals(60, QuranCatalogData.ahzab.size)
        assertEquals(15, QuranCatalogData.sajdas.size)
    }

    @Test
    fun bundledCompleteQuranAsset_hasAll6236Ayahs604PagesAndValidSha256() {
        val assetFile = java.io.File("src/main/assets/quran_uthmani_604.tsv")
        assertTrue("Bundled full Quran TSV asset must exist", assetFile.exists())
        val rawText = assetFile.readText(Charsets.UTF_8)
        val actualSha = com.example.domain.QuranIntegrityVerifier.computeSha256(rawText)
        assertEquals(
            com.example.data.local.QuranAssetStore.VERIFIED_TSV_SHA256,
            actualSha
        )
        val lines = rawText.lineSequence().filter { it.isNotBlank() }.toList()
        assertEquals(6236, lines.size)
        val pages = lines.map { it.split('\t')[3].toInt() }.toSet()
        assertEquals(604, pages.size)
        assertTrue("First line must be Al-Fatiha 1:1 on page 1", lines.first().startsWith("1\t1\t1\t1\t1\t1\t"))
        assertTrue("Last line must be An-Nas 114:6 on page 604", lines.last().startsWith("6236\t114\t6\t604\t30\t240\t"))
    }
}
