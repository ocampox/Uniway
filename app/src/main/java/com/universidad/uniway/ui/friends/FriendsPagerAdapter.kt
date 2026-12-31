package com.universidad.uniway.ui.friends

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter

/**
 * Adapter para el ViewPager2 de amigos y solicitudes.
 * Requirements: 3.1, 2.1
 */
class FriendsPagerAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {

    companion object {
        const val TAB_FRIENDS = 0
        const val TAB_REQUESTS = 1
        const val TAB_COUNT = 2
    }

    override fun getItemCount(): Int = TAB_COUNT

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            TAB_FRIENDS -> FriendsListFragment.newInstance()
            TAB_REQUESTS -> FriendRequestsFragment.newInstance()
            else -> throw IllegalArgumentException("Invalid tab position: $position")
        }
    }
}
