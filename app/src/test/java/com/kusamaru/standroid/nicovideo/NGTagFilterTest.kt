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
    @Test fun exceptionsTakePriorityAndEachRuleHasItsOwnMatchMode() {
        val rules = listOf(TagRule("ガニ", false, true), TagRule("限定", false, false), TagRule("安全", true, false))
        assertTrue(TagRules.isBlocked(setOf("タラバガニ"), rules, false))
        assertFalse(TagRules.isBlocked(setOf("タラバガニ", "安全"), rules, false))
        assertFalse(TagRules.isBlocked(setOf("タラバガニ"), rules, true))
        assertTrue(TagRules.isBlocked(setOf("毛ガニ", "限定"), rules, true))
        assertFalse(TagRules.isBlocked(setOf("毛ガニ", "安全版"), rules, true))
        assertFalse(TagRules.isBlocked(setOf("何でも"), listOf(TagRule("何", true, true)), false))
    }
}
