package com.kusamaru.standroid.nicoapi.nicovideo

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MyListV2Test {
    @Test fun ownerItemsKeepDeleteMetadataAndParseIsoOffsets() = runBlocking {
        val json = """{"data":{"mylist":{"items":[{"itemId":123,"addedAt":"2018-07-28T19:14:03+09:00","video":{"id":"sm123","title":"test","registeredAt":"2018-07-14T06:00:00+09:00","duration":30,"thumbnail":{"url":"https://example.com/a"},"count":{"view":3,"comment":2,"mylist":1}}},{"itemId":124,"addedAt":"2018-07-28T19:14:03+09:00","video":null}]}}}"""
        val list = NicoVideoSPMyListAPI().parseOtherUserMyListJSON(json, true, "1234")
        assertEquals(1, list.size)
        assertEquals("sm123", list[0].videoId)
        assertEquals("123", list[0].mylistItemId)
        assertEquals("1234", list[0].mylistId)
        assertTrue(list[0].isMylist)
        assertEquals(1532772843000L, list[0].mylistAddedDate)
        assertFalse(NicoVideoSPMyListAPI().parseOtherUserMyListJSON(json).first().isMylist)
    }
}
