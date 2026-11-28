package com.bloxenix.player.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bloxenix.player.util.Constants

class PrivacySettingsFragment : Fragment() {

    private val permOptions = listOf("Everyone", "Friends Only", "No One")
    private val friendReqOptions = listOf("Everyone", "No One")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_privacy_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.let { act -> com.bloxenix.player.util.ThemeManager.applyToActivity(act) }

        val switchPrivate = view.findViewById<Switch>(R.id.switchPrivateAccount)
        val switchOnline = view.findViewById<Switch>(R.id.switchOnlineStatus)
        val switchGameActivity = view.findViewById<Switch>(R.id.switchGameActivity)

        val tvFriendReq = view.findViewById<TextView>(R.id.spinnerFriendReqPerm)
        val tvInGameChat = view.findViewById<TextView>(R.id.spinnerInGameChatPerm)
        val tvVipServer = view.findViewById<TextView>(R.id.spinnerVipServerPerm)

        val prefs = requireContext().getSharedPreferences("bloxenix_privacy_settings", Context.MODE_PRIVATE)

        switchOnline?.isChecked = prefs.getBoolean("showOnlineStatus", true)
        switchGameActivity?.isChecked = prefs.getBoolean("showGameActivity", true)

        switchOnline?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("showOnlineStatus", checked).apply()
        }

        switchGameActivity?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("showGameActivity", checked).apply()
        }

        var curFriendReq = prefs.getString("friendReqPerm", "Everyone") ?: "Everyone"
        if (curFriendReq == "Friends Only") {
            curFriendReq = "Everyone"
            prefs.edit().putString("friendReqPerm", "Everyone").apply()
        }
        val curInGameChat = prefs.getString("inGameChatPerm", "Everyone") ?: "Everyone"
        val curVipServer = prefs.getString("vipServerPerm", "Friends Only") ?: "Friends Only"

        tvFriendReq?.text = curFriendReq
        tvInGameChat?.text = curInGameChat
        tvVipServer?.text = curVipServer

        tvFriendReq?.setOnClickListener {
            val options = friendReqOptions.map { opt ->
                opt to {
                    tvFriendReq.text = opt
                    prefs.edit().putString("friendReqPerm", opt).apply()
                }
            }
            CustomMenuDialog(requireContext(), "Friend Requests", options).show()
        }

        tvInGameChat?.setOnClickListener {
            val options = permOptions.map { opt ->
                opt to {
                    tvInGameChat.text = opt
                    prefs.edit().putString("inGameChatPerm", opt).apply()
                }
            }
            CustomMenuDialog(requireContext(), "In-Game Private Messages", options).show()
        }

        tvVipServer?.setOnClickListener {
            val options = permOptions.map { opt ->
                opt to {
                    tvVipServer.text = opt
                    prefs.edit().putString("vipServerPerm", opt).apply()
                }
            }
            CustomMenuDialog(requireContext(), "Private Server Invites", options).show()
        }

        SessionManager.getCurrentUserProfile { user ->
            switchPrivate?.isChecked = user?.isPrivateAccount == true
        }

        switchPrivate?.setOnCheckedChangeListener { _, checked ->
            val uid = SessionManager.currentUserId() ?: return@setOnCheckedChangeListener
            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("isPrivateAccount" to checked), { SessionManager.clearCache() }, {})
        }

        view.findViewById<Button>(R.id.btnFreezeAccount)?.setOnClickListener { confirmFreeze() }
        view.findViewById<Button>(R.id.btnDeleteAccount)?.setOnClickListener { startDeletionFlow() }
    }

    private fun confirmFreeze() {
        AppCustomDialog(
            context = requireContext(),
            title = "Freeze account",
            message = "Your account will be frozen and inaccessible until you contact support to unfreeze it. Continue?",
            positiveText = "Freeze",
            negativeText = "Cancel",
            onPositive = {
                val uid = SessionManager.currentUserId() ?: return@AppCustomDialog
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("isFrozen" to true), {
                    SessionManager.logOut(requireContext())
                    requireActivity().finishAffinity()
                }, {})
            }
        ).show()
    }

    private fun startDeletionFlow() {
        val intent = Intent(requireContext(), DeleteAccountStep1Activity::class.java)
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        activity?.let { act -> com.bloxenix.player.util.ThemeManager.applyToActivity(act) }
    }
}
