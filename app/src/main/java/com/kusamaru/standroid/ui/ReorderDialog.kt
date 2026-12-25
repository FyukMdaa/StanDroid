package com.kusamaru.standroid.ui

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kusamaru.standroid.R
import java.util.Collections

/** Select and order items in one list; unchecked items are omitted on save. */
internal fun showOrderedSelectionDialog(
    context: Context,
    title: String,
    items: List<Pair<String, String>>,
    selected: Set<String>,
    maxSelection: Int,
    invalidMessage: Int,
    onSave: (List<String>) -> Unit
) {
    val ordered = items.toMutableList()
    val checked = selected.toMutableSet()
    val density = context.resources.displayMetrics.density
    fun dp(value: Int) = (value * density).toInt()
    val list = RecyclerView(context).apply { layoutManager = LinearLayoutManager(context) }
    lateinit var dragHelper: ItemTouchHelper

    class RowHolder(val row: LinearLayout, val handle: TextView, val check: CheckBox, val up: TextView, val down: TextView) : RecyclerView.ViewHolder(row)
    val adapter = object : RecyclerView.Adapter<RowHolder>() {
        override fun getItemCount() = ordered.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowHolder {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            fun control(symbol: String) = TextView(context).apply {
                text = symbol; textSize = 22f; gravity = Gravity.CENTER
                minimumWidth = dp(48); minimumHeight = dp(48)
            }
            val handle = control("☰")
            val check = CheckBox(context).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
            val up = control("↑")
            val down = control("↓")
            row.addView(handle)
            row.addView(check, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(up)
            row.addView(down)
            return RowHolder(row, handle, check, up, down)
        }
        override fun onBindViewHolder(holder: RowHolder, position: Int) {
            val (key, name) = ordered[position]
            holder.check.setOnCheckedChangeListener(null)
            holder.check.text = name
            holder.check.isChecked = key in checked
            holder.check.setOnCheckedChangeListener { _, isChecked -> if (isChecked) checked.add(key) else checked.remove(key) }
            holder.handle.contentDescription = context.getString(R.string.order_drag_handle, name)
            holder.handle.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) { dragHelper.startDrag(holder); true } else false
            }
            holder.up.apply {
                contentDescription = context.getString(R.string.order_move_up, name)
                isEnabled = position > 0; alpha = if (isEnabled) 1f else 0.3f
                setOnClickListener { move(holder.adapterPosition, -1) }
            }
            holder.down.apply {
                contentDescription = context.getString(R.string.order_move_down, name)
                isEnabled = position < ordered.lastIndex; alpha = if (isEnabled) 1f else 0.3f
                setOnClickListener { move(holder.adapterPosition, 1) }
            }
        }
        private fun move(from: Int, delta: Int) {
            val to = from + delta
            if (from !in ordered.indices || to !in ordered.indices) return
            Collections.swap(ordered, from, to)
            notifyItemMoved(from, to)
            notifyDataSetChanged()
        }
    }
    list.adapter = adapter
    dragHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
        override fun isLongPressDragEnabled() = false
        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit
        override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
            val from = viewHolder.adapterPosition
            val to = target.adapterPosition
            if (from !in ordered.indices || to !in ordered.indices) return false
            ordered.add(to, ordered.removeAt(from))
            adapter.notifyItemMoved(from, to)
            return true
        }
        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            adapter.notifyDataSetChanged()
        }
    })
    dragHelper.attachToRecyclerView(list)
    list.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp((items.size * 56).coerceAtMost(400)))
    val dialog = AlertDialog.Builder(context).setTitle(title).setView(list)
        .setPositiveButton(android.R.string.ok, null).setNegativeButton(android.R.string.cancel, null).create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val result = ordered.map { it.first }.filter { it in checked }
            if (result.size !in 1..maxSelection) Toast.makeText(context, invalidMessage, Toast.LENGTH_SHORT).show()
            else { dialog.dismiss(); onSave(result) }
        }
    }
    dialog.show()
}
