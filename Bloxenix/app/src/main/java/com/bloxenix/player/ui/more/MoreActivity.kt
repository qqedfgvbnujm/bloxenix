package com.bloxenix.player.ui.more

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.achievements.AchievementsActivity
import com.bloxenix.player.ui.auth.AuthActivity
import com.bloxenix.player.ui.base.BaseActivity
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
import com.bloxenix.player.ui.search.SearchActivity
import com.bloxenix.player.ui.settings.SettingsActivity
import com.bloxenix.player.ui.shop.ShopActivity
import com.bloxenix.player.ui.streak.StreakActivity
import com.bloxenix.player.ui.studio.StudioHomeActivity
import com.bloxenix.player.ui.subscription.SubscriptionActivity

class MoreActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_more)

        findViewById<ImageButton>(R.id.btnCloseMore)?.setOnClickListener { finish() }

        val items = listOf(
            MoreMenuItem("Bloxys", R.drawable.ic_b, isLocked = true) { startActivity(Intent(this, CurrencyActivity::class.java)) },
            MoreMenuItem("Subscription", R.drawable.ic_subscription_x, isLocked = true) { startActivity(Intent(this, SubscriptionActivity::class.java)) },
            MoreMenuItem("Search", R.drawable.ic_search) { startActivity(Intent(this, SearchActivity::class.java)) },
            MoreMenuItem("Messages", R.drawable.ic_tab_chat) { startActivity(Intent(this, MessagesActivity::class.java)) },
            MoreMenuItem("Friends", R.drawable.ic_friends) { startActivity(Intent(this, FriendsActivity::class.java)) },
            MoreMenuItem("Groups", R.drawable.ic_groups) { startActivity(Intent(this, GroupsActivity::class.java)) },
            MoreMenuItem("Notifications", R.drawable.ic_notification) { startActivity(Intent(this, NotificationsActivity::class.java)) },
            MoreMenuItem("Streak", R.drawable.ic_streak) { startActivity(Intent(this, StreakActivity::class.java)) },
            MoreMenuItem("Exp", R.drawable.ic_exp) { startActivity(Intent(this, ExpActivity::class.java)) },
            MoreMenuItem("Promos", R.drawable.ic_promo) { startActivity(Intent(this, PromosActivity::class.java)) },
            MoreMenuItem("Lucky Wheel", R.drawable.ic_lucky_wheel) { startActivity(Intent(this, LuckyWheelActivity::class.java)) },
            MoreMenuItem("Giveaways", R.drawable.ic_giveaway) { startActivity(Intent(this, GiveawaysActivity::class.java)) },
            MoreMenuItem("Avatar Shop", R.drawable.ic_shop) { startActivity(Intent(this, ShopActivity::class.java)) },
            MoreMenuItem("Achievements", R.drawable.ic_achievement) { startActivity(Intent(this, AchievementsActivity::class.java)) },
            MoreMenuItem("Studio", R.drawable.ic_studio) { startActivity(Intent(this, StudioHomeActivity::class.java)) },
            MoreMenuItem("Plugins", R.drawable.ic_tool_script) { startActivity(Intent(this, PluginsActivity::class.java)) },
            MoreMenuItem("BxAI Assistant", R.drawable.ic_bxai) { startActivity(Intent(this, AiAssistantActivity::class.java)) },
            MoreMenuItem("Settings", R.drawable.ic_settings) { startActivity(Intent(this, SettingsActivity::class.java)) }
        )

        val rvGrid = findViewById<RecyclerView>(R.id.rvMoreGrid)
        rvGrid.layoutManager = GridLayoutManager(this, 2)
        rvGrid.adapter = MoreMenuAdapterV2(items)

        findViewById<Button>(R.id.btnLogOut)?.setOnClickListener {
            SessionManager.logOut(this)
            val intent = Intent(this, AuthActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        findViewById<Button>(R.id.btnInfo)?.setOnClickListener {
            startActivity(Intent(this, InfoActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        com.bloxenix.player.util.AppOnboardingHelper.resumeMoreWalkthrough(this)
    }

    override fun onDestroy() {
        if (isFinishing) com.bloxenix.player.util.AppOnboardingHelper.onMoreClosed(this)
        super.onDestroy()
    }
}
