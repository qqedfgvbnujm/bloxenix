package com.bloxenix.player.ui.settings

import android.os.Bundle
import android.widget.ImageButton
import androidx.viewpager2.widget.ViewPager2
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.ThemeManager
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class SettingsActivity : BaseActivity() {

    private var adapter: SettingsPagerAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<ImageButton>(R.id.btnCloseSettings)?.setOnClickListener { finish() }

        val tabLayout = findViewById<TabLayout>(R.id.tabLayoutSettings)
        val viewPager = findViewById<ViewPager2>(R.id.viewPagerSettings)

        val isWideScreen = resources.configuration.smallestScreenWidthDp >= 600

        if (isWideScreen) {
            tabLayout.tabMode = TabLayout.MODE_SCROLLABLE
            tabLayout.tabGravity = TabLayout.GRAVITY_START
            viewPager.isUserInputEnabled = false // Swipe disabled on wide screens
        } else {
            tabLayout.tabMode = TabLayout.MODE_FIXED
            tabLayout.tabGravity = TabLayout.GRAVITY_FILL
            viewPager.isUserInputEnabled = true // Swipe enabled on phones
        }

        val initialAdapter = SettingsPagerAdapter(this, includeModerator = false, includeAdmin = false)
        this.adapter = initialAdapter
        viewPager.adapter = initialAdapter

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = initialAdapter.tabTitle(position)
        }.attach()

        ThemeManager.applyToActivity(this)

        SessionManager.getCurrentUserProfile { user ->
            val isAdmin = user?.isAdmin == true
            val isModerator = user?.isModerator == true && !isAdmin

            if (isAdmin || isModerator) {
                runOnUiThread {
                    val updatedAdapter = SettingsPagerAdapter(this, includeModerator = isModerator, includeAdmin = isAdmin)
                    this.adapter = updatedAdapter
                    viewPager.adapter = updatedAdapter

                    if (!isWideScreen) {
                        tabLayout.tabMode = if (updatedAdapter.itemCount > 4) TabLayout.MODE_SCROLLABLE else TabLayout.MODE_FIXED
                        tabLayout.tabGravity = TabLayout.GRAVITY_FILL
                    }

                    TabLayoutMediator(tabLayout, viewPager) { tab, position ->
                        tab.text = updatedAdapter.tabTitle(position)
                    }.attach()

                    ThemeManager.applyToActivity(this)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ThemeManager.applyToActivity(this)
    }
}
