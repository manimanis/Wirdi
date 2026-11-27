package com.example.domain

import android.icu.util.IslamicCalendar
import java.util.Calendar
import java.util.TimeZone

/**
 * 100% offline Gregorian & Hijri (Umm al-Qura / Islamic) calendar utilities
 * compatible with Android API 24+ without requiring desugaring or internet access.
 */
object HijriDateFormatter {

    private val ARABIC_DAYS = arrayOf(
        "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    )

    private val GREGORIAN_MONTHS_AR = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    private val HIJRI_MONTHS_AR = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    /** Returns local epoch day (days since 1970-01-01 in local timezone). */
    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return calendarToEpochDay(cal)
    }

    fun calendarToEpochDay(cal: Calendar): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis / 86_400_000L
    }

    fun epochDayToUtcMillis(epochDay: Long): Long = epochDay * 86_400_000L

    fun utcMillisToEpochDay(utcMillis: Long): Long = Math.floorDiv(utcMillis, 86_400_000L)

    fun epochDayToCalendar(epochDay: Long): Calendar {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * 86_400_000L
        }
        return Calendar.getInstance().apply {
            clear()
            set(
                utc.get(Calendar.YEAR),
                utc.get(Calendar.MONTH),
                utc.get(Calendar.DAY_OF_MONTH),
                12, 0, 0
            )
        }
    }

    fun formatGregorianArabic(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        val dayOfWeek = ARABIC_DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val day = ArabicNormalizer.toArabicDigits(cal.get(Calendar.DAY_OF_MONTH))
        val month = GREGORIAN_MONTHS_AR[cal.get(Calendar.MONTH)]
        val year = ArabicNormalizer.toArabicDigits(cal.get(Calendar.YEAR))
        return "$dayOfWeek $day $month $year"
    }

    fun formatShortGregorianArabic(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        val day = ArabicNormalizer.toArabicDigits(cal.get(Calendar.DAY_OF_MONTH))
        val month = GREGORIAN_MONTHS_AR[cal.get(Calendar.MONTH)]
        return "$day $month"
    }

    fun formatHijriArabic(epochDay: Long): String {
        return try {
            val cal = epochDayToCalendar(epochDay)
            val islamic = IslamicCalendar().apply {
                calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                timeInMillis = cal.timeInMillis
            }
            val day = ArabicNormalizer.toArabicDigits(islamic.get(IslamicCalendar.DAY_OF_MONTH))
            val monthIndex = islamic.get(IslamicCalendar.MONTH).coerceIn(0, 11)
            val year = ArabicNormalizer.toArabicDigits(islamic.get(IslamicCalendar.YEAR))
            "$day ${HIJRI_MONTHS_AR[monthIndex]} $year هـ"
        } catch (_: Throwable) {
            formatShortGregorianArabic(epochDay)
        }
    }

    fun formatMonthYearGregorian(year: Int, monthZeroBased: Int): String {
        val m = GREGORIAN_MONTHS_AR[monthZeroBased.coerceIn(0, 11)]
        return "$m ${ArabicNormalizer.toArabicDigits(year)}"
    }

    /** Returns list of epoch days in the specified Gregorian month, plus leading offset (0=Sun..6=Sat). */
    fun getMonthGrid(year: Int, monthZeroBased: Int): Pair<Int, List<Long>> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, 1)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday .. 6 = Saturday
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val startEpoch = calendarToEpochDay(cal)
        val days = (0 until daysInMonth).map { startEpoch + it }
        return firstDayOfWeek to days
    }
}
