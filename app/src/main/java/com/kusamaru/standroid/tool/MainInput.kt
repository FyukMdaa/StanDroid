package com.kusamaru.standroid.tool

import java.net.URI

internal sealed class MainInput {
    data class Content(val value: String) : MainInput()
    data class Search(val query: String, val isTag: Boolean) : MainInput()
    object Empty : MainInput()
}

/** Bare content IDs and official links play directly; other text is a video search. */
internal fun parseMainInput(input: String): MainInput {
    val text = input.trim()
    if (text.isEmpty()) return MainInput.Empty
    if (Regex("^(sm|so|lv|co|ch)[0-9]+$", RegexOption.IGNORE_CASE).matches(text)) {
        return MainInput.Content(text.lowercase())
    }
    val uri = try { URI(text) } catch (_: Exception) { null }
    val host = uri?.host?.lowercase()
    if (uri?.scheme?.lowercase() in listOf("https", "http") && host != null &&
        (host == "nico.ms" || host == "nicovideo.jp" || host.endsWith(".nicovideo.jp"))) {
        val id = IDRegex(uri.path ?: "")
        if (id != null) return MainInput.Content(text)
    }
    val isTag = text.startsWith("#") || text.startsWith("＃")
    val query = if (isTag) text.drop(1).trim() else text
    return if (query.isEmpty()) MainInput.Empty else MainInput.Search(query, isTag)
}
