package com.bloxenix.player.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.custom.AppCustomDialog

object TelegramChannelHelper {

    private const val PREFS_NAME = "bloxenix_session_prefs"
    private const val KEY_LAUNCH_COUNT = "app_launch_count"
    private const val KEY_NEVER_SHOW = "never_show_telegram_dialog"
    private const val TELEGRAM_URL = "https://t.me/bloxenix"

    fun checkAndShowOnLaunch(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val neverShow = prefs.getBoolean(KEY_NEVER_SHOW, false)
        if (neverShow) return

        val count = prefs.getInt(KEY_LAUNCH_COUNT, 0) + 1
        prefs.edit().putInt(KEY_LAUNCH_COUNT, count).apply()

        if (count % 5 == 0) {
            DialogQueueManager.enqueue { showDialog(activity) }
        }
    }

    fun showDialog(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val contentLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 24, 40, 24)
        }

        val tvDesc = TextView(activity).apply {
            text = "Follow Bloxenix channel to stay updated about the app, and also getting new versions of the app!"
            setTextColor(activity.getColor(android.R.color.white))
            textSize = 15f
            setPadding(0, 0, 0, 24)
        }
        contentLayout.addView(tvDesc)

        val cbNeverShow = CheckBox(activity).apply {
            text = "Never show again"
            setTextColor(activity.getColor(android.R.color.darker_gray))
        }
        contentLayout.addView(cbNeverShow)

        val dialog = AppCustomDialog(
            context = activity,
            title = "Join Bloxenix channel in Telegram",
            message = null,
            positiveText = "Open Telegram",
            negativeText = "Dismiss",
            onPositive = {
                prefs.edit().putBoolean(KEY_NEVER_SHOW, true).apply()
                grantSubscriptionReward(activity)
                openTelegram(activity)
                DialogQueueManager.onDialogDismissed()
            },
            onNegative = {
                if (cbNeverShow.isChecked) {
                    prefs.edit().putBoolean(KEY_NEVER_SHOW, true).apply()
                }
                DialogQueueManager.onDialogDismissed()
            }
        )
        dialog.setOnCancelListener {
            DialogQueueManager.onDialogDismissed()
        }
        dialog.customView = contentLayout
        dialog.show()
    }

    private fun grantSubscriptionReward(context: Context) {
        val uid = SessionManager.currentUserId(context) ?: return
        val thirtyDaysMillis = 30L * 24L * 60L * 60L * 1000L

        SessionManager.getCurrentUserProfile(context) { user ->
            if (user == null) return@getCurrentUserProfile
            val currentEnd = user.subscriptionEndDate
            val newEnd = if (currentEnd > System.currentTimeMillis()) currentEnd + thirtyDaysMillis else System.currentTimeMillis() + thirtyDaysMillis

            FirebaseClient.updateRecord(
                collection = Constants.COLLECTION_USERS,
                id = uid,
                dataMap = mapOf("isSubscribed" to true, "subscriptionEndDate" to newEnd),
                onSuccess = { SessionManager.clearCache(context) },
                onError = {}
            )
        }
    }

    private fun openTelegram(activity: Activity) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(TELEGRAM_URL))
            activity.startActivity(intent)
        } catch (_: Exception) {}
    }
}
