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
    @Test fun allowsPagingWhenOptionalFlagIsAbsent() {
        val page = parseLikeHistory("""{"data":{"items":[],"summary":{"hasNext":true}}}""")
        assertTrue(page.hasNext && page.canGetNext)
    }
}
