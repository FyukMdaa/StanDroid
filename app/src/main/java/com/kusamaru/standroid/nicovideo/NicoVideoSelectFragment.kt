package com.kusamaru.standroid.nicovideo

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.activity.addCallback
import com.kusamaru.standroid.R
import com.kusamaru.standroid.nicovideo.fragment.*

/** Full-height container for video pages, selected from the main navigation. */
class NicoVideoSelectFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FrameLayout(requireContext()).apply {
            id = R.id.fragment_video_list_linearlayout
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            if (childFragmentManager.backStackEntryCount > 0) childFragmentManager.popBackStack()
            else {
                isEnabled = false
                requireActivity().onBackPressedDispatcher.onBackPressed()
            }
        }
        if (savedInstanceState != null) return
        val page = arguments?.getString("page") ?: if (arguments?.getBoolean("open_search") == true) "search" else "video"
        val child = when (page) {
            "search" -> NicoVideoSearchFragment().apply {
                arguments = Bundle().apply {
                    this@NicoVideoSelectFragment.arguments?.getString("search")?.let { putString("search", it) }
                    putBoolean("search_is_tag", this@NicoVideoSelectFragment.arguments?.getBoolean("search_is_tag") == true)
                }
            }
            "mylist" -> NicoVideoMyListFragment()
            "feed" -> NicoVideoNicoRepoFragment().apply { arguments = Bundle().apply { putBoolean("show_live", false); putBoolean("show_video", true) } }
            "history" -> NicoVideoHistoryFragment()
            "likes" -> NicoVideoLikeHistoryFragment()
            "posts" -> NicoVideoUploadVideoFragment().apply { arguments = Bundle().apply { putBoolean("my", true) } }
            "account" -> NicoAccountFragment()
            else -> NicoVideoRankingTabsFragment()
        }
        childFragmentManager.beginTransaction().replace(R.id.fragment_video_list_linearlayout, child).commit()
    }

    fun setFragment(fragment: Fragment, popbackstack: String? = null) {
        if (!isAdded || childFragmentManager.isStateSaved) return
        childFragmentManager.beginTransaction().apply {
            replace(R.id.fragment_video_list_linearlayout, fragment)
            if (popbackstack != null) addToBackStack(popbackstack)
            commit()
        }
    }
}
