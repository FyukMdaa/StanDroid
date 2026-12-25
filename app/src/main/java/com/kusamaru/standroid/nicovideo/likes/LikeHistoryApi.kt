package com.kusamaru.standroid.nicovideo.likes

import com.kusamaru.standroid.tool.OkHttpClientSingleton
import okhttp3.Request
import org.json.JSONObject
import java.time.OffsetDateTime

internal data class LikeHistoryPage(val entries: List<LikeHistoryEntry>, val hasNext: Boolean, val canGetNext: Boolean)

internal class LikeHistoryApi {
    fun fetch(session: String, page: Int): LikeHistoryPage {
        val request = Request.Builder()
            .url("https://nvapi.nicovideo.jp/v1/users/me/likes?page=$page&pageSize=50")
            .header("Cookie", "user_session=$session")
            .header("x-frontend-id", "6")
            .header("X-Frontend-Version", "0")
            .header("X-Request-With", "https://www.nicovideo.jp")
            .header("Referer", "https://www.nicovideo.jp/my/history/like")
            .header("User-Agent", "Stan-Droid;@kusamaru_jp")
            .build()
        return OkHttpClientSingleton.okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}")
            parseLikeHistory(response.body?.string() ?: throw java.io.IOException("Empty response"))
        }
    }
}

internal fun parseLikeHistory(json: String): LikeHistoryPage {
    val data = JSONObject(json).getJSONObject("data")
    val items = data.getJSONArray("items")
    val entries = mutableListOf<LikeHistoryEntry>()
    for (i in 0 until items.length()) {
        val item = items.optJSONObject(i) ?: continue
        val video = item.optJSONObject("video") ?: continue
        val id = video.optString("id", "").takeUnless { it.isBlank() || it == "null" } ?: continue
        val title = video.optString("title", "").takeUnless { it.isBlank() || it == "null" } ?: id
        val message = if (item.isNull("thanksMessage")) "" else item.optString("thanksMessage", "").takeUnless { it == "null" } ?: ""
        val time = try { OffsetDateTime.parse(item.optString("likedAt")).toInstant().toEpochMilli() } catch (_: Exception) { 0L }
        val thumbnail = video.optJSONObject("thumbnail")
        val thumbnailUrl = listOf("largeUrl", "middleUrl", "url", "shortUrl", "short")
            .mapNotNull { key -> thumbnail?.optString(key, "")?.takeUnless { it.isBlank() || it == "null" } }.firstOrNull().orEmpty()
        val registeredAt = try { OffsetDateTime.parse(video.optString("registeredAt")).toInstant().toEpochMilli() } catch (_: Exception) { 0L }
        val count = video.optJSONObject("count")
        val details = LikeVideoDetails(thumbnailUrl, registeredAt, video.optLong("duration", -1),
            count?.optLong("view", -1) ?: -1, count?.optLong("comment", -1) ?: -1,
            count?.optLong("like", -1) ?: -1, count?.optLong("mylist", -1) ?: -1)
        entries.add(LikeHistoryEntry(id, title, message, time, details))
    }
    val summary = data.getJSONObject("summary")
    return LikeHistoryPage(entries, summary.optBoolean("hasNext", false),
        if (summary.has("canGetNextPage")) summary.optBoolean("canGetNextPage", false) else true)
}
