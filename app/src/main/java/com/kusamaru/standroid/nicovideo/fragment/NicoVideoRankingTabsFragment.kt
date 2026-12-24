package com.kusamaru.standroid.nicovideo.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.tabs.TabLayoutMediator
import com.kusamaru.standroid.R
import com.kusamaru.standroid.databinding.FragmentNicovideoRankingTabsBinding

/** Swipeable favorite rankings; genre identity remains stable when favorites change. */
class NicoVideoRankingTabsFragment : Fragment() {
    private lateinit var binding: FragmentNicovideoRankingTabsBinding
    private var genres = emptyList<Int>()
    private var mediator: TabLayoutMediator? = null
    private lateinit var pagerAdapter: FragmentStateAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = FragmentNicovideoRankingTabsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        genres = readGenres()
        pagerAdapter = object : FragmentStateAdapter(this) {
            override fun getItemCount() = genres.size
            override fun createFragment(position: Int) = NicoVideoRankingFragment().apply {
                arguments = Bundle().apply { putInt("genre_index", genres[position]) }
            }
            override fun getItemId(position: Int) = genres[position].toLong()
            override fun containsItem(itemId: Long) = genres.any { it.toLong() == itemId }
        }
        binding.rankingPager.adapter = pagerAdapter
        attachTabs()
        binding.rankingTabsSettings.setOnClickListener { selectGenres() }
    }

    private fun readGenres(): List<Int> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        val saved = prefs.getStringSet("ranking_favorite_genres", null)?.mapNotNull { it.toIntOrNull() }?.toSet() ?: RankingCategories.defaults
        val valid = RankingCategories.names.indices.filter { it in saved }.ifEmpty { RankingCategories.defaults.sorted() }
        val order = (prefs.getString("ranking_favorite_order", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }
        return com.kusamaru.standroid.ui.orderSelection(RankingCategories.names.indices.toList(), valid.toSet(), order, 8)
    }

    private fun attachTabs() {
        mediator?.detach()
        mediator = TabLayoutMediator(binding.rankingTabs, binding.rankingPager) { tab, position -> tab.text = RankingCategories.names[genres[position]] }.also { it.attach() }
    }

    private fun selectGenres() {
        val checked = BooleanArray(RankingCategories.names.size) { it in genres }
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(R.string.ranking_tabs_settings)
            .setMultiChoiceItems(RankingCategories.names.toTypedArray(), checked) { _, index, selected -> checked[index] = selected }
            .setPositiveButton(R.string.order_tabs_next, null)
            .setNegativeButton(android.R.string.cancel, null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val selected = checked.indices.filter { checked[it] }
                if (selected.isEmpty() || selected.size > 8) {
                    Toast.makeText(context, R.string.ranking_tabs_limit, Toast.LENGTH_SHORT).show()
                } else {
                    dialog.dismiss()
                    val initial = genres.filter { it in selected } + selected.filterNot { it in genres }
                    com.kusamaru.standroid.ui.showReorderDialog(requireContext(), getString(R.string.order_tabs_title),
                        initial.map { it.toString() to RankingCategories.names[it] }) { order ->
                        val reordered = order.mapNotNull { it.toIntOrNull() }
                        PreferenceManager.getDefaultSharedPreferences(requireContext()).edit()
                            .putStringSet("ranking_favorite_genres", order.toSet())
                            .putString("ranking_favorite_order", order.joinToString(",")).apply()
                        val current = genres.getOrNull(binding.rankingPager.currentItem)
                        genres = reordered
                        mediator?.detach()
                        pagerAdapter.notifyDataSetChanged()
                        attachTabs()
                        binding.rankingPager.setCurrentItem(genres.indexOf(current).coerceAtLeast(0), false)
                    }
                }
            }
        }
        dialog.show()
    }

    override fun onDestroyView() {
        mediator?.detach()
        mediator = null
        binding.rankingPager.adapter = null
        super.onDestroyView()
    }
}
