package com.example.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class SplitMode(val dbValue: String, val labelAr: String, val descAr: String) {
    PAGES(
        dbValue = "PAGES",
        labelAr = "تقسيم متوازن بالصفحات",
        descAr = "توزيع عادل للصفحات بفارق لا يتجاوز صفحة واحدة بين أي يومين"
    ),
    WEIGHT_AYAH(
        dbValue = "WEIGHT_AYAH",
        labelAr = "تقسيم حسب حجم النص وعدم قطع الآية",
        descAr = "موازنة الورد حسب كثافة النص والكلمات مع الوقوف عند نهاية آية كاملة"
    );

    companion object {
        fun fromDb(value: String): SplitMode = entries.firstOrNull { it.dbValue == value } ?: PAGES
    }
}

data class WirdSegment(
    val dayIndex: Int,
    val scheduledDate: Long,
    val startPage: Int,
    val endPage: Int,
    val startAyahId: Int,
    val endAyahId: Int
) {
    val pageCount: Int get() = (endPage - startPage + 1).coerceAtLeast(0)
}

data class PlanPreview(
    val totalPages: Int,
    val totalDays: Int,
    val basePagesPerDay: Int,
    val extraPagesDays: Int,
    val regularPagesDays: Int,
    val estimatedMinutesPerDay: Int
) {
    fun summaryArabic(): String {
        val avgRounded = (totalPages.toDouble() / totalDays).roundToInt().coerceAtLeast(1)
        return "${ArabicNormalizer.toArabicDigits(avgRounded)} صفحة يومياً تقريباً — حوالي ${
            ArabicNormalizer.toArabicDigits(estimatedMinutesPerDay)
        } دقيقة"
    }

    fun distributionDetailArabic(): String {
        return if (extraPagesDays == 0) {
            "كل يوم ${ArabicNormalizer.toArabicDigits(basePagesPerDay)} صفحة بالتساوي"
        } else {
            "${ArabicNormalizer.toArabicDigits(regularPagesDays)} يوماً بـ ${
                ArabicNormalizer.toArabicDigits(basePagesPerDay)
            } صفحة، و${ArabicNormalizer.toArabicDigits(extraPagesDays)} يوماً بـ ${
                ArabicNormalizer.toArabicDigits(basePagesPerDay + 1)
            } صفحة"
        }
    }
}

data class PageWeightInfo(
    val pageNumber: Int,
    val startAyahId: Int,
    val endAyahId: Int,
    val charWeight: Int
)

/**
 * Core equitable Quran division engine (Mushaf of Madinah: 604 pages, 6,236 ayahs).
 *
 * Guarantees for PAGES mode (Bresenham distribution):
 * - Exact sum of daily pages == remaining pages (604 from page 1)
 * - No gaps and no overlaps across all N days (N in 3..365)
 * - Maximum difference between any two days is at most 1 page
 */
object WirdPlannerEngine {

    const val TOTAL_MUSHAF_PAGES = 604
    const val MIN_DAYS = 3
    const val MAX_DAYS = 365
    private const val MINUTES_PER_PAGE = 1.05 // ~45 min for 43 pages

    fun previewPlan(
        totalDays: Int,
        startPage: Int = 1,
        endPage: Int = TOTAL_MUSHAF_PAGES
    ): PlanPreview {
        val clampedStart = startPage.coerceIn(1, TOTAL_MUSHAF_PAGES)
        val clampedEnd = endPage.coerceIn(clampedStart, TOTAL_MUSHAF_PAGES)
        val totalPages = clampedEnd - clampedStart + 1
        val effectiveDays = totalDays.coerceIn(MIN_DAYS, MAX_DAYS).coerceAtMost(totalPages)
        val q = totalPages / effectiveDays
        val r = totalPages % effectiveDays
        val avgPages = totalPages.toDouble() / effectiveDays
        val estMinutes = max(2, (avgPages * MINUTES_PER_PAGE).roundToInt())
        return PlanPreview(
            totalPages = totalPages,
            totalDays = effectiveDays,
            basePagesPerDay = q,
            extraPagesDays = r,
            regularPagesDays = effectiveDays - r,
            estimatedMinutesPerDay = estMinutes
        )
    }

    /**
     * Generates equitable daily Wird segments using either:
     * - [SplitMode.PAGES]: Bresenham uniform distribution of the remainder r across N days.
     * - [SplitMode.WEIGHT_AYAH]: Cumulative character-weight balanced distribution aligned to exact ayah ends.
     */
    fun generateSchedule(
        totalDays: Int,
        startDateEpochDay: Long,
        startPage: Int = 1,
        endPage: Int = TOTAL_MUSHAF_PAGES,
        splitMode: SplitMode = SplitMode.PAGES,
        pageWeights: List<PageWeightInfo> = emptyList(),
        dayIndexOffset: Int = 1
    ): List<WirdSegment> {
        val clampedStart = startPage.coerceIn(1, TOTAL_MUSHAF_PAGES)
        val clampedEnd = endPage.coerceIn(clampedStart, TOTAL_MUSHAF_PAGES)
        val totalPages = clampedEnd - clampedStart + 1
        if (totalPages <= 0) return emptyList()

        val effectiveDays = totalDays.coerceIn(1, MAX_DAYS).coerceAtMost(totalPages)

        return when (splitMode) {
            SplitMode.PAGES -> generateBresenhamPageSchedule(
                effectiveDays = effectiveDays,
                startDateEpochDay = startDateEpochDay,
                startPage = clampedStart,
                totalPages = totalPages,
                pageWeights = pageWeights,
                dayIndexOffset = dayIndexOffset
            )
            SplitMode.WEIGHT_AYAH -> {
                if (pageWeights.isEmpty()) {
                    generateBresenhamPageSchedule(
                        effectiveDays, startDateEpochDay, clampedStart, totalPages, pageWeights, dayIndexOffset
                    )
                } else {
                    generateWeightBalancedSchedule(
                        effectiveDays = effectiveDays,
                        startDateEpochDay = startDateEpochDay,
                        startPage = clampedStart,
                        endPage = clampedEnd,
                        pageWeights = pageWeights,
                        dayIndexOffset = dayIndexOffset
                    )
                }
            }
        }
    }

    /**
     * Bresenham-style uniform remainder distribution:
     * For T=604, N=14 -> q=43, r=2:
     * Extra pages are distributed uniformly across the N days (e.g. Day 1 and Day 8 get 44, others get 43).
     * Sum == T, contiguous [startPage..endPage], max(pages) - min(pages) <= 1.
     */
    private fun generateBresenhamPageSchedule(
        effectiveDays: Int,
        startDateEpochDay: Long,
        startPage: Int,
        totalPages: Int,
        pageWeights: List<PageWeightInfo>,
        dayIndexOffset: Int
    ): List<WirdSegment> {
        val weightByPage = pageWeights.associateBy { it.pageNumber }
        val q = totalPages / effectiveDays
        val r = totalPages % effectiveDays
        val segments = ArrayList<WirdSegment>(effectiveDays)

        var currentPage = startPage
        for (i in 0 until effectiveDays) {
            val prevExtra = if (i == 0 || r == 0) 0 else (i * r + effectiveDays - 1) / effectiveDays
            val nextExtra = if (r == 0) 0 else ((i + 1) * r + effectiveDays - 1) / effectiveDays
            val count = q + (nextExtra - prevExtra)
            val segStart = currentPage
            val segEnd = currentPage + count - 1
            currentPage = segEnd + 1

            val startAyah = weightByPage[segStart]?.startAyahId ?: ((segStart - 1) * 10 + 1)
            val endAyah = weightByPage[segEnd]?.endAyahId ?: (segEnd * 10)

            segments.add(
                WirdSegment(
                    dayIndex = dayIndexOffset + i,
                    scheduledDate = startDateEpochDay + i,
                    startPage = segStart,
                    endPage = segEnd,
                    startAyahId = startAyah,
                    endAyahId = endAyah
                )
            )
        }
        return segments
    }

    /**
     * Balances daily reading volume by cumulative character/word weight while respecting
     * page & exact ayah boundaries (never cutting a verse across two Wirds).
     */
    private fun generateWeightBalancedSchedule(
        effectiveDays: Int,
        startDateEpochDay: Long,
        startPage: Int,
        endPage: Int,
        pageWeights: List<PageWeightInfo>,
        dayIndexOffset: Int
    ): List<WirdSegment> {
        val slice = pageWeights
            .filter { it.pageNumber in startPage..endPage }
            .sortedBy { it.pageNumber }
        if (slice.size < effectiveDays) {
            return generateBresenhamPageSchedule(
                effectiveDays, startDateEpochDay, startPage, endPage - startPage + 1, pageWeights, dayIndexOffset
            )
        }

        val totalWeight = slice.sumOf { it.charWeight.toLong() }.coerceAtLeast(1L)
        val segments = ArrayList<WirdSegment>(effectiveDays)
        var cursorIdx = 0
        var cumulativeWeight = 0L

        for (day in 0 until effectiveDays) {
            val remainingDays = effectiveDays - day
            val maxAllowedEndIdx = slice.size - remainingDays
            if (day == effectiveDays - 1) {
                val segStart = slice[cursorIdx]
                val segEnd = slice.last()
                segments.add(
                    WirdSegment(
                        dayIndex = dayIndexOffset + day,
                        scheduledDate = startDateEpochDay + day,
                        startPage = segStart.pageNumber,
                        endPage = segEnd.pageNumber,
                        startAyahId = segStart.startAyahId,
                        endAyahId = segEnd.endAyahId
                    )
                )
            } else {
                val targetCumulative = ((day + 1).toDouble() * totalWeight) / effectiveDays
                var endIdx = cursorIdx
                var running = cumulativeWeight + slice[cursorIdx].charWeight
                while (endIdx < maxAllowedEndIdx) {
                    val nextWeight = running + slice[endIdx + 1].charWeight
                    val diffCurrent = kotlin.math.abs(targetCumulative - running)
                    val diffNext = kotlin.math.abs(targetCumulative - nextWeight)
                    if (diffNext < diffCurrent) {
                        endIdx++
                        running = nextWeight
                    } else {
                        break
                    }
                }
                val segStart = slice[cursorIdx]
                val segEnd = slice[endIdx]
                segments.add(
                    WirdSegment(
                        dayIndex = dayIndexOffset + day,
                        scheduledDate = startDateEpochDay + day,
                        startPage = segStart.pageNumber,
                        endPage = segEnd.pageNumber,
                        startAyahId = segStart.startAyahId,
                        endAyahId = segEnd.endAyahId
                    )
                )
                cumulativeWeight = running
                cursorIdx = endIdx + 1
            }
        }
        return segments
    }

    /**
     * Recalculates remaining uncompleted pages when the user either:
     * 1) Changes total duration mid-Khatma, or
     * 2) Chooses "إعادة التوزيع" (Redistribute missed + remaining pages over remaining days).
     */
    fun recalculateRemaining(
        completedCount: Int,
        nextUnreadPage: Int,
        newRemainingDays: Int,
        startDateEpochDay: Long,
        splitMode: SplitMode,
        pageWeights: List<PageWeightInfo> = emptyList()
    ): List<WirdSegment> {
        if (nextUnreadPage > TOTAL_MUSHAF_PAGES) return emptyList()
        val remainingPages = TOTAL_MUSHAF_PAGES - nextUnreadPage + 1
        val safeDays = newRemainingDays.coerceIn(1, MAX_DAYS).coerceAtMost(remainingPages)
        return generateSchedule(
            totalDays = safeDays,
            startDateEpochDay = startDateEpochDay,
            startPage = nextUnreadPage,
            endPage = TOTAL_MUSHAF_PAGES,
            splitMode = splitMode,
            pageWeights = pageWeights,
            dayIndexOffset = completedCount + 1
        )
    }

    /**
     * Catch-up strategy ("قضاء الورد"): keeps the exact same page boundaries of all uncompleted
     * Wirds, shifting their scheduled dates so the first missed Wird becomes Today and subsequent
     * Wirds follow sequentially day by day.
     */
    fun shiftForCatchUp(
        uncompletedSegments: List<WirdSegment>,
        todayEpochDay: Long
    ): List<WirdSegment> {
        return uncompletedSegments
            .sortedBy { it.dayIndex }
            .mapIndexed { idx, seg ->
                seg.copy(scheduledDate = todayEpochDay + idx)
            }
    }

    fun estimateMinutesForPages(pages: Int): Int {
        if (pages <= 0) return 0
        return ceil(pages * MINUTES_PER_PAGE).toInt()
    }
}
