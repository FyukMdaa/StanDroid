package com.kusamaru.standroid.nicovideo.likes

import org.junit.Assert.*
import org.junit.Test

class LikeHistoryApiTest {
    @Test fun parsesMessagesDatesAndServerPagingLimit() {
        val page = parseLikeHistory("""{"data":{"items":[{"likedAt":"2025-02-01T12:00:00+09:00","thanksMessage":"ありがとう","video":{"id":"sm123","title":"動画"}},{"likedAt":"2025-01-01T00:00:00Z","thanksMessage":null,"video":{"id":"sm456","title":"別の動画"}},{"video":null}],"summary":{"hasNext":true,"canGetNextPage":false}}}""")
        assertEquals(2, page.entries.size)
        assertEquals("ありがとう", page.entries[0].message)
        assertEquals(1738378800000L, page.entries[0].likedAt)
        assertEquals("", page.entries[1].message)
        assertTrue(page.hasNext)
        assertFalse(page.canGetNext)
    }
    @Test fun parsesThumbnailCountsAndMissingValues() {
        val page = parseLikeHistory("""{"data":{"items":[{"video":{"id":"sm1","title":"title","registeredAt":"2025-02-01T12:00:00+09:00","duration":30,"thumbnail":{"largeUrl":null,"url":"https://example.com/thumb"},"count":{"view":42,"comment":3,"like":7,"mylist":2}}}],"summary":{"hasNext":false}}}""")
        val details = page.entries.single().details
        assertEquals("https://example.com/thumb", details.thumbnail)
        assertEquals(1738378800000L, details.registeredAt)
        assertEquals(30L, details.duration)
        assertEquals(42L, details.viewCount)
        assertEquals(7L, details.likeCount)
        assertEquals(details, LikeVideoDetails.fromJson(details.toJson()))
        assertEquals(-1L, LikeVideoDetails.fromJson("{}").duration)
    }
    @Test fun sparseMetadataDoesNotErasePreviouslySavedDetails() {
        val old = LikeVideoDetails(thumbnail = "https://example.com/a", duration = 30, viewCount = 50)
        val merged = LikeVideoDetails(viewCount = 60).merge(old)
        assertEquals("https://example.com/a", merged.thumbnail)
        assertEquals(30L, merged.duration)
        assertEquals(60L, merged.viewCount)
    }
    @Test fun allowsPagingWhenOptionalFlagIsAbsent() {
        val page = parseLikeHistory("""{"data":{"items":[],"summary":{"hasNext":true}}}""")
        assertTrue(page.hasNext && page.canGetNext)
    }
}
