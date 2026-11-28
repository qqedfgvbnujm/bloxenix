package com.bloxenix.player.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Plugin
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object PluginManager {

    private const val PREFS_PLUGINS = "bloxenix_active_plugins"
    private const val KEY_IS_ACTIVE = "is_plugin_active"
    private const val KEY_ACTIVE_PLUGIN_NAME = "active_plugin_name"
    private const val KEY_FILES_JSON = "active_files_json"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_PLUGINS, Context.MODE_PRIVATE)
    }

    fun applyPlugin(context: Context, plugin: Plugin) {
        val prefs = getPrefs(context)
        val filesJson = Gson().toJson(plugin.files)
        prefs.edit()
            .putBoolean(KEY_IS_ACTIVE, true)
            .putString(KEY_ACTIVE_PLUGIN_NAME, plugin.name)
            .putString(KEY_FILES_JSON, filesJson)
            .apply()

        Toast.makeText(context, "Plugin '${plugin.name}' applied!", Toast.LENGTH_SHORT).show()

        if (context is Activity) {
            showRestartAppBottomSheet(
                activity = context,
                message = "Plugin '${plugin.name}' has been applied. Please restart the app now to correctly apply styles and layouts across all screens."
            )
        }
    }

    fun disableAllPlugins(context: Context) {
        val prefs = getPrefs(context)
        prefs.edit().clear().apply()

        Toast.makeText(context, "Plugins disabled.", Toast.LENGTH_SHORT).show()

        if (context is Activity) {
            showRestartAppBottomSheet(
                activity = context,
                message = "All plugins disabled. Please restart the app now to restore default UI styles and layouts across all screens."
            )
        }
    }

    fun showRestartAppBottomSheet(
        activity: Activity,
        message: String = "Plugin changes applied. Please restart the app now to correctly apply styles across the entire interface."
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        try {
            val dialog = BottomSheetDialog(activity)

            val density = activity.resources.displayMetrics.density
            val paddingPx = (20 * density).toInt()

            val layout = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
                background = androidx.appcompat.content.res.AppCompatResources.getDrawable(activity, R.drawable.bg_card_rounded)
            }

            val titleTv = TextView(activity).apply {
                text = "Restart App Required"
                setTextColor(activity.getColor(R.color.gold_bloxys))
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, (8 * density).toInt())
            }

            val messageTv = TextView(activity).apply {
                text = message
                setTextColor(activity.getColor(R.color.text_primary))
                textSize = 14f
                setPadding(0, 0, 0, (16 * density).toInt())
            }

            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
            }

            val btnLater = Button(activity).apply {
                text = "Later"
                setTextColor(activity.getColor(R.color.text_secondary))
                setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener { dialog.dismiss() }
            }

            val btnRestart = Button(activity).apply {
                text = "Restart Now"
                setTextColor(Color.BLACK)
                backgroundTintList = android.content.res.ColorStateList.valueOf(activity.getColor(R.color.gold_bloxys))
                setOnClickListener {
                    dialog.dismiss()
                    restartApp(activity)
                }
            }

            btnRow.addView(btnLater)
            btnRow.addView(btnRestart)

            layout.addView(titleTv)
            layout.addView(messageTv)
            layout.addView(btnRow)

            dialog.setContentView(layout)
            dialog.show()
        } catch (e: Throwable) {
            android.util.Log.e("PluginManager", "Failed to show restart bottom sheet", e)
        }
    }

    fun restartApp(activity: Activity) {
        try {
            val intent = activity.packageManager.getLaunchIntentForPackage(activity.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if (intent != null) {
                activity.startActivity(intent)
            }
            activity.finishAffinity()
            Runtime.getRuntime().exit(0)
        } catch (_: Throwable) {
            activity.recreate()
        }
    }

    fun getActivePluginName(context: Context): String? {
        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_IS_ACTIVE, false)) return null
        return prefs.getString(KEY_ACTIVE_PLUGIN_NAME, null)
    }

    fun getActiveScreenXml(context: Context, fileName: String): String? {
        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_IS_ACTIVE, false)) return null
        val filesJson = prefs.getString(KEY_FILES_JSON, null) ?: return null
        return try {
            val type = object : TypeToken<Map<String, String>>() {}.type
            val filesMap: Map<String, String> = Gson().fromJson(filesJson, type) ?: return null

            val cleanName = fileName.replace(".xml", "").trim()
            filesMap.entries.firstOrNull { (key, _) ->
                val kClean = key.replace(".xml", "").trim()
                kClean.equals(cleanName, ignoreCase = true) ||
                isScreenMatching(cleanName, kClean)
            }?.value
        } catch (_: Throwable) {
            null
        }
    }

    private fun isScreenMatching(a: String, b: String): Boolean {
        val map = mapOf(
            "activity_auth" to "auth_screen",
            "activity_main" to "main_screen",
            "activity_profile" to "profile_screen",
            "activity_shop" to "shop_screen",
            "activity_gameplay" to "gameplay_screen",
            "activity_editor" to "editor_screen",
            "activity_friends" to "friends_screen",
            "activity_messages" to "messages_screen",
            "activity_settings" to "settings_screen",
            "activity_currency" to "currency_screen",
            "activity_notifications" to "notifications_screen",
            "activity_search" to "search_screen",
            "activity_subscription" to "subscription_screen",
            "activity_ai_assistant" to "ai_assistant_screen",
            "activity_lucky_wheel" to "lucky_wheel_screen",
            "activity_streak" to "streak_screen",
            "activity_giveaways" to "giveaways_screen",
            "activity_promos" to "promos_screen",
            "activity_achievements" to "achievements_screen",
            "activity_more" to "more_screen",
            "activity_pause_menu" to "pause_menu",
            "activity_error_screen" to "error_screen"
        )
        return (map[a] == b || map[b] == a)
    }

    fun applyPluginToActivity(activity: Activity, layoutFileName: String): Boolean {
        return try {
            val customXml = getActiveScreenXml(activity, layoutFileName)
            if (!customXml.isNullOrBlank()) {
                val inflatedView = DynamicXmlInflater.inflateXml(activity, customXml)
                if (inflatedView != null) {
                    activity.setContentView(inflatedView)
                    return true
                }
            }
            false
        } catch (e: Throwable) {
            android.util.Log.e("PluginManager", "Failed to apply plugin UI to ${activity.localClassName}", e)
            false
        }
    }
}
