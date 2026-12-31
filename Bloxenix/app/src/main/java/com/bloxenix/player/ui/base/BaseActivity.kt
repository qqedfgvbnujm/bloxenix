package com.bloxenix.player.ui.base

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.FrameLayout
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import androidx.appcompat.app.AppCompatActivity
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.util.LocaleManager
import com.bloxenix.player.util.NetworkUtils
import com.bloxenix.player.util.ThemeManager

abstract class BaseActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            ThemeManager.applyToActivity(this)
        } catch (_: Throwable) {}

        try {
            SessionManager.getCurrentUserProfile { user ->
                user?.let {
                    try {
                        ThemeManager.applyToActivity(this)
                        LocaleManager.saveLanguage(this, it.interfaceLanguage.ifEmpty { "English" })
                    } catch (_: Throwable) {}
                }
            }
        } catch (_: Throwable) {}
    }

    override fun setContentView(layoutResID: Int) {
        val resName = try { resources.getResourceEntryName(layoutResID) } catch (_: Throwable) { "" }
        val fileName = if (resName.isNotEmpty()) "$resName.xml" else ""
        if (fileName.isNotEmpty() && com.bloxenix.player.util.PluginManager.applyPluginToActivity(this, fileName)) {
            return
        }
        super.setContentView(layoutResID)
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        try {
            ThemeManager.applyToActivity(this)
            handleSystemUI()
            checkAndApplyPluginUi()
            attachGlobalBottomNavigation()
        } catch (_: Throwable) {}
    }

    override fun onResume() {
        super.onResume()
        try {
            ThemeManager.applyToActivity(this)
            handleSystemUI()
            checkConnectionForMenuScreens()
            checkAndApplyPluginUi()
            attachGlobalBottomNavigation()
        } catch (_: Throwable) {}
    }

    fun checkAndApplyPluginUi(): Boolean {
        return try {
            val simpleName = this::class.java.simpleName
            val resName = when (simpleName) {
                "AuthActivity" -> "activity_auth.xml"
                "MainActivity" -> "activity_main.xml"
                "ShopActivity" -> "activity_shop.xml"
                "ProfileActivity" -> "activity_profile.xml"
                "LuckyWheelActivity" -> "activity_lucky_wheel.xml"
                "GameplayActivity" -> "activity_gameplay.xml"
                "EditorActivity" -> "activity_editor.xml"
                "GameSettingsActivity" -> "activity_game_settings.xml"
                "CurrencyActivity" -> "activity_currency.xml"
                "SettingsActivity" -> "activity_settings.xml"
                "FriendsActivity" -> "activity_friends.xml"
                "MessagesActivity" -> "activity_messages.xml"
                "NotificationsActivity" -> "activity_notifications.xml"
                "SearchActivity" -> "activity_search.xml"
                "SubscriptionActivity" -> "activity_subscription.xml"
                "AiAssistantActivity" -> "activity_ai_assistant.xml"
                "StreakActivity" -> "activity_streak.xml"
                "GiveawaysActivity" -> "activity_giveaways.xml"
                "PromosActivity" -> "activity_promos.xml"
                "AchievementsActivity" -> "activity_achievements.xml"
                "MoreActivity" -> "activity_more.xml"
                "PauseMenuActivity" -> "activity_pause_menu.xml"
                "ErrorScreenActivity" -> "activity_error_screen.xml"
                else -> "activity_${simpleName.removeSuffix("Activity").lowercase()}.xml"
            }
            com.bloxenix.player.util.PluginManager.applyPluginToActivity(this, resName)
        } catch (_: Throwable) {
            false
        }
    }

    private fun attachGlobalBottomNavigation() {
        try {
            val screen = this::class.java.simpleName
            if (screen == "MainActivity" || screen in setOf("AuthActivity", "GameplayActivity", "GameLoadingActivity", "EditorActivity", "EditorPauseMenuActivity", "NoInternetActivity", "SplashActivity")) return

            val decor = window.decorView as? FrameLayout ?: return
            decor.findViewById<View>(com.bloxenix.player.R.id.global_bottom_nav)?.let(decor::removeView)

            val height = (64 * resources.displayMetrics.density).toInt()
            val content = findViewById<FrameLayout>(android.R.id.content)
            if (content != null && content.getTag(com.bloxenix.player.R.id.global_bottom_nav) == null) {
                content.setPadding(content.paddingLeft, content.paddingTop, content.paddingRight, content.paddingBottom + height)
                content.setTag(com.bloxenix.player.R.id.global_bottom_nav, height)
            }

            val accent = ThemeManager.getCachedAccentColor(this)
            val inactive = if (ThemeManager.isLightTheme(this)) Color.DKGRAY else Color.LTGRAY
            val selected = when (screen) {
                "ShopActivity" -> "shop"
                "StudioHomeActivity", "GameSettingsActivity" -> "studio"
                "MessagesActivity", "ChatActivity" -> "chat"
                "ProfileActivity" -> "profile"
                else -> ""
            }

            val bar = LinearLayout(this).apply {
                id = com.bloxenix.player.R.id.global_bottom_nav
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setBackgroundResource(com.bloxenix.player.R.drawable.bg_top_bar)
                elevation = 18 * resources.displayMetrics.density
                contentDescription = "Main navigation"
            }

            val destinations = listOf(
                Triple("home", com.bloxenix.player.R.drawable.ic_tab_home, com.bloxenix.player.ui.main.MainActivity::class.java),
                Triple("shop", com.bloxenix.player.R.drawable.ic_shop, com.bloxenix.player.ui.shop.ShopActivity::class.java),
                Triple("studio", com.bloxenix.player.R.drawable.ic_tab_studio, com.bloxenix.player.ui.studio.StudioHomeActivity::class.java),
                Triple("chat", com.bloxenix.player.R.drawable.ic_tab_chat, com.bloxenix.player.ui.messages.MessagesActivity::class.java),
                Triple("profile", com.bloxenix.player.R.drawable.ic_tab_profile, com.bloxenix.player.ui.profile.ProfileActivity::class.java)
            )

            destinations.forEach { (key, icon, destination) ->
                val isSelected = selected == key
                val button = ImageButton(this).apply {
                    setImageResource(icon)
                    imageTintList = ColorStateList.valueOf(if (isSelected) accent else inactive)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 16 * resources.displayMetrics.density
                        setColor(if (isSelected) (accent and 0x00FFFFFF) or 0x18000000 else Color.TRANSPARENT)
                    }
                    contentDescription = key.replaceFirstChar { it.uppercase() }
                    scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
                    val iconPadding = (14 * resources.displayMetrics.density).toInt()
                    setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
                    setOnClickListener {
                        if (this@BaseActivity::class.java == destination) return@setOnClickListener
                        val target = android.content.Intent(this@BaseActivity, destination).apply {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(target)
                    }
                }
                bar.addView(button, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            }

            decor.addView(
                bar,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, height, Gravity.BOTTOM)
            )
        } catch (_: Throwable) {}
    }

    private fun checkConnectionForMenuScreens() {
        try {
            val className = this::class.java.simpleName
            if (className != "GameplayActivity" && className != "EditorActivity" && className != "NoInternetActivity") {
                if (!NetworkUtils.isInternetAvailable(this)) {
                    startActivity(android.content.Intent(this, com.bloxenix.player.ui.nointernet.NoInternetActivity::class.java))
                }
            }
        } catch (_: Throwable) {}
    }

    private fun handleSystemUI() {
        try {
            val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            if (isLandscape) {
                hideSystemUI()
            } else {
                showSystemUI()
            }
        } catch (_: Throwable) {}
    }

    private fun showSystemUI() {
        try {
            val lightTheme = ThemeManager.isLightTheme(this)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(true)
                val controller = window.insetsController
                controller?.show(android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.navigationBars())
                val lightAppearance = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                controller?.setSystemBarsAppearance(if (lightTheme) lightAppearance else 0, lightAppearance)
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = if (lightTheme) {
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                } else {
                    View.SYSTEM_UI_FLAG_VISIBLE
                }
            }
        } catch (_: Throwable) {}
    }

    private fun hideSystemUI() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false)
                val controller = window.insetsController
                if (controller != null) {
                    controller.hide(android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.navigationBars())
                    controller.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = (
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                or View.SYSTEM_UI_FLAG_FULLSCREEN
                        )
            }
        } catch (_: Throwable) {}
    }

    override fun finish() {
        super.finish()
        try {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        } catch (_: Throwable) {}
    }

    override fun startActivity(intent: android.content.Intent, options: Bundle?) {
        super.startActivity(intent, options)
        try {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        } catch (_: Throwable) {}
    }
}
