package com.kusamaru.standroid.nicovideo

import android.content.Context
import android.os.SystemClock
import androidx.preference.PreferenceManager
import com.kusamaru.standroid.nicoapi.nicovideo.NicoVideoHTML
import com.kusamaru.standroid.nicoapi.nicovideo.NicoVideoWatchResponse
import com.kusamaru.standroid.nicoapi.nicovideo.dataclass.NicoVideoData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Only ranking and recommendations are filtered; unknown tags remain visible. */
object NGTagFilter {
    private const val CACHE_MS = 15 * 60 * 1000L
    private data class Entry(val tags: Set<String>, val time: Long)
    private val cache = object : LinkedHashMap<String, Entry>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean = size > 500
    }
    private val semaphore = Semaphore(8)

    internal fun isBlocked(tags: Set<String>, blocked: Set<String>, requireAll: Boolean): Boolean =
        blocked.isNotEmpty() && if (requireAll) blocked.all { it in tags } else blocked.any { it in tags }

    suspend fun filter(context: Context, videos: List<NicoVideoData>, onUpdate: ((List<NicoVideoData>) -> Unit)? = null): List<NicoVideoData> = coroutineScope {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val blocked = (prefs.getString("nicovideo_ng_tags", "") ?: "")
            .split(',', '\n', '、').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (blocked.isEmpty()) return@coroutineScope videos
        val requireAll = prefs.getString("nicovideo_ng_tags_mode", "or") == "and"
        val session = prefs.getString("user_session", "") ?: ""
        val visible = BooleanArray(videos.size)
        val mutex = kotlinx.coroutines.sync.Mutex()
        val api = NicoVideoHTML()
        videos.mapIndexed { index, video ->
            async {
                val tags = cachedTags(video.videoId) ?: semaphore.withPermit {
                    cachedTags(video.videoId) ?: try {
                        val found = withContext(Dispatchers.IO) {
                            api.getJSON(video.videoId, session).use { response ->
                                check(response.isSuccessful)
                                val raw = NicoVideoWatchResponse.unwrap(response.body?.string())
                                val v4 = NicoVideoWatchResponse.v4Data(raw)
                                val array = if (v4 != null) v4.getJSONObject("tags").getJSONArray("items") else raw.getJSONObject("tag").getJSONArray("items")
                                (0 until array.length()).map { array.getJSONObject(it).getString("name") }.toSet()
                            }
                        }
                        synchronized(cache) { cache[video.videoId] = Entry(found, SystemClock.elapsedRealtime()) }
                        found
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                }
                mutex.lock()
                try {
                    visible[index] = tags == null || !isBlocked(tags, blocked, requireAll)
                    onUpdate?.invoke(videos.filterIndexed { i, _ -> visible[i] })
                } finally {
                    mutex.unlock()
                }
            }
        }.awaitAll()
        videos.filterIndexed { index, _ -> visible[index] }
    }

    private fun cachedTags(videoId: String): Set<String>? = synchronized(cache) {
        cache[videoId]?.takeIf { SystemClock.elapsedRealtime() - it.time < CACHE_MS }?.tags
    }
}
