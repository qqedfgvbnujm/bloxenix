package com.bloxenix.player.ui.settings

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

class SettingsPagerAdapter(
    activity: FragmentActivity,
    private val includeModerator: Boolean = false,
    private val includeAdmin: Boolean = false
) : FragmentStateAdapter(activity) {

    private val tabs = mutableListOf<String>().apply {
        add("General")
        add("In-game")
        add("Privacy")
        add("Themes")
        if (includeModerator) add("Moderator")
        if (includeAdmin) add("Admin")
    }

    override fun getItemCount(): Int = tabs.size

    // Keep fragment identity tied to the tab, not its temporary position.
    override fun getItemId(position: Int): Long = tabs[position].hashCode().toLong()

    override fun containsItem(itemId: Long): Boolean = tabs.any { it.hashCode().toLong() == itemId }

    override fun createFragment(position: Int): Fragment {
        return when (tabs[position]) {
            "General" -> GeneralSettingsFragment()
            "In-game" -> InGameSettingsFragment()
            "Privacy" -> PrivacySettingsFragment()
            "Themes" -> ThemeManagerFragment()
            "Moderator" -> ModeratorSettingsFragment()
            "Admin" -> AdminSettingsFragment()
            else -> GeneralSettingsFragment()
        }
    }

    fun tabTitle(position: Int): String = tabs[position]
}
