package com.kusamaru.standroid.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderedSelectionTest {
    @Test fun retainsUserOrderAndAppendsNewlySelectedItems() {
        assertEquals(listOf("history", "video", "likes"), orderSelection(
            listOf("video", "search", "history", "likes"), setOf("video", "history", "likes"),
            listOf("history", "removed", "video", "history"), 4))
    }
    @Test fun respectsSelectionAndLimit() {
        assertEquals(listOf(3, 1), orderSelection(listOf(0, 1, 2, 3), setOf(0, 1, 3), listOf(3, 1), 2))
    }
}
