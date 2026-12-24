package com.kusamaru.standroid.nicovideo.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.kusamaru.standroid.MainActivity
import com.kusamaru.standroid.R
import com.kusamaru.standroid.nicovideo.likes.LikeHistoryApi
import com.kusamaru.standroid.nicovideo.likes.LikeHistoryEntry
import com.kusamaru.standroid.nicovideo.likes.LikeHistoryStore
import com.kusamaru.standroid.nicovideo.likes.likeHistoryAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NicoVideoLikeHistoryFragment : Fragment() {
    private lateinit var list: ListView
    private lateinit var status: TextView
    private lateinit var refresh: Button
    private lateinit var next: Button
    private var entries: List<LikeHistoryEntry> = emptyList()
    private val remoteIds = mutableSetOf<String>()
    private var nextPage = 1
    private var busy = false
    private val session get() = PreferenceManager.getDefaultSharedPreferences(requireContext()).getString("user_session", "") ?: ""
    private val account get() = likeHistoryAccount(session)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        list = ListView(context)
        status = TextView(context).apply { setPadding(24, 16, 24, 16) }
        refresh = Button(context).apply { setText(R.string.like_history_refresh) }
        next = Button(context).apply { setText(R.string.like_history_next); visibility = View.GONE }
        val buttons = LinearLayout(context).apply { addView(refresh); addView(next) }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(status)
            addView(buttons)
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
                .setNeutralButton(R.string.like_history_delete_local) { _, _ ->
                    val app = requireContext().applicationContext
                    val accountId = account
                    viewLifecycleOwner.lifecycleScope.launch {
                        withContext(Dispatchers.IO) { LikeHistoryStore(app).use { it.remove(accountId, entry.videoId) } }
                        showLocal()
                    }
                }
                .setNegativeButton(R.string.close, null).show()
        }
        refresh.setOnClickListener { fetch(reset = true) }
        next.setOnClickListener { fetch(reset = false) }
        fetch(reset = true)
    }

    private suspend fun showLocal() {
        val app = requireContext().applicationContext
        val accountId = account
        entries = withContext(Dispatchers.IO) { LikeHistoryStore(app).use { it.list(accountId) } }
        list.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, entries.map {
            val origin = getString(if (it.videoId in remoteIds) R.string.like_history_remote else R.string.like_history_local)
            "${it.title}\n${it.videoId} · $origin"
        })
    }

    private fun fetch(reset: Boolean) {
        if (busy) return
        val currentSession = session
        val accountId = account
        val app = requireContext().applicationContext
        if (reset) { nextPage = 1; remoteIds.clear(); next.visibility = View.GONE }
        busy = true
        refresh.isEnabled = false
        next.isEnabled = false
        status.setText(R.string.like_history_loading)
        viewLifecycleOwner.lifecycleScope.launch {
            showLocal()
            if (currentSession.isBlank()) {
                status.setText(R.string.like_history_login)
            } else {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val page = LikeHistoryApi().fetch(currentSession, nextPage)
                        LikeHistoryStore(app).use { it.cacheFetched(accountId, page.entries) }
                        page
                    }
                }
                result.onSuccess { page ->
                    remoteIds.addAll(page.entries.map { it.videoId })
                    nextPage++
                    next.visibility = if (page.hasNext && page.canGetNext) View.VISIBLE else View.GONE
                    status.setText(if (page.hasNext && !page.canGetNext) R.string.like_history_limited else R.string.like_history_explanation)
                    showLocal()
                }.onFailure {
                    status.text = getString(R.string.like_history_load_error, it.localizedMessage ?: "")
                    if (!reset) next.visibility = View.VISIBLE
                }
            }
            busy = false
            refresh.isEnabled = true
            next.isEnabled = true
        }
    }
}
