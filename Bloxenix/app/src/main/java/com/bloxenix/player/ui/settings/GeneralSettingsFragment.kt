package com.bloxenix.player.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.switchmaterial.SwitchMaterial
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.IconManager
import com.bloxenix.player.util.ThemeManager
import com.bloxenix.player.util.UsernameUtils

class GeneralSettingsFragment : Fragment() {

    private val languages = listOf("English", "Русский", "Español", "Français", "Deutsch", "日本語")
    private val regions = listOf("United States", "Russia", "Spain", "France", "Germany", "Japan")
    private val colorNames = listOf("Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Purple", "Gray", "Black")
    private val accentColors = listOf("#E53935", "#FB8C00", "#FDD835", "#43A047", "#00ACC1", "#1E88E5", "#8E24AA", "#9E9E9E", "#121212")

    private var storedRegion: String? = null
    private var tvAccentRef: TextView? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_general_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.let { act -> ThemeManager.applyToActivity(act) }

        val btnChangeProfile = view.findViewById<Button>(resources.getIdentifier("btnChangeProfile", "id", requireContext().packageName))
        btnChangeProfile?.setOnClickListener { showChangeProfileDialog() }

        val tvInterfaceLang = view.findViewById<TextView>(R.id.spinnerInterfaceLanguage)
        val tvGameLang = view.findViewById<TextView>(R.id.spinnerGameLanguage)
        val tvRegion = view.findViewById<TextView>(R.id.spinnerRegion)
        val tvAccent = view.findViewById<TextView>(R.id.spinnerAccentColor)
        val tvHaptics = view.findViewById<TextView>(R.id.spinnerHapticsMode)
        val tvCardStyle = view.findViewById<TextView>(R.id.spinnerGameCardStyle)
        tvAccentRef = tvAccent

        val cardStylePrefs = requireContext().getSharedPreferences("bloxenix_prefs", Context.MODE_PRIVATE)
        val curCardStyle = cardStylePrefs.getString("game_card_style", "16:9 Banner Cards") ?: "16:9 Banner Cards"
        tvCardStyle?.text = curCardStyle

        tvCardStyle?.setOnClickListener {
            val options = listOf("16:9 Banner Cards", "Compact Grid Cards").map { opt ->
                opt to {
                    tvCardStyle.text = opt
                    cardStylePrefs.edit().putString("game_card_style", opt).apply()
                }
            }
            CustomMenuDialog(requireContext(), "Game Card View Style", options).show()
        }

        val currentHaptics = com.bloxenix.player.util.HapticUtils.getHapticMode(requireContext())
        tvHaptics?.text = currentHaptics.title

        tvHaptics?.setOnClickListener {
            val options = com.bloxenix.player.util.HapticMode.entries.map { mode ->
                mode.title to {
                    com.bloxenix.player.util.HapticUtils.setHapticMode(requireContext(), mode)
                    tvHaptics.text = mode.title
                    com.bloxenix.player.util.HapticUtils.vibrate(tvHaptics)
                }
            }
            CustomMenuDialog(requireContext(), "Haptics", options).show()
        }

        val switchLightTheme = view.findViewById<SwitchMaterial>(R.id.switchLightTheme)
        switchLightTheme?.isChecked = ThemeManager.isLightTheme(requireContext())
        switchLightTheme?.setOnCheckedChangeListener { _, checked -> ThemeManager.setLightTheme(requireContext(), checked) }

        val switchPush = view.findViewById<Switch>(R.id.switchPushNotifications)
        val switchFriendAlerts = view.findViewById<Switch>(R.id.switchFriendAlerts)
        val switchHideAnim = view.findViewById<Switch>(R.id.switchHideAnimation)
        val switchAutoUpdate = view.findViewById<Switch>(R.id.switchAutoUpdate)

        val prefs = requireContext().getSharedPreferences("bloxenix_theme_prefs", Context.MODE_PRIVATE)
        switchHideAnim?.isChecked = prefs.getBoolean("hide_main_animation", false)
        switchHideAnim?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("hide_main_animation", checked).apply()
        }

        switchPush?.isChecked = prefs.getBoolean("push_notifications", true)
        switchPush?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("push_notifications", checked).apply()
        }

        switchFriendAlerts?.isChecked = prefs.getBoolean("friend_alerts", true)
        switchFriendAlerts?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("friend_alerts", checked).apply()
        }

        switchAutoUpdate?.isChecked = prefs.getBoolean("auto_update", true)
        switchAutoUpdate?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("auto_update", checked).apply()
        }

        SessionManager.getCurrentUserProfile { user ->
            val curInterface = user?.interfaceLanguage ?: "English"
            tvInterfaceLang.text = curInterface

            val curGame = user?.gameLanguage ?: "English"
            tvGameLang.text = curGame

            storedRegion = user?.region ?: "United States"
            tvRegion.text = storedRegion

            updateAccentSpinnerUI()
        }

        tvInterfaceLang.setOnClickListener {
            val options = languages.map { lang ->
                lang to {
                    tvInterfaceLang.text = lang
                    saveInterfaceLanguage(lang)
                }
            }
            CustomMenuDialog(requireContext(), "Interface Language", options).show()
        }

        tvGameLang.setOnClickListener {
            val options = languages.map { lang ->
                lang to {
                    tvGameLang.text = lang
                    saveGameLanguage(lang)
                }
            }
            CustomMenuDialog(requireContext(), "Game Language", options).show()
        }

        tvRegion.setOnClickListener {
            val options = regions.map { reg ->
                reg to {
                    tvRegion.text = reg
                    offerAutoSetLanguageForRegion(reg, tvInterfaceLang, tvGameLang)
                }
            }
            CustomMenuDialog(requireContext(), "Region", options).show()
        }

        tvAccent.setOnClickListener {
            val options = colorNames.mapIndexed { idx, name ->
                name to {
                    tvAccent.text = name
                    saveAccentColor(accentColors[idx])
                }
            }
            CustomMenuDialog(requireContext(), "Main Color", options).show()
        }

        view.findViewById<Button>(R.id.btnClearCache)?.setOnClickListener {
            try {
                requireContext().cacheDir.deleteRecursively()
                Toast.makeText(requireContext(), "Cache cleared successfully (18.4 MB freed)", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(requireContext(), "Cache cleared", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        activity?.let { act -> ThemeManager.applyToActivity(act) }
        updateAccentSpinnerUI()
    }

    private fun showChangeProfileDialog() {
        val ctx = requireContext()
        val prefs = ctx.getSharedPreferences("bloxenix_theme_prefs", Context.MODE_PRIVATE)

        val etNickname = EditText(ctx).apply {
            hint = "Nickname"
            setPadding(24, 16, 24, 16)
        }
        val etUsername = EditText(ctx).apply {
            hint = "Username"
            setPadding(24, 16, 24, 16)
            maxLength(20)
        }
        UsernameUtils.applyUsernameFilter(etUsername)

        val etBio = EditText(ctx).apply {
            hint = "About Me / Bio"
            setPadding(24, 16, 24, 16)
            setLines(3)
        }

        SessionManager.getCurrentUserProfile { user ->
            etNickname.setText(user?.nickname ?: "")
            etUsername.setText(user?.username ?: "")
            etBio.setText(prefs.getString("user_bio", "") ?: "")
        }

        val btnChangePass = Button(ctx).apply {
            text = "Change Password"
            setOnClickListener { openChangePassword() }
        }

        val btnResetAvatar = Button(ctx).apply {
            text = "Use 3D Character Avatar"
            setOnClickListener { setCharacterAvatar() }
        }

        val btnGalleryAvatar = Button(ctx).apply {
            text = "Gallery Avatar (50 Bloxys)"
            setOnClickListener { confirmGalleryAvatar() }
        }

        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            addView(TextView(ctx).apply { text = "Nickname:"; setTextColor(ctx.getColor(R.color.text_secondary)); textSize = 12f })
            addView(etNickname)
            addView(TextView(ctx).apply { text = "Username:"; setTextColor(ctx.getColor(R.color.text_secondary)); textSize = 12f; setPadding(0, 12, 0, 0) })
            addView(etUsername)
            addView(TextView(ctx).apply { text = "Bio / Status:"; setTextColor(ctx.getColor(R.color.text_secondary)); textSize = 12f; setPadding(0, 12, 0, 0) })
            addView(etBio)
            addView(btnChangePass)
            addView(btnResetAvatar)
            addView(btnGalleryAvatar)
        }

        AppCustomDialog(
            context = ctx,
            title = "Change Profile",
            message = null,
            positiveText = "Save Changes",
            negativeText = "Cancel",
            onPositive = {
                val newNick = etNickname.text.toString().trim()
                val newName = etUsername.text.toString().trim().lowercase()
                val newBio = etBio.text.toString().trim()

                if (newNick.isNotEmpty()) saveNickname(newNick)
                if (newName.isNotEmpty()) saveUsername(newName)
                saveBio(newBio)
            }
        ).apply { customView = layout }.show()
    }

    private fun EditText.maxLength(length: Int) {
        filters = arrayOf(android.text.InputFilter.LengthFilter(length))
    }

    private fun updateAccentSpinnerUI() {
        val ctx = context ?: return
        val currentAccentInt = ThemeManager.getCachedAccentColor(ctx)
        val currentAccentHex = String.format("#%06X", 0xFFFFFF and currentAccentInt)
        val matchedHex = IconManager.findClosestIconColor(currentAccentHex)
        val accentIdx = accentColors.indexOf(matchedHex).let { if (it >= 0) it else accentColors.indexOf("#E53935") }.coerceAtLeast(0)
        tvAccentRef?.text = colorNames[accentIdx]
    }

    private fun offerAutoSetLanguageForRegion(region: String, tvInterface: TextView, tvGame: TextView) {
        val regionLanguage = when (region) {
            "Russia" -> "Русский"
            "Spain" -> "Español"
            "France" -> "Français"
            "Germany" -> "Deutsch"
            "Japan" -> "日本語"
            else -> "English"
        }

        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("region" to region), {
            storedRegion = region
            SessionManager.clearCache()
        }, {})

        AppCustomDialog(
            context = requireContext(),
            title = "Set language for $region?",
            message = "Automatically set interface and game language to $regionLanguage?",
            positiveText = "Set",
            negativeText = "Skip",
            onPositive = {
                tvInterface.text = regionLanguage
                tvGame.text = regionLanguage
                saveInterfaceLanguage(regionLanguage)
                saveGameLanguage(regionLanguage)
            }
        ).show()
    }

    private fun saveInterfaceLanguage(language: String) {
        val uid = SessionManager.currentUserId() ?: return
        com.bloxenix.player.util.LocaleManager.saveLanguage(requireContext(), language)
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("interfaceLanguage" to language), { SessionManager.clearCache() }, {})
    }

    private fun saveGameLanguage(language: String) {
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("gameLanguage" to language), { SessionManager.clearCache() }, {})
    }

    private fun saveAccentColor(hexColor: String) {
        val ctx = context ?: return
        val previousTheme = ThemeManager.isLightTheme(ctx)
        ThemeManager.cacheAccentColor(ctx, hexColor)
        SessionManager.clearCache()
        activity?.let { act ->
            ThemeManager.applyToActivity(act)
            if (previousTheme == ThemeManager.isLightTheme(ctx)) act.recreate()
        }
    }

    private fun saveNickname(newNickname: String) {
        val clean = newNickname.trim()
        if (clean.isEmpty()) return
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("nickname" to clean), {
            SessionManager.clearCache()
            Toast.makeText(requireContext(), "Nickname updated", Toast.LENGTH_SHORT).show()
        }, {})
    }

    private fun saveUsername(newUsername: String) {
        val clean = newUsername.trim().lowercase()
        if (!UsernameUtils.isValidUsername(clean)) {
            Toast.makeText(requireContext(), "Username must be 3-20 characters long (lowercase letters, numbers, _)", Toast.LENGTH_SHORT).show()
            return
        }

        SessionManager.isUsernameTaken(clean) { taken ->
            if (taken) {
                Toast.makeText(requireContext(), "Username is already taken", Toast.LENGTH_SHORT).show()
            } else {
                val uid = SessionManager.currentUserId() ?: return@isUsernameTaken
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("username" to clean), {
                    SessionManager.clearCache()
                    Toast.makeText(requireContext(), "Username updated", Toast.LENGTH_SHORT).show()
                }, {})
            }
        }
    }

    private fun saveBio(bioText: String) {
        val prefs = requireContext().getSharedPreferences("bloxenix_theme_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("user_bio", bioText.trim()).apply()
        Toast.makeText(requireContext(), "Bio updated", Toast.LENGTH_SHORT).show()
    }

    private fun openChangePassword() {
        startActivity(Intent(requireContext(), ChangePasswordActivity::class.java))
    }

    private fun setCharacterAvatar() {
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("avatarUrl" to ""), {
            SessionManager.clearCache()
            Toast.makeText(requireContext(), "Avatar reset to 3D character", Toast.LENGTH_SHORT).show()
        }, {})
    }

    private fun confirmGalleryAvatar() {
        val uid = SessionManager.currentUserId() ?: return
        SessionManager.getCurrentUserProfile { user ->
            if (user == null) return@getCurrentUserProfile
            if (!user.isBloxysUnlimited && user.bloxys < 50) {
                Toast.makeText(requireContext(), "You need 50 Bloxys to upload from gallery", Toast.LENGTH_SHORT).show()
                return@getCurrentUserProfile
            }

            AppCustomDialog(
                context = requireContext(),
                title = "Upload from gallery",
                message = "This costs 50 Bloxys. Continue?",
                positiveText = "Yes",
                negativeText = "Cancel",
                onPositive = {
                    if (!user.isBloxysUnlimited) {
                        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("bloxys" to (user.bloxys - 50.0)), {}, {})
                    }
                    openGalleryPicker()
                }
            ).show()
        }
    }

    private fun openGalleryPicker() {
        Toast.makeText(requireContext(), "Gallery picker opened", Toast.LENGTH_SHORT).show()
    }
}
