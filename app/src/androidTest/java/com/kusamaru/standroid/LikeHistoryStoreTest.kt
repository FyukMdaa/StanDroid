package com.kusamaru.standroid

import androidx.test.InstrumentationRegistry
import androidx.test.runner.AndroidJUnit4
import com.kusamaru.standroid.nicovideo.likes.LikeHistoryEntry
import com.kusamaru.standroid.nicovideo.likes.LikeHistoryStore
import com.kusamaru.standroid.nicovideo.likes.likeHistoryAccount
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LikeHistoryStoreTest {
    @Test fun storesMessagesSeparatelyForAccountsAndUpdatesAnExistingVideo() {
        val app = InstrumentationRegistry.getTargetContext()
        val first = "test-account-a"
        val second = "test-account-b"
        LikeHistoryStore(app).use { store ->
            try {
                store.save(first, LikeHistoryEntry("sm-test", "title", "hello", 1))
                store.save(second, LikeHistoryEntry("sm-test", "other", "separate", 2))
                store.save(first, LikeHistoryEntry("sm-test", "title", "updated", 3))
                store.cacheFetched(first, listOf(LikeHistoryEntry("sm-test", "new title", "", 4)))
                assertEquals("updated", store.list(first).single { it.videoId == "sm-test" }.message)
                assertEquals("new title", store.list(first).single { it.videoId == "sm-test" }.title)
                assertEquals("separate", store.list(second).single { it.videoId == "sm-test" }.message)
                assertEquals("123", likeHistoryAccount("user_session_123_secret"))
            } finally {
                store.remove(first, "sm-test")
                store.remove(second, "sm-test")
            }
        }
    }
}
