package com.bloxenix.player.util

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import com.bloxenix.player.R
import com.bloxenix.player.ui.achievements.AchievementsActivity
import com.bloxenix.player.ui.bxai.AiAssistantActivity
import com.bloxenix.player.ui.currency.CurrencyActivity
import com.bloxenix.player.ui.exp.ExpActivity
import com.bloxenix.player.ui.exp.LuckyWheelActivity
import com.bloxenix.player.ui.friends.FriendsActivity
import com.bloxenix.player.ui.giveaways.GiveawaysActivity
import com.bloxenix.player.ui.groups.GroupsActivity
import com.bloxenix.player.ui.info.InfoActivity
import com.bloxenix.player.ui.messages.MessagesActivity
import com.bloxenix.player.ui.notifications.NotificationsActivity
import com.bloxenix.player.ui.plugins.PluginsActivity
import com.bloxenix.player.ui.promos.PromosActivity
import com.bloxenix.player.ui.profile.ProfileActivity
import com.bloxenix.player.ui.search.SearchActivity
import com.bloxenix.player.ui.settings.SettingsActivity
import com.bloxenix.player.ui.shop.ShopActivity
import com.bloxenix.player.ui.streak.StreakActivity
import com.bloxenix.player.ui.studio.StudioHomeActivity
import com.bloxenix.player.ui.subscription.SubscriptionActivity
import com.bloxenix.player.ui.more.MoreActivity

object AppOnboardingHelper {
    private const val PREFS_NAME = "bloxenix_prefs"
    private const val KEY_SEEN_ONBOARDING = "has_seen_onboarding"
    private const val KEY_ACTIVE = "walkthrough_active"
    private const val KEY_VISITED = "walkthrough_visited"
    private const val KEY_SECTION = "walkthrough_section"

    private data class TourItem(val id: String, val title: String, val description: String, val targetId: Int? = null, val destination: Class<out Activity>? = null)

    private fun mainItems() = listOf(
        TourItem("search", "Search", "Open Search to discover games and find content.", R.id.btnSearch, SearchActivity::class.java),
        TourItem("notifications", "Notifications", "Open Notifications to review app notifications.", R.id.btnNotifications, NotificationsActivity::class.java),
        TourItem("player", "Player card", "Open your full player profile, avatar, level and statistics.", R.id.playerCard, ProfileActivity::class.java),
        TourItem("currency", "Bloxys", "Open your currency page and view currency options.", R.id.tvCurrencyCount, CurrencyActivity::class.java),
        TourItem("shop", "Shop", "Open the Avatar Shop.", R.id.btnNavShop, ShopActivity::class.java),
        TourItem("studio", "Studio", "Open Studio and its creation tools.", R.id.btnNavStudio, StudioHomeActivity::class.java),
        TourItem("messages", "Messages", "Open your conversations.", R.id.btnNavChat, MessagesActivity::class.java),
        TourItem("profile_tab", "Profile", "Open your profile from bottom navigation.", R.id.btnNavProfile, ProfileActivity::class.java),
        TourItem("more", "More menu", "Open More to explore the remaining Bloxenix features.", R.id.btnMore, MoreActivity::class.java)
    )

    private fun moreItems() = listOf(
        TourItem("more_bloxys", "Bloxys", "Open the currency page.", destination = CurrencyActivity::class.java),
        TourItem("subscription", "Subscription", "Open subscription plans and details.", destination = SubscriptionActivity::class.java),
        TourItem("more_search", "Search", "Open Search.", destination = SearchActivity::class.java),
        TourItem("more_messages", "Messages", "Open your messages.", destination = MessagesActivity::class.java),
        TourItem("friends", "Friends", "Open your friends list.", destination = FriendsActivity::class.java),
        TourItem("groups", "Groups", "Open community groups.", destination = GroupsActivity::class.java),
        TourItem("more_notifications", "Notifications", "Open notifications.", destination = NotificationsActivity::class.java),
        TourItem("streak", "Streak", "Open your daily streak information.", destination = StreakActivity::class.java),
        TourItem("exp", "Exp", "Open your experience and level details.", destination = ExpActivity::class.java),
        TourItem("promos", "Promos", "Open promotions and promo codes.", destination = PromosActivity::class.java),
        TourItem("lucky_wheel", "Lucky Wheel", "Open the Lucky Wheel feature.", destination = LuckyWheelActivity::class.java),
        TourItem("giveaways", "Giveaways", "Open the giveaways page.", destination = GiveawaysActivity::class.java),
        TourItem("avatar_shop", "Avatar Shop", "Open the Avatar Shop.", destination = ShopActivity::class.java),
        TourItem("achievements", "Achievements", "Open your achievements.", destination = AchievementsActivity::class.java),
        TourItem("more_studio", "Studio", "Open Studio.", destination = StudioHomeActivity::class.java),
        TourItem("plugins", "Plugins", "Open the plugins catalogue.", destination = PluginsActivity::class.java),
        TourItem("bxai", "BxAI Assistant", "Open the BxAI assistant.", destination = AiAssistantActivity::class.java),
        TourItem("settings", "Settings", "Open application settings.", destination = SettingsActivity::class.java),
        TourItem("info", "Info", "Open app information and help.", destination = InfoActivity::class.java)
    )

    fun checkAndShowOnboardingIfNeeded(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SEEN_ONBOARDING, false) || prefs.getBoolean(KEY_ACTIVE, false)) return
        DialogQueueManager.enqueue {
            if (activity.isFinishing || activity.isDestroyed) return@enqueue
            AlertDialog.Builder(activity)
                .setTitle("Explore Bloxenix?")
                .setMessage("Would you like to take an interactive walkthrough? You can choose which features to open and finish at any time.")
                .setPositiveButton("Show me") { _, _ ->
                    prefs.edit().putBoolean(KEY_ACTIVE, true).putString(KEY_SECTION, "main").apply()
                    showMenu(activity, mainItems(), "Main screen")
                }
                .setNegativeButton("Not now") { _, _ ->
                    prefs.edit().putBoolean(KEY_SEEN_ONBOARDING, true).apply()
                    DialogQueueManager.onDialogDismissed()
                }
                .setOnCancelListener { DialogQueueManager.onDialogDismissed() }
                .show()
        }
    }

    fun resumeMainWalkthrough(activity: Activity) {
        val p = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (p.getBoolean(KEY_ACTIVE, false) && p.getString(KEY_SECTION, "main") == "main") showMenu(activity, mainItems(), "Main screen")
    }

    fun resumeMoreWalkthrough(activity: Activity) {
        val p = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (p.getBoolean(KEY_ACTIVE, false) && p.getString(KEY_SECTION, "") == "more") showMenu(activity, moreItems(), "More menu")
    }

    fun onMoreClosed(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_SECTION, "main")
            .apply()
    }

    private fun showMenu(activity: Activity, items: List<TourItem>, section: String) {
        if (activity.isFinishing || activity.isDestroyed) return
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return
        val visited = prefs.getStringSet(KEY_VISITED, emptySet())?.toSet() ?: emptySet()
        val accentColor = ThemeManager.getCachedAccentColor(activity)
        val rows = items.map { item -> if (item.id in visited) "✓  ${item.title}" else "●  ${item.title}" }.toTypedArray()
        val list = ListView(activity)
        list.adapter = object : ArrayAdapter<String>(activity, android.R.layout.simple_list_item_1, rows) {
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                return (super.getView(position, convertView, parent) as TextView).apply {
                    setTextColor(if (items[position].id in visited) Color.GRAY else accentColor)
                    textSize = 16f
                    setPadding(28, 20, 24, 20)
                }
            }
        }
        val dialog = AlertDialog.Builder(activity)
            .setTitle("$section walkthrough")
            .setView(list)
            .setNegativeButton("Finish walkthrough") { _, _ -> finishWalkthrough(activity) }
            .create().apply {
                setCancelable(false)
                setCanceledOnTouchOutside(false)
            }
        list.setOnItemClickListener { _, _, position, _ ->
            val item = items[position]
            val updated = visited.toMutableSet().apply { add(item.id) }
            prefs.edit().putStringSet(KEY_VISITED, updated).apply()
            dialog.dismiss()
            showFeature(activity, item)
        }
        dialog.show()
    }

    private fun showFeature(activity: Activity, item: TourItem) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (item.id == "more") prefs.edit().putString(KEY_SECTION, "more").apply()
        AlertDialog.Builder(activity)
            .setTitle(item.title)
            .setMessage(item.description)
            .setPositiveButton(if (item.destination != null) "Open feature" else "Continue") { _, _ ->
                item.destination?.let { destination ->
                    activity.startActivity(Intent(activity, destination))
                } ?: resumeMainWalkthrough(activity)
            }
            .setNegativeButton("Back to list") { _, _ ->
                if (item.id == "more") prefs.edit().putString(KEY_SECTION, "main").apply()
                if (prefs.getString(KEY_SECTION, "main") == "more") showMenu(activity, moreItems(), "More menu")
                else showMenu(activity, mainItems(), "Main screen")
            }
            .show()
    }

    private fun finishWalkthrough(activity: Activity) {
        activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ACTIVE, false)
            .putBoolean(KEY_SEEN_ONBOARDING, true)
            .remove(KEY_SECTION)
            .apply()
        android.widget.Toast.makeText(activity, "Walkthrough finished", android.widget.Toast.LENGTH_SHORT).show()
        DialogQueueManager.onDialogDismissed()
    }

    fun prepareForNewAccount(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SEEN_ONBOARDING, false)
            .putBoolean(KEY_ACTIVE, false)
            .remove(KEY_VISITED)
            .remove(KEY_SECTION)
            .apply()
    }
}
