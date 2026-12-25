package com.kusamaru.standroid.ui

/** Keep the saved order, append newly selected values in canonical order, and discard stale values. */
internal fun <T> orderSelection(canonical: List<T>, selected: Set<T>, savedOrder: List<T>, limit: Int): List<T> {
    val valid = canonical.filter { it in selected }
    return (savedOrder.filter { it in valid } + valid.filterNot { it in savedOrder }).distinct().take(limit)
}
