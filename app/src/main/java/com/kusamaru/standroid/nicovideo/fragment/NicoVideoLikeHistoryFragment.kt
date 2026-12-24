package com.kusamaru.standroid.nicovideo.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.kusamaru.standroid.MainActivity
import com.kusamaru.standroid.R
import com.kusamaru.standroid.nicovideo.likes.LikeHistoryEntry
import com.kusamaru.standroid.nicovideo.likes.LikeHistoryStore
import com.kusamaru.standroid.nicovideo.likes.likeHistoryAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** History only contains likes successfully recorded on this device. */
class NicoVideoLikeHistoryFragment : Fragment() {
    private lateinit var list: ListView
    private lateinit var empty: TextView
    private var entries: List<LikeHistoryEntry> = emptyList()
    private val account by lazy { likeHistoryAccount(PreferenceManager.getDefaultSharedPreferences(requireContext()).getString("user_session", "") ?: "") }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        list = ListView(context)
        empty = TextView(context).apply { setText(R.string.like_history_empty); setPadding(24, 24, 24, 24) }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(empty)
            addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        list.setOnItemClickListener { _, _, index, _ ->
            val entry = entries.getOrNull(index) ?: return@setOnItemClickListener
            AlertDialog.Builder(requireContext()).setTitle(entry.title)
                .setMessage(entry.message.ifBlank { getString(R.string.like_history_no_message) })
                .setPositiveButton(R.string.play) { _, _ -> (activity as? MainActivity)?.setNicovideoFragment(entry.videoId) }
                .setNeutralButton(R.string.delete) { _, _ ->
                    val app = requireContext().applicationContext
                    val accountId = account
                    viewLifecycleOwner.lifecycleScope.launch {
                        withContext(Dispatchers.IO) { LikeHistoryStore(app).use { it.remove(accountId, entry.videoId) } }
                        load()
                    }
                }
                .setNegativeButton(R.string.close, null).show()
        }
        load()
    }
    private fun load() {
        val app = requireContext().applicationContext
        val accountId = account
        viewLifecycleOwner.lifecycleScope.launch {
            entries = withContext(Dispatchers.IO) { LikeHistoryStore(app).use { it.list(accountId) } }
            empty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
            list.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, entries.map { "${it.title}\n${it.videoId}" })
        }
    }
}
