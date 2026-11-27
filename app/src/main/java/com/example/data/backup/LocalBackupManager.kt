package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.BookmarkEntity
import com.example.data.local.DailyWirdEntity
import com.example.data.local.KhatmaPlanEntity
import com.example.data.local.ReadingLogEntity
import com.example.data.local.WirdiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 100% offline local JSON backup and restore manager using Android SAF (ContentResolver).
 * Exports and restores Khatma plans, daily Wirds, bookmarks/notes, and reading logs.
 */
class LocalBackupManager(
    private val context: Context,
    private val database: WirdiDatabase
) {

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val plans = database.khatmaDao().getAllPlans()
            val wirds = database.khatmaDao().getAllWirds()
            val bookmarks = database.bookmarkDao().getAllBookmarks()
            val logs = database.readingLogDao().getAllLogs()

            val root = JSONObject().apply {
                put("app", "wirdi")
                put("version", 1)
                put("exported_at", System.currentTimeMillis())

                put("khatma_plans", JSONArray().apply {
                    plans.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("title", p.title)
                            put("total_days", p.totalDays)
                            put("split_mode", p.splitMode)
                            put("start_date", p.startDate)
                            put("start_page", p.startPage)
                            put("status", p.status)
                            put("created_at", p.createdAt)
                        })
                    }
                })

                put("daily_wirds", JSONArray().apply {
                    wirds.forEach { w ->
                        put(JSONObject().apply {
                            put("plan_id", w.planId)
                            put("day_index", w.dayIndex)
                            put("scheduled_date", w.scheduledDate)
                            put("start_page", w.startPage)
                            put("end_page", w.endPage)
                            put("start_ayah_id", w.startAyahId)
                            put("end_ayah_id", w.endAyahId)
                            put("is_completed", w.isCompleted)
                            if (w.completedAt != null) put("completed_at", w.completedAt)
                        })
                    }
                })

                put("bookmarks", JSONArray().apply {
                    bookmarks.forEach { b ->
                        put(JSONObject().apply {
                            if (b.ayahId != null) put("ayah_id", b.ayahId)
                            put("page_number", b.pageNumber)
                            put("label", b.label)
                            put("note", b.note)
                            put("created_at", b.createdAt)
                        })
                    }
                })

                put("reading_logs", JSONArray().apply {
                    logs.forEach { l ->
                        put(JSONObject().apply {
                            put("date", l.date)
                            put("pages_read", l.pagesRead)
                            put("audio_seconds_listened", l.audioSecondsListened)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("تعذر فتح الملف للكتابة.")

            plans.size + bookmarks.size + logs.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("تعذر قراءة ملف النسخة الاحتياطية.")

            val root = JSONObject(content)
            require(root.optString("app") == "wirdi") { "صيغة ملف النسخة الاحتياطية غير صالحة." }

            val plansJson = root.optJSONArray("khatma_plans") ?: JSONArray()
            val wirdsJson = root.optJSONArray("daily_wirds") ?: JSONArray()
            val bookmarksJson = root.optJSONArray("bookmarks") ?: JSONArray()
            val logsJson = root.optJSONArray("reading_logs") ?: JSONArray()

            database.khatmaDao().clearAllPlans()
            database.bookmarkDao().clearBookmarks()
            database.readingLogDao().clearLogs()

            val oldToNewPlanIds = mutableMapOf<Long, Long>()
            for (i in 0 until plansJson.length()) {
                val obj = plansJson.getJSONObject(i)
                val oldId = obj.getLong("id")
                val newId = database.khatmaDao().insertPlan(
                    KhatmaPlanEntity(
                        title = obj.optString("title", "ختمة القرآن الكريم"),
                        totalDays = obj.getInt("total_days"),
                        splitMode = obj.optString("split_mode", "PAGES"),
                        startDate = obj.getLong("start_date"),
                        startPage = obj.optInt("start_page", 1),
                        status = obj.optString("status", "ACTIVE"),
                        createdAt = obj.optLong("created_at", System.currentTimeMillis())
                    )
                )
                oldToNewPlanIds[oldId] = newId
            }

            val restoredWirds = mutableListOf<DailyWirdEntity>()
            for (i in 0 until wirdsJson.length()) {
                val obj = wirdsJson.getJSONObject(i)
                val mappedPlanId = oldToNewPlanIds[obj.getLong("plan_id")] ?: continue
                restoredWirds.add(
                    DailyWirdEntity(
                        planId = mappedPlanId,
                        dayIndex = obj.getInt("day_index"),
                        scheduledDate = obj.getLong("scheduled_date"),
                        startPage = obj.getInt("start_page"),
                        endPage = obj.getInt("end_page"),
                        startAyahId = obj.optInt("start_ayah_id", 1),
                        endAyahId = obj.optInt("end_ayah_id", 1),
                        isCompleted = obj.optBoolean("is_completed", false),
                        completedAt = if (obj.has("completed_at")) obj.getLong("completed_at") else null
                    )
                )
            }
            if (restoredWirds.isNotEmpty()) {
                database.khatmaDao().insertWirds(restoredWirds)
            }

            for (i in 0 until bookmarksJson.length()) {
                val obj = bookmarksJson.getJSONObject(i)
                database.bookmarkDao().insertBookmark(
                    BookmarkEntity(
                        ayahId = if (obj.has("ayah_id")) obj.getInt("ayah_id") else null,
                        pageNumber = obj.getInt("page_number").coerceIn(1, 604),
                        label = obj.optString("label", "علامة مرجعية"),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("created_at", System.currentTimeMillis())
                    )
                )
            }

            for (i in 0 until logsJson.length()) {
                val obj = logsJson.getJSONObject(i)
                database.readingLogDao().upsertLog(
                    ReadingLogEntity(
                        date = obj.getLong("date"),
                        pagesRead = obj.optInt("pages_read", 0),
                        audioSecondsListened = obj.optInt("audio_seconds_listened", 0)
                    )
                )
            }

            "تمت استعادة ${plansJson.length()} ختمة و${bookmarksJson.length()} علامة مرجعية بنجاح."
        }
    }
}
