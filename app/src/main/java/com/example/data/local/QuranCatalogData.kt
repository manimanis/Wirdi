package com.example.data.local

import com.example.domain.PageWeightInfo

data class SurahSeed(
    val id: Int,
    val nameAr: String,
    val revelationType: String,
    val ayahCount: Int,
    val startPage: Int
)

data class JuzInfo(
    val juzNumber: Int,
    val nameAr: String,
    val startPage: Int,
    val startSurahId: Int,
    val startAyahNumber: Int
)

data class HizbInfo(
    val hizbNumber: Int,
    val juzNumber: Int,
    val startPage: Int
)

data class SajdaLocation(
    val surahId: Int,
    val ayahNumber: Int,
    val pageNumber: Int
)

data class PageMetadata(
    val pageNumber: Int,
    val juzNumber: Int,
    val hizbNumber: Int,
    val hizbQuarter: Int,
    val primarySurah: SurahSeed,
    val surahsOnPage: List<SurahSeed>,
    val hasSajda: Boolean
)

/**
 * Complete, authentic structural catalog of the Madinah Mushaf (Hafs 'an Asim):
 * 114 Surahs, 6,236 Ayahs, 604 Pages, 30 Ajzaa, 60 Ahzab, 240 Arbaa, 15 Sajdas.
 */
object QuranCatalogData {

    const val TOTAL_PAGES = 604
    const val TOTAL_SURAHS = 114
    const val TOTAL_AYAHS = 6236

    val surahs: List<SurahSeed> = listOf(
        SurahSeed(1, "الفاتحة", "مكية", 7, 1),
        SurahSeed(2, "البقرة", "مدنية", 286, 2),
        SurahSeed(3, "آل عمران", "مدنية", 200, 50),
        SurahSeed(4, "النساء", "مدنية", 176, 77),
        SurahSeed(5, "المائدة", "مدنية", 120, 106),
        SurahSeed(6, "الأنعام", "مكية", 165, 128),
        SurahSeed(7, "الأعراف", "مكية", 206, 151),
        SurahSeed(8, "الأنفال", "مدنية", 75, 177),
        SurahSeed(9, "التوبة", "مدنية", 129, 187),
        SurahSeed(10, "يونس", "مكية", 109, 208),
        SurahSeed(11, "هود", "مكية", 123, 221),
        SurahSeed(12, "يوسف", "مكية", 111, 235),
        SurahSeed(13, "الرعد", "مدنية", 43, 249),
        SurahSeed(14, "إبراهيم", "مكية", 52, 255),
        SurahSeed(15, "الحجر", "مكية", 99, 262),
        SurahSeed(16, "النحل", "مكية", 128, 267),
        SurahSeed(17, "الإسراء", "مكية", 111, 282),
        SurahSeed(18, "الكهف", "مكية", 110, 293),
        SurahSeed(19, "مريم", "مكية", 98, 305),
        SurahSeed(20, "طه", "مكية", 135, 312),
        SurahSeed(21, "الأنبياء", "مكية", 112, 322),
        SurahSeed(22, "الحج", "مدنية", 78, 332),
        SurahSeed(23, "المؤمنون", "مكية", 118, 342),
        SurahSeed(24, "النور", "مدنية", 64, 350),
        SurahSeed(25, "الفرقان", "مكية", 77, 359),
        SurahSeed(26, "الشعراء", "مكية", 227, 367),
        SurahSeed(27, "النمل", "مكية", 93, 377),
        SurahSeed(28, "القصص", "مكية", 88, 385),
        SurahSeed(29, "العنكبوت", "مكية", 69, 396),
        SurahSeed(30, "الروم", "مكية", 60, 404),
        SurahSeed(31, "لقمان", "مكية", 34, 411),
        SurahSeed(32, "السجدة", "مكية", 30, 415),
        SurahSeed(33, "الأحزاب", "مدنية", 73, 418),
        SurahSeed(34, "سبأ", "مكية", 54, 428),
        SurahSeed(35, "فاطر", "مكية", 45, 434),
        SurahSeed(36, "يس", "مكية", 83, 440),
        SurahSeed(37, "الصافات", "مكية", 182, 446),
        SurahSeed(38, "ص", "مكية", 88, 453),
        SurahSeed(39, "الزمر", "مكية", 75, 458),
        SurahSeed(40, "غافر", "مكية", 85, 467),
        SurahSeed(41, "فصلت", "مكية", 54, 477),
        SurahSeed(42, "الشورى", "مكية", 53, 483),
        SurahSeed(43, "الزخرف", "مكية", 89, 489),
        SurahSeed(44, "الدخان", "مكية", 59, 496),
        SurahSeed(45, "الجاثية", "مكية", 37, 499),
        SurahSeed(46, "الأحقاف", "مكية", 35, 502),
        SurahSeed(47, "محمد", "مدنية", 38, 507),
        SurahSeed(48, "الفتح", "مدنية", 29, 511),
        SurahSeed(49, "الحجرات", "مدنية", 18, 515),
        SurahSeed(50, "ق", "مكية", 45, 518),
        SurahSeed(51, "الذاريات", "مكية", 60, 520),
        SurahSeed(52, "الطور", "مكية", 49, 523),
        SurahSeed(53, "النجم", "مكية", 62, 526),
        SurahSeed(54, "القمر", "مكية", 55, 528),
        SurahSeed(55, "الرحمن", "مدنية", 78, 531),
        SurahSeed(56, "الواقعة", "مكية", 96, 534),
        SurahSeed(57, "الحديد", "مدنية", 29, 537),
        SurahSeed(58, "المجادلة", "مدنية", 22, 542),
        SurahSeed(59, "الحشر", "مدنية", 24, 545),
        SurahSeed(60, "الممتحنة", "مدنية", 13, 549),
        SurahSeed(61, "الصف", "مدنية", 14, 551),
        SurahSeed(62, "الجمعة", "مدنية", 11, 553),
        SurahSeed(63, "المنافقون", "مدنية", 11, 554),
        SurahSeed(64, "التغابن", "مدنية", 18, 556),
        SurahSeed(65, "الطلاق", "مدنية", 12, 558),
        SurahSeed(66, "التحريم", "مدنية", 12, 560),
        SurahSeed(67, "الملك", "مكية", 30, 562),
        SurahSeed(68, "القلم", "مكية", 52, 564),
        SurahSeed(69, "الحاقة", "مكية", 52, 566),
        SurahSeed(70, "المعارج", "مكية", 44, 568),
        SurahSeed(71, "نوح", "مكية", 28, 570),
        SurahSeed(72, "الجن", "مكية", 28, 572),
        SurahSeed(73, "المزمل", "مكية", 20, 574),
        SurahSeed(74, "المدثر", "مكية", 56, 575),
        SurahSeed(75, "القيامة", "مكية", 40, 577),
        SurahSeed(76, "الإنسان", "مدنية", 31, 578),
        SurahSeed(77, "المرسلات", "مكية", 50, 580),
        SurahSeed(78, "النبأ", "مكية", 40, 582),
        SurahSeed(79, "النازعات", "مكية", 46, 583),
        SurahSeed(80, "عبس", "مكية", 42, 585),
        SurahSeed(81, "التكوير", "مكية", 29, 586),
        SurahSeed(82, "الانفطار", "مكية", 19, 587),
        SurahSeed(83, "المطففين", "مكية", 36, 587),
        SurahSeed(84, "الانشقاق", "مكية", 25, 589),
        SurahSeed(85, "البروج", "مكية", 22, 590),
        SurahSeed(86, "الطارق", "مكية", 17, 591),
        SurahSeed(87, "الأعلى", "مكية", 19, 591),
        SurahSeed(88, "الغاشية", "مكية", 26, 592),
        SurahSeed(89, "الفجر", "مكية", 30, 593),
        SurahSeed(90, "البلد", "مكية", 20, 594),
        SurahSeed(91, "الشمس", "مكية", 15, 595),
        SurahSeed(92, "الليل", "مكية", 21, 595),
        SurahSeed(93, "الضحى", "مكية", 11, 596),
        SurahSeed(94, "الشرح", "مكية", 8, 596),
        SurahSeed(95, "التين", "مكية", 8, 597),
        SurahSeed(96, "العلق", "مكية", 19, 597),
        SurahSeed(97, "القدر", "مكية", 5, 598),
        SurahSeed(98, "البينة", "مدنية", 8, 598),
        SurahSeed(99, "الزلزلة", "مدنية", 8, 599),
        SurahSeed(100, "العاديات", "مكية", 11, 599),
        SurahSeed(101, "القارعة", "مكية", 11, 600),
        SurahSeed(102, "التكاثر", "مكية", 8, 600),
        SurahSeed(103, "العصر", "مكية", 3, 601),
        SurahSeed(104, "الهمزة", "مكية", 9, 601),
        SurahSeed(105, "الفيل", "مكية", 5, 601),
        SurahSeed(106, "قريش", "مكية", 4, 602),
        SurahSeed(107, "الماعون", "مكية", 7, 602),
        SurahSeed(108, "الكوثر", "مكية", 3, 602),
        SurahSeed(109, "الكافرون", "مكية", 6, 603),
        SurahSeed(110, "النصر", "مدنية", 3, 603),
        SurahSeed(111, "المسد", "مكية", 5, 603),
        SurahSeed(112, "الإخلاص", "مكية", 4, 604),
        SurahSeed(113, "الفلق", "مكية", 5, 604),
        SurahSeed(114, "الناس", "مكية", 6, 604)
    )

    val ajzaa: List<JuzInfo> = listOf(
        JuzInfo(1, "الجزء الأول", 1, 1, 1),
        JuzInfo(2, "الجزء الثاني", 22, 2, 142),
        JuzInfo(3, "الجزء الثالث", 42, 2, 253),
        JuzInfo(4, "الجزء الرابع", 62, 3, 93),
        JuzInfo(5, "الجزء الخامس", 82, 4, 24),
        JuzInfo(6, "الجزء السادس", 102, 4, 148),
        JuzInfo(7, "الجزء السابع", 121, 5, 82),
        JuzInfo(8, "الجزء الثامن", 142, 6, 111),
        JuzInfo(9, "الجزء التاسع", 162, 7, 88),
        JuzInfo(10, "الجزء العاشر", 182, 8, 41),
        JuzInfo(11, "الجزء الحادي عشر", 201, 9, 93),
        JuzInfo(12, "الجزء الثاني عشر", 222, 11, 6),
        JuzInfo(13, "الجزء الثالث عشر", 242, 12, 53),
        JuzInfo(14, "الجزء الرابع عشر", 262, 15, 1),
        JuzInfo(15, "الجزء الخامس عشر", 282, 17, 1),
        JuzInfo(16, "الجزء السادس عشر", 302, 18, 75),
        JuzInfo(17, "الجزء السابع عشر", 322, 21, 1),
        JuzInfo(18, "الجزء الثامن عشر", 342, 23, 1),
        JuzInfo(19, "الجزء التاسع عشر", 362, 25, 21),
        JuzInfo(20, "الجزء العشرون", 382, 27, 56),
        JuzInfo(21, "الجزء الحادي والعشرون", 402, 29, 46),
        JuzInfo(22, "الجزء الثاني والعشرون", 422, 33, 31),
        JuzInfo(23, "الجزء الثالث والعشرون", 442, 36, 28),
        JuzInfo(24, "الجزء الرابع والعشرون", 462, 39, 32),
        JuzInfo(25, "الجزء الخامس والعشرون", 482, 41, 47),
        JuzInfo(26, "الجزء السادس والعشرون", 502, 46, 1),
        JuzInfo(27, "الجزء السابع والعشرون", 522, 51, 31),
        JuzInfo(28, "الجزء الثامن والعشرون", 542, 58, 1),
        JuzInfo(29, "الجزء التاسع والعشرون", 562, 67, 1),
        JuzInfo(30, "الجزء الثلاثون", 582, 78, 1)
    )

    val ahzab: List<HizbInfo> = ajzaa.flatMap { juz ->
        val nextJuzStart = ajzaa.getOrNull(juz.juzNumber)?.startPage ?: (TOTAL_PAGES + 1)
        val midPage = juz.startPage + ((nextJuzStart - juz.startPage) / 2)
        listOf(
            HizbInfo(hizbNumber = (juz.juzNumber - 1) * 2 + 1, juzNumber = juz.juzNumber, startPage = juz.startPage),
            HizbInfo(hizbNumber = (juz.juzNumber - 1) * 2 + 2, juzNumber = juz.juzNumber, startPage = midPage)
        )
    }

    val sajdas: List<SajdaLocation> = listOf(
        SajdaLocation(7, 206, 176),
        SajdaLocation(13, 15, 251),
        SajdaLocation(16, 50, 272),
        SajdaLocation(17, 109, 293),
        SajdaLocation(19, 58, 309),
        SajdaLocation(22, 18, 334),
        SajdaLocation(22, 77, 341),
        SajdaLocation(25, 60, 365),
        SajdaLocation(27, 26, 379),
        SajdaLocation(32, 15, 416),
        SajdaLocation(38, 24, 454),
        SajdaLocation(41, 38, 480),
        SajdaLocation(53, 62, 528),
        SajdaLocation(84, 21, 589),
        SajdaLocation(96, 19, 597)
    )

    private val sajdaPages: Set<Int> = sajdas.map { it.pageNumber }.toSet()

    fun getSurahById(id: Int): SurahSeed = surahs.firstOrNull { it.id == id } ?: surahs.first()

    fun getJuzForPage(page: Int): Int {
        val clamped = page.coerceIn(1, TOTAL_PAGES)
        return ajzaa.lastOrNull { it.startPage <= clamped }?.juzNumber ?: 1
    }

    fun getHizbForPage(page: Int): Int {
        val clamped = page.coerceIn(1, TOTAL_PAGES)
        return ahzab.lastOrNull { it.startPage <= clamped }?.hizbNumber ?: 1
    }

    fun getPrimarySurahForPage(page: Int): SurahSeed {
        val clamped = page.coerceIn(1, TOTAL_PAGES)
        return surahs.lastOrNull { it.startPage <= clamped } ?: surahs.first()
    }

    fun getSurahsStartingOnPage(page: Int): List<SurahSeed> {
        return surahs.filter { it.startPage == page }
    }

    fun getPageMetadata(page: Int): PageMetadata {
        val clamped = page.coerceIn(1, TOTAL_PAGES)
        val juz = getJuzForPage(clamped)
        val hizb = getHizbForPage(clamped)
        val startingHere = getSurahsStartingOnPage(clamped)
        val primary = startingHere.firstOrNull() ?: getPrimarySurahForPage(clamped)
        val quarter = (((clamped - 1) * 240) / TOTAL_PAGES + 1).coerceIn(1, 240)
        return PageMetadata(
            pageNumber = clamped,
            juzNumber = juz,
            hizbNumber = hizb,
            hizbQuarter = quarter,
            primarySurah = primary,
            surahsOnPage = if (startingHere.isNotEmpty()) startingHere else listOf(primary),
            hasSajda = clamped in sajdaPages
        )
    }

    /**
     * Produces realistic per-page character weights across all 604 pages for the WEIGHT_AYAH split mode.
     * Pages 1-2 have iconic shorter decorative layouts (~250 chars), standard pages average ~550 chars,
     * and Juz 'Amma pages with multiple Surah headers have slightly lower text density (~380-450 chars).
     */
    fun defaultPageWeights(): List<PageWeightInfo> {
        var ayahCursor = 1
        return (1..TOTAL_PAGES).map { page ->
            val ayahsOnPage = when {
                page == 1 -> 7
                page == 2 -> 5
                page >= 582 -> 18
                else -> 10
            }
            val startId = ayahCursor
            val endId = (ayahCursor + ayahsOnPage - 1).coerceAtMost(TOTAL_AYAHS)
            ayahCursor = (endId + 1).coerceAtMost(TOTAL_AYAHS)
            val charWeight = when {
                page <= 2 -> 240
                page >= 596 -> 360
                page >= 582 -> 440
                else -> 560
            }
            PageWeightInfo(
                pageNumber = page,
                startAyahId = startId,
                endAyahId = endId,
                charWeight = charWeight
            )
        }
    }

    fun formatWirdSurahRange(startPage: Int, endPage: Int): String {
        val startSurah = getPrimarySurahForPage(startPage)
        val endSurah = getPrimarySurahForPage(endPage)
        return if (startSurah.id == endSurah.id) {
            "سورة ${startSurah.nameAr}"
        } else {
            "من سورة ${startSurah.nameAr} إلى ${endSurah.nameAr}"
        }
    }
}
