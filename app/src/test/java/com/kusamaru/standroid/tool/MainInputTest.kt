package com.kusamaru.standroid.tool

import org.junit.Assert.assertEquals
import org.junit.Test

class MainInputTest {
    @Test fun exactIdsAndOfficialUrlsOpenContent() {
        assertEquals(MainInput.Content("sm42595160"), parseMainInput(" sm42595160 "))
        assertEquals(MainInput.Content("lv12345"), parseMainInput("LV12345"))
        val url = "https://www.nicovideo.jp/watch/sm42595160?from=31"
        assertEquals(MainInput.Content(url), parseMainInput(url))
        assertEquals(MainInput.Content("https://nico.ms/sm9"), parseMainInput("https://nico.ms/sm9"))
    }

    @Test fun keywordsAndTagsSearchWithoutMistakingEmbeddedIdsForLinks() {
        assertEquals(MainInput.Search("VOCALOID 新曲", false), parseMainInput(" VOCALOID 新曲 "))
        assertEquals(MainInput.Search("sm9 解説", false), parseMainInput("sm9 解説"))
        assertEquals(MainInput.Search("猫", true), parseMainInput("# 猫"))
        assertEquals(MainInput.Search("猫", true), parseMainInput("＃猫"))
        assertEquals(MainInput.Search("https://nicovideo.jp.example/watch/sm9", false), parseMainInput("https://nicovideo.jp.example/watch/sm9"))
        assertEquals(MainInput.Empty, parseMainInput("  "))
        assertEquals(MainInput.Empty, parseMainInput("#  "))
    }
}
