package com.kusamaru.standroid.nicovideo.fragment

import com.kusamaru.standroid.nicoapi.nicovideo.NicoVideoRankingHTMLV2
import org.junit.Assert.assertEquals
import org.junit.Test

class RankingCategoriesTest {
    @Test fun defaultTabsMatchTheChosenGenresAndApiOrder() {
        assertEquals(listOf("総合", "ゲーム", "ボカロ", "エンタメ"), RankingCategories.defaults.sorted().map { RankingCategories.names[it] })
        assertEquals(NicoVideoRankingHTMLV2.NICOVIDEO_RANKING_GENRE.size, RankingCategories.names.size)
    }
}
