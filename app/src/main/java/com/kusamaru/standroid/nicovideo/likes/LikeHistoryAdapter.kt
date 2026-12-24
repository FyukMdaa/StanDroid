package com.kusamaru.standroid.nicovideo.likes

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.kusamaru.standroid.R
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class LikeHistoryAdapter(private val onPlay: (LikeHistoryEntry) -> Unit, private val onDelete: (LikeHistoryEntry) -> Unit) : RecyclerView.Adapter<LikeHistoryAdapter.Holder>() {
    private var entries = emptyList<LikeHistoryEntry>()
    private var remoteIds = emptySet<String>()
    fun submit(entries: List<LikeHistoryEntry>, remoteIds: Set<String>) {
        this.entries = entries; this.remoteIds = remoteIds.toSet(); notifyDataSetChanged()
    }
    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val row: View = view.findViewById(R.id.like_video_row)
        val image: ImageView = view.findViewById(R.id.like_thumbnail)
        val duration: TextView = view.findViewById(R.id.like_duration)
        val title: TextView = view.findViewById(R.id.like_title)
        val metadata: TextView = view.findViewById(R.id.like_metadata)
        val source: TextView = view.findViewById(R.id.like_source)
        val menu: ImageButton = view.findViewById(R.id.like_menu)
        val messageBox: View = view.findViewById(R.id.like_message_box)
        val message: TextView = view.findViewById(R.id.like_message)
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(LayoutInflater.from(parent.context).inflate(R.layout.adapter_like_history, parent, false))
    override fun getItemCount() = entries.size
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val entry = entries[position]
        val details = entry.details
        val context = holder.itemView.context
        holder.title.text = entry.title
        holder.source.text = context.getString(if (entry.videoId in remoteIds) R.string.like_history_remote else R.string.like_history_local)
        val date = details.registeredAt.takeIf { it > 0 }?.let { SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(it)) }
        val format = NumberFormat.getIntegerInstance()
        val counts = listOf("▶" to details.viewCount, "💬" to details.commentCount, "♥" to details.likeCount, "▣" to details.mylistCount)
            .filter { it.second >= 0 }.joinToString("  ") { "${it.first} ${format.format(it.second)}" }
        holder.metadata.text = listOfNotNull(date, counts.takeIf { it.isNotEmpty() }, entry.videoId).joinToString("\n")
        holder.duration.visibility = if (details.duration >= 0) View.VISIBLE else View.GONE
        if (details.duration >= 0) holder.duration.text = DateUtils.formatElapsedTime(details.duration)
        Glide.with(holder.image).load(details.thumbnail.takeIf { it.isNotBlank() })
            .placeholder(R.drawable.video_icon).error(R.drawable.video_icon).centerCrop().into(holder.image)
        holder.messageBox.visibility = if (entry.message.isNotBlank()) View.VISIBLE else View.GONE
        holder.message.text = entry.message
        holder.row.setOnClickListener { onPlay(entry) }
        holder.menu.setOnClickListener { anchor ->
            PopupMenu(context, anchor).apply {
                menu.add(R.string.like_history_delete_local).setOnMenuItemClickListener { onDelete(entry); true }
                show()
            }
        }
    }
}
