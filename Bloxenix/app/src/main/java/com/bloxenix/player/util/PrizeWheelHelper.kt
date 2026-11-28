package com.bloxenix.player.util

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.ui.exp.ExpWheelView
import com.bloxenix.player.ui.exp.PrizeOption

object PrizeWheelHelper {

    fun showDialog(activity: Activity) {
        SessionManager.getCurrentUserProfile(activity) { user ->
            if (user == null) return@getCurrentUserProfile

            val isAdmin = user.isAdmin
            val contentLayout = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(24, 16, 24, 16)
            }

            val tvPasses = TextView(activity).apply {
                text = if (isAdmin) "Spin Passes: ∞ (Admin Access)" else "Spin Passes: ${user.spinPasses}"
                setTextColor(activity.getColor(android.R.color.white))
                textSize = 16f
                setPadding(0, 0, 0, 16)
            }
            contentLayout.addView(tvPasses)

            val tvPrizeSelector = TextView(activity).apply {
                text = "Target Prize: 100 Exp (1/16)"
                setTextColor(activity.getColor(android.R.color.darker_gray))
                textSize = 14f
                setPadding(0, 0, 0, 16)
            }
            contentLayout.addView(tvPrizeSelector)

            val wheelView = ExpWheelView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(550, 550)
            }
            contentLayout.addView(wheelView)

            val btnSpin = Button(activity).apply {
                text = "Spin Wheel"
                tag = "accent"
            }
            contentLayout.addView(btnSpin)

            tvPrizeSelector.setOnClickListener {
                val options = PrizeOption.values().map { option ->
                    option.label to {
                        wheelView.setPrizeOption(option)
                        tvPrizeSelector.text = "Target Prize: ${option.label}"
                    }
                }
                com.bloxenix.player.ui.custom.CustomMenuDialog(activity, "Select Target Prize", options).show()
            }

            val dialog = AppCustomDialog(
                context = activity,
                title = "Prize Wheel",
                message = null,
                positiveText = "Close",
                onPositive = {}
            )
            dialog.customView = contentLayout

            btnSpin.setOnClickListener {
                if (!isAdmin && user.spinPasses <= 0) {
                    tvPasses.text = "No Spin Passes! Claim daily streak to get more."
                    tvPasses.setTextColor(Color.RED)
                    return@setOnClickListener
                }

                btnSpin.isEnabled = false
                if (!isAdmin) {
                    user.spinPasses -= 1
                    tvPasses.text = "Spin Passes: ${user.spinPasses}"
                    FirebaseClient.updateRecord(Constants.COLLECTION_USERS, user.id, mapOf("spinPasses" to user.spinPasses), {}, {})
                }

                wheelView.spinWheel { won ->
                    btnSpin.isEnabled = true
                    if (won) {
                        grantPrizeReward(activity, user.id, wheelView.currentPrizeOption, user.experience, user.bloxys, user.subscriptionEndDate)
                    }
                }
            }

            dialog.show()
        }
    }

    private fun grantPrizeReward(activity: Activity, userId: String, prizeOption: PrizeOption, currentExp: Long, currentBloxys: Double, currentSubEnd: Long) {
        when (prizeOption) {
            PrizeOption.EXP_100 -> {
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, userId, mapOf("experience" to currentExp + 100), {
                    SessionManager.clearCache(activity)
                }, {})
            }
            PrizeOption.BLOXYS_25 -> {
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, userId, mapOf("bloxys" to (currentBloxys + 25.0)), {
                    SessionManager.clearCache(activity)
                }, {})
            }
            PrizeOption.SUBSCRIPTION_1M -> {
                val thirtyDaysMillis = 30L * 24L * 60L * 60L * 1000L
                val newEnd = if (currentSubEnd > System.currentTimeMillis()) currentSubEnd + thirtyDaysMillis else System.currentTimeMillis() + thirtyDaysMillis
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, userId, mapOf("isSubscribed" to true, "subscriptionEndDate" to newEnd), {
                    SessionManager.clearCache(activity)
                }, {})
            }
        }
    }
}
