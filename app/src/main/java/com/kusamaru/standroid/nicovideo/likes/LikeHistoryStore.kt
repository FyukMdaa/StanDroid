package com.kusamaru.standroid.nicovideo.likes

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal data class LikeHistoryEntry(val videoId: String, val title: String, val message: String, val likedAt: Long)

/** Local history of likes made in this app. No session cookie is stored in the database. */
internal class LikeHistoryStore(context: Context) : SQLiteOpenHelper(context.applicationContext, "like_history.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE likes (account TEXT NOT NULL, video_id TEXT NOT NULL, title TEXT NOT NULL, message TEXT NOT NULL, liked_at INTEGER NOT NULL, PRIMARY KEY (account, video_id))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun save(account: String, entry: LikeHistoryEntry) {
        writableDatabase.insertWithOnConflict("likes", null, ContentValues().apply {
            put("account", account); put("video_id", entry.videoId); put("title", entry.title)
            put("message", entry.message); put("liked_at", entry.likedAt)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    /** Merge fetched entries without discarding a locally captured thank-you message. */
    fun cacheFetched(account: String, entries: List<LikeHistoryEntry>) {
        val database = writableDatabase
        database.beginTransaction()
        try {
            val existing = list(account).associateBy { it.videoId }
            entries.forEach { entry ->
                val old = existing[entry.videoId]
                save(account, entry.copy(
                    message = entry.message.ifBlank { old?.message.orEmpty() },
                    likedAt = entry.likedAt.takeIf { it > 0 } ?: old?.likedAt ?: 0L
                ))
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }
    fun list(account: String): List<LikeHistoryEntry> {
        val result = mutableListOf<LikeHistoryEntry>()
        readableDatabase.query("likes", arrayOf("video_id", "title", "message", "liked_at"), "account = ?", arrayOf(account), null, null, "liked_at DESC").use { cursor ->
            while (cursor.moveToNext()) result.add(LikeHistoryEntry(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3)))
        }
        return result
    }
    fun remove(account: String, videoId: String) {
        writableDatabase.delete("likes", "account = ? AND video_id = ?", arrayOf(account, videoId))
    }
}

internal fun likeHistoryAccount(session: String): String =
    Regex("^user_session_(\\d+)_").find(session)?.groupValues?.get(1) ?: "local"
