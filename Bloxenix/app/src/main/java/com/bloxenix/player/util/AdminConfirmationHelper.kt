package com.bloxenix.player.util

import android.content.Context
import android.os.CountDownTimer
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.custom.AppCustomDialog

object AdminConfirmationHelper {

    fun showEraseAllDataFlow(context: Context) {
        val dialog = AppCustomDialog(
            context = context,
            title = "Erase All Data",
            message = "WARNING: This will permanently delete all data from Firebase database collections. Are you sure?",
            positiveText = "Proceed",
            negativeText = "Cancel",
            onPositive = {
                showAdminCodeStep(context) {
                    showCountdownStep(context, "Confirm Erase (10s)", "Please wait before final erase confirmation.", 10) {
                        AppCustomDialog(
                            context = context,
                            title = "Final Erase Confirmation",
                            message = "Last chance. Hold button for 5 seconds to execute data wipe.",
                            positiveText = "Erase All Data",
                            negativeText = "Cancel",
                            requireHoldToConfirm = true,
                            holdTimerSeconds = 5,
                            onPositive = {
                                executeEraseAllData(context)
                            },
                            negativeIsPrimary = true
                        ).show()
                    }
                }
            },
            negativeIsPrimary = true
        )
        dialog.show()
    }

    fun showOfflineToggleFlow(context: Context, onConfirmed: (Boolean) -> Unit) {
        val currentState = OfflineManager.isOffline()
        val actionName = if (currentState) "Disable Offline Mode" else "Enable Offline Mode"
        val dialog = AppCustomDialog(
            context = context,
            title = actionName,
            message = "Are you sure you want to ${if (currentState) "disable" else "enable"} Offline Mode?",
            positiveText = "Proceed",
            negativeText = "Cancel",
            onPositive = {
                showAdminCodeStep(context) {
                    showCountdownStep(context, "Confirm Offline Mode (5s)", "Please wait 5 seconds.", 5) {
                        showCountdownStep(context, "Final Confirmation (15s)", "Please wait 15 seconds.", 15) {
                            val newState = !currentState
                            OfflineManager.setOffline(newState)
                            com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED = newState
                            onConfirmed(newState)
                        }
                    }
                }
            },
            negativeIsPrimary = true
        )
        dialog.show()
    }

    private fun showAdminCodeStep(context: Context, onVerified: () -> Unit) {
        val input = EditText(context).apply {
            hint = "A-00000000"
            setPadding(32, 24, 32, 24)
            setTextColor(context.getColor(R.color.text_primary))
            setHintTextColor(context.getColor(R.color.text_secondary))
        }

        val dialog = AppCustomDialog(
            context = context,
            title = "Admin Authorization Required",
            message = "Enter Admin Code to confirm action:",
            positiveText = "Verify",
            negativeText = "Cancel",
            onPositive = {
                val code = input.text.toString().trim().uppercase()
                if (!code.startsWith("A-")) {
                    Toast.makeText(context, "Invalid admin code format", Toast.LENGTH_SHORT).show()
                    return@AppCustomDialog
                }
                FirebaseClient.getRecord(
                    Constants.COLLECTION_SYSTEM,
                    Constants.DOC_ACTIVATION_CODES,
                    onSuccess = { doc ->
                        val adminCode = doc.get("adminCode")?.asString
                        if (adminCode.isNullOrBlank() || code != adminCode) {
                            Toast.makeText(context, "Admin code is incorrect", Toast.LENGTH_SHORT).show()
                            return@getRecord
                        }
                        val uid = SessionManager.currentUserId(context)
                        if (uid.isNullOrBlank()) {
                            Toast.makeText(context, "No active user session", Toast.LENGTH_SHORT).show()
                            return@getRecord
                        }
                        FirebaseClient.updateRecord(
                            Constants.COLLECTION_USERS,
                            uid,
                            mapOf("isAdmin" to true, "isModerator" to false, "isBloxysUnlimited" to true),
                            onSuccess = {
                                SessionManager.clearCache(context)
                                onVerified()
                            },
                            onError = {
                                Toast.makeText(context, "Admin authorization could not be saved", Toast.LENGTH_LONG).show()
                            }
                        )
                    },
                    onError = {
                        Toast.makeText(context, "Could not verify admin code. Check the connection and try again.", Toast.LENGTH_LONG).show()
                    }
                )
            },
            negativeIsPrimary = true
        )
        dialog.customView = input
        dialog.show()
    }

    private fun showCountdownStep(context: Context, title: String, message: String, seconds: Int, onComplete: () -> Unit) {
        val dialog = AppCustomDialog(
            context = context,
            title = title,
            message = "$message\n\nContinuing in ${seconds}s...",
            positiveText = "Continue",
            negativeText = "Cancel",
            onPositive = {
                onComplete()
            },
            negativeIsPrimary = true
        )

        dialog.show()
        val btnPos = dialog.findViewById<Button>(R.id.btnCustomDialogPositive)
        val tvMsg = dialog.findViewById<TextView>(R.id.tvCustomDialogMessage)
        btnPos?.isEnabled = false

        val timer = object : CountDownTimer((seconds * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val rem = (millisUntilFinished / 1000).toInt() + 1
                tvMsg?.text = "$message\n\nContinuing in ${rem}s..."
            }

            override fun onFinish() {
                tvMsg?.text = message
                btnPos?.isEnabled = true
            }
        }
        timer.start()
        dialog.setOnDismissListener { timer.cancel() }
    }

    private fun executeEraseAllData(context: Context) {
        val collections = listOf(
            Constants.COLLECTION_USERS,
            Constants.COLLECTION_GAMES,
            Constants.COLLECTION_WORLDS,
            Constants.COLLECTION_SERVERS,
            Constants.COLLECTION_FRIENDS,
            Constants.COLLECTION_FRIEND_REQUESTS,
            Constants.COLLECTION_MESSAGES,
            Constants.COLLECTION_NOTIFICATIONS,
            Constants.COLLECTION_ANNOUNCEMENTS,
            Constants.COLLECTION_REPORTS,
            Constants.COLLECTION_BLOCKS,
            Constants.COLLECTION_PROMOS,
            Constants.COLLECTION_SHOP_ITEMS,
            Constants.COLLECTION_GAME_PASSES,
            Constants.COLLECTION_DEV_PRODUCTS,
            Constants.COLLECTION_ACHIEVEMENTS,
            Constants.COLLECTION_GROUPS,
            Constants.COLLECTION_GROUP_ROLES,
            Constants.COLLECTION_GROUP_MEMBERS,
            Constants.COLLECTION_GROUP_REQUESTS
        )

        for (col in collections) {
            FirebaseClient.getRecordsList(col, onSuccess = { items ->
                for (item in items) {
                    val id = item.get("id")?.asString ?: continue
                    FirebaseClient.deleteRecord(col, id, {}, {})
                }
            }, onError = {})
        }
    }
}
