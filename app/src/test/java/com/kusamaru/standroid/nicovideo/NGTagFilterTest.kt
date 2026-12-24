package com.kusamaru.standroid.nicovideo

import org.junit.Assert.*
import org.junit.Test

class NGTagFilterTest {
    @Test fun orAndConditionsApplyToExactTags() {
        val blocked = setOf("猫", "犬")
        assertTrue(NGTagFilter.isBlocked(setOf("猫"), blocked, false))
        assertFalse(NGTagFilter.isBlocked(setOf("猫"), blocked, true))
        assertTrue(NGTagFilter.isBlocked(setOf("猫", "犬"), blocked, true))
        assertFalse(NGTagFilter.isBlocked(setOf("子猫"), blocked, false))
        assertFalse(NGTagFilter.isBlocked(emptySet(), emptySet(), true))
    }
}
