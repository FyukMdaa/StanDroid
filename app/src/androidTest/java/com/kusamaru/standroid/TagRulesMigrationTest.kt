package com.kusamaru.standroid

import androidx.test.InstrumentationRegistry
import androidx.test.runner.AndroidJUnit4
import com.kusamaru.standroid.nicovideo.TagRule
import com.kusamaru.standroid.nicovideo.TagRules
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TagRulesMigrationTest {
    @Test fun legacyRulesRemainUntilEditedAndEmptyListStaysEmpty() {
        val prefs = InstrumentationRegistry.getTargetContext().getSharedPreferences("tag_rules_migration_test", 0)
        try {
            prefs.edit().clear().putString("nicovideo_ng_tags", "猫, 犬、猫").commit()
            assertEquals(listOf(TagRule("猫", false, false), TagRule("犬", false, false)), TagRules.load(prefs))
            TagRules.save(prefs, listOf(TagRule("ガニ", false, true), TagRule("例外", true, false)))
            assertEquals(listOf(TagRule("ガニ", false, true), TagRule("例外", true, false)), TagRules.load(prefs))
            TagRules.save(prefs, emptyList())
            assertEquals(emptyList<TagRule>(), TagRules.load(prefs))
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
