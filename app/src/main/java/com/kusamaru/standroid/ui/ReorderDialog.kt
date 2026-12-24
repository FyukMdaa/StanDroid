package com.kusamaru.standroid.ui

import android.content.Context
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.kusamaru.standroid.R

/** Reorders a short, selected list without requiring drag gestures. */
internal fun showReorderDialog(context: Context, title: String, items: List<Pair<String, String>>, onSave: (List<String>) -> Unit) {
    val ordered = items.toMutableList()
    val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    fun render() {
        rows.removeAllViews()
        ordered.forEachIndexed { index, item ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(TextView(context).apply { text = item.second; setPadding(16, 12, 8, 12) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Button(context).apply {
                text = "↑"; contentDescription = context.getString(R.string.order_move_up, item.second); isEnabled = index > 0
                setOnClickListener { java.util.Collections.swap(ordered, index, index - 1); render() }
            })
            row.addView(Button(context).apply {
                text = "↓"; contentDescription = context.getString(R.string.order_move_down, item.second); isEnabled = index < ordered.lastIndex
                setOnClickListener { java.util.Collections.swap(ordered, index, index + 1); render() }
            })
            rows.addView(row)
        }
    }
    render()
    AlertDialog.Builder(context).setTitle(title).setView(ScrollView(context).apply { addView(rows) })
        .setPositiveButton(android.R.string.ok) { _, _ -> onSave(ordered.map { it.first }) }
        .setNegativeButton(android.R.string.cancel, null).show()
}
