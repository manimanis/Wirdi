package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "surahs")
data class SurahEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "name_ar") val nameAr: String,
    @ColumnInfo(name = "revelation_type") val revelationType: String,
    @ColumnInfo(name = "ayah_count") val ayahCount: Int,
    @ColumnInfo(name = "start_page") val startPage: Int
)

@Entity(
    tableName = "ayahs",
    indices = [
        Index(value = ["page_number"]),
        Index(value = ["surah_id", "ayah_number"]),
        Index(value = ["text_normalized"])
    ]
)
data class AyahEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "surah_id") val surahId: Int,
    @ColumnInfo(name = "ayah_number") val ayahNumber: Int,
    @ColumnInfo(name = "text_uthmani") val textUthmani: String,
    @ColumnInfo(name = "text_normalized") val textNormalized: String,
    @ColumnInfo(name = "page_number") val pageNumber: Int,
    @ColumnInfo(name = "juz_number") val juzNumber: Int,
    @ColumnInfo(name = "hizb_quarter") val hizbQuarter: Int,
    @ColumnInfo(name = "char_weight") val charWeight: Int
)

@Fts4(contentEntity = AyahEntity::class)
@Entity(tableName = "ayahs_fts")
data class AyahFtsEntity(
    @ColumnInfo(name = "text_normalized") val textNormalized: String
)

@Entity(
    tableName = "audio_timings",
    indices = [Index(value = ["reciter_id", "surah_id", "ayah_number"])]
)
data class AudioTimingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "reciter_id") val reciterId: String,
    @ColumnInfo(name = "surah_id") val surahId: Int,
    @ColumnInfo(name = "ayah_number") val ayahNumber: Int,
    @ColumnInfo(name = "file_ref") val fileRef: String,
    @ColumnInfo(name = "start_ms") val startMs: Long,
    @ColumnInfo(name = "end_ms") val endMs: Long
)

@Entity(tableName = "khatma_plans")
data class KhatmaPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "total_days") val totalDays: Int,
    @ColumnInfo(name = "split_mode") val splitMode: String, // PAGES | WEIGHT_AYAH
    @ColumnInfo(name = "start_date") val startDate: Long, // epochDay
    @ColumnInfo(name = "start_page") val startPage: Int,
    val status: String, // ACTIVE | COMPLETED | ARCHIVED
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_wirds",
    foreignKeys = [
        ForeignKey(
            entity = KhatmaPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["plan_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["plan_id", "day_index"]), Index(value = ["scheduled_date"])]
)
data class DailyWirdEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "plan_id") val planId: Long,
    @ColumnInfo(name = "day_index") val dayIndex: Int,
    @ColumnInfo(name = "scheduled_date") val scheduledDate: Long, // epochDay
    @ColumnInfo(name = "start_page") val startPage: Int,
    @ColumnInfo(name = "end_page") val endPage: Int,
    @ColumnInfo(name = "start_ayah_id") val startAyahId: Int,
    @ColumnInfo(name = "end_ayah_id") val endAyahId: Int,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["page_number"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "ayah_id") val ayahId: Int?,
    @ColumnInfo(name = "page_number") val pageNumber: Int,
    val label: String,
    val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reading_logs")
data class ReadingLogEntity(
    @PrimaryKey val date: Long, // epochDay
    @ColumnInfo(name = "pages_read") val pagesRead: Int = 0,
    @ColumnInfo(name = "audio_seconds_listened") val audioSecondsListened: Int = 0
)
