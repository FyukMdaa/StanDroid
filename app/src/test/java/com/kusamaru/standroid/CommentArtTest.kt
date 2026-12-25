package com.kusamaru.standroid

import com.kusamaru.standroid.nicoapi.nicovideo.NicoVideoHTML
import org.junit.Assert.*
import org.junit.Test

class CommentArtTest {
    @Test fun timedLayersAreVisibleForTheirOwnDurationAndSeekPosition() {
        val duration = CommentArt.durationMs("small ue gothic ca full #00DFFF @4.57", 3000)
        assertEquals(4570L, duration)
        assertFalse(CommentArt.activeAt(28109, 28110, duration))
        assertTrue(CommentArt.activeAt(31000, 28110, duration))
        assertFalse(CommentArt.activeAt(32680, 28110, duration))
        assertEquals(100L, CommentArt.durationMs("ca @0.1", 3000))
        assertEquals(3000L, CommentArt.durationMs("ca @invalid", 3000))
    }

    @Test fun preservesEmptyLinesAndSpacingWithoutConfusingOrdinaryComments() {
        val body = "　 A\n\n　B\n"
        assertTrue(CommentArt.isArt(body, "small ue"))
        assertTrue(CommentArt.isArt("single", "ue ca"))
        assertFalse(CommentArt.isArt("single", "ue casino"))
        assertEquals(listOf("　 A", "", "　B", ""), CommentArt.lines(body))
    }

    @Test fun simultaneousLayersRetainTheirCommentNumbersAndForks() {
        val source = NvCommentJSONParse("id", 31, 28110, "a\nb", arrayListOf("ue", "ca", "@4.57"), "user", false, 0,
            "2023-08-09T04:08:00+09:00", null, 0, null, "", false, null)
        val mapped = source.toCommentJSONParse("sm123", NicoVideoHTML.CommentForkType.OWNER)!!
        assertEquals("31", mapped.commentNo)
        assertEquals("a\nb", mapped.comment)
        assertEquals("2811", mapped.vpos)
        assertNotEquals(CommentArt.key(1, "31", "u", "1", "2811", "a"), CommentArt.key(1, "32", "u", "1", "2811", "b"))
        assertNotEquals(CommentArt.key(1, "31", "u", "1", "2811", "a"), CommentArt.key(0, "31", "u", "1", "2811", "a"))
    }
}
