package com.kusamaru.standroid.nicovideo.likes

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject

internal data class LikeVideoDetails(
    val thumbnail: String = "", val registeredAt: Long = 0, val duration: Long = -1,
    val viewCount: Long = -1, val commentCount: Long = -1, val likeCount: Long = -1, val mylistCount: Long = -1
) {
    fun merge(old: LikeVideoDetails) = LikeVideoDetails(
        thumbnail.ifBlank { old.thumbnail }, registeredAt.takeIf { it > 0 } ?: old.registeredAt,
        duration.takeIf { it >= 0 } ?: old.duration, viewCount.takeIf { it >= 0 } ?: old.viewCount,
        commentCount.takeIf { it >= 0 } ?: old.commentCount, likeCount.takeIf { it >= 0 } ?: old.likeCount,
        mylistCount.takeIf { it >= 0 } ?: old.mylistCount
    )
    fun toJson() = JSONObject().apply {
        put("thumbnail", thumbnail); put("registeredAt", registeredAt); put("duration", duration)
        put("view", viewCount); put("comment", commentCount); put("like", likeCount); put("mylist", mylistCount)
    }.toString()
    companion object {
        fun fromJson(text: String): LikeVideoDetails = try {
            val json = JSONObject(text)
            LikeVideoDetails(json.optString("thumbnail", ""), json.optLong("registeredAt", 0), json.optLong("duration", -1),
                json.optLong("view", -1), json.optLong("comment", -1), json.optLong("like", -1), json.optLong("mylist", -1))
        } catch (_: Exception) { LikeVideoDetails() }
    }
}
internal data class LikeHistoryEntry(val videoId: String, val title: String, val message: String, val likedAt: Long, val details: LikeVideoDetails = LikeVideoDetails())

/** Local account-scoped history; never stores a session cookie. */
internal class LikeHistoryStore(context: Context) : SQLiteOpenHelper(context.applicationContext, "like_history.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE likes (account TEXT NOT NULL, video_id TEXT NOT NULL, title TEXT NOT NULL, message TEXT NOT NULL, liked_at INTEGER NOT NULL, details TEXT NOT NULL DEFAULT '{}', PRIMARY KEY (account, video_id))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE likes ADD COLUMN details TEXT NOT NULL DEFAULT '{}'")
    }
    private fun write(account: String, entry: LikeHistoryEntry) {
        writableDatabase.insertWithOnConflict("likes", null, ContentValues().apply {
            put("account", account); put("video_id", entry.videoId); put("title", entry.title)
            put("message", entry.message); put("liked_at", entry.likedAt); put("details", entry.details.toJson())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun save(account: String, entry: LikeHistoryEntry) = cacheFetched(account, listOf(entry))
    fun cacheFetched(account: String, entries: List<LikeHistoryEntry>) {
        val database = writableDatabase
        database.beginTransaction()
        try {
            val existing = list(account).associateBy { it.videoId }.toMutableMap()
            entries.forEach { entry ->
                val old = existing[entry.videoId]
                val merged = entry.copy(
                    title = entry.title.takeUnless { it.isBlank() || it == entry.videoId } ?: old?.title ?: entry.videoId,
                    message = entry.message.ifBlank { old?.message.orEmpty() },
                    likedAt = entry.likedAt.takeIf { it > 0 } ?: old?.likedAt ?: 0L,
                    details = entry.details.merge(old?.details ?: LikeVideoDetails())
                )
                write(account, merged)
                existing[entry.videoId] = merged
            }
            database.setTransactionSuccessful()
        } finally { database.endTransaction() }
    }
    fun list(account: String): List<LikeHistoryEntry> {
        val result = mutableListOf<LikeHistoryEntry>()
        readableDatabase.query("likes", arrayOf("video_id", "title", "message", "liked_at", "details"), "account = ?", arrayOf(account), null, null, "liked_at DESC").use { cursor ->
            while (cursor.moveToNext()) result.add(LikeHistoryEntry(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3), LikeVideoDetails.fromJson(cursor.getString(4))))
        }
        return result
    }
    fun remove(account: String, videoId: String) { writableDatabase.delete("likes", "account = ? AND video_id = ?", arrayOf(account, videoId)) }
}

internal fun likeHistoryAccount(session: String): String = Regex("^user_session_(\\d+)_").find(session)?.groupValues?.get(1) ?: "local"
