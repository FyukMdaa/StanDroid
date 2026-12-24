package com.kusamaru.standroid.nicovideo

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

internal data class TagRule(val text: String, val allow: Boolean, val partial: Boolean) {
    fun matches(tags: Set<String>): Boolean = tags.any { if (partial) it.contains(text) else it == text }
}

internal object TagRules {
    private const val KEY = "nicovideo_tag_rules_json"

    fun load(prefs: SharedPreferences): List<TagRule> {
        val saved = prefs.getString(KEY, null)
        if (saved == null) {
            return (prefs.getString("nicovideo_ng_tags", "") ?: "")
                .split(',', '\n', '、').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                .map { TagRule(it, allow = false, partial = false) }
        }
        return try {
            val array = JSONArray(saved)
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                val text = item.optString("text").trim()
                if (text.isEmpty()) null else TagRule(text, item.optBoolean("allow"), item.optBoolean("partial"))
            }
        } catch (e: org.json.JSONException) {
            emptyList()
        }
    }

    fun save(prefs: SharedPreferences, rules: List<TagRule>) {
        val array = JSONArray()
        rules.forEach { rule -> array.put(JSONObject().put("text", rule.text).put("allow", rule.allow).put("partial", rule.partial)) }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    fun isBlocked(tags: Set<String>, rules: List<TagRule>, requireAll: Boolean): Boolean {
        if (rules.any { it.allow && it.matches(tags) }) return false
        val blocked = rules.filterNot { it.allow }
        return blocked.isNotEmpty() && if (requireAll) blocked.all { it.matches(tags) } else blocked.any { it.matches(tags) }
    }
}
