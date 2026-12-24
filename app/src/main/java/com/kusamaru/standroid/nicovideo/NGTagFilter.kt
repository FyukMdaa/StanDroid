package com.kusamaru.standroid.nicovideo

import android.content.Context
import androidx.preference.PreferenceManager
import com.kusamaru.standroid.nicoapi.nicovideo.NicoVideoHTML
import com.kusamaru.standroid.nicoapi.nicovideo.dataclass.NicoVideoData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Filters only ranking and recommendations. Unknown tags leave the video visible. */
object NGTagFilter {
    suspend fun filter(context: Context, videos: List<NicoVideoData>): List<NicoVideoData> = coroutineScope {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val blocked = (prefs.getString("nicovideo_ng_tags", "") ?: "")
            .split(',', '\n', '、').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (blocked.isEmpty()) return@coroutineScope videos
        val session = prefs.getString("user_session", "") ?: ""
        val semaphore = Semaphore(4)
        videos.map { video ->
            async {
                semaphore.withPermit {
                    try {
                        val api = NicoVideoHTML()
                        val data = api.getWatchData(video.videoId, session).first
                        val tags = data.getJSONObject("tag").getJSONArray("items")
                        (0 until tags.length()).none { tags.getJSONObject(it).getString("name") in blocked }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        true
                    }
                }
            }
        }.awaitAll().let { visible -> videos.filterIndexed { index, _ -> visible[index] } }
    }
}
