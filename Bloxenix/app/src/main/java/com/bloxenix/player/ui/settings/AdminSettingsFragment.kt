package com.bloxenix.player.ui.settings

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.repository.UserManagementRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.data.supabase.SupabaseClient
import com.bloxenix.player.ui.admin.UserManagementAdapter
import com.bloxenix.player.util.Constants

class AdminSettingsFragment : Fragment() {

    private lateinit var adapter: UserManagementAdapter
    private lateinit var actionLogAdapter: com.bloxenix.player.ui.admin.AdminActionLogAdapter
    private var searchByUsername = true
    private var currentUserIsModerator = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_admin_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.let { act -> com.bloxenix.player.util.ThemeManager.applyToActivity(act) }

        val switchInvincibility = view.findViewById<Switch>(R.id.switchInvincibility)
        switchInvincibility.setOnCheckedChangeListener { _, checked ->
            val uid = SessionManager.currentUserId() ?: return@setOnCheckedChangeListener
            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("invincible" to checked), {}, {})
        }

        view.findViewById<Button>(R.id.btnGroqApiKey).setOnClickListener { showGroqKeyDialog() }
        view.findViewById<Button>(R.id.btnViewReports).setOnClickListener {
            startActivity(android.content.Intent(requireContext(), com.bloxenix.player.ui.admin.ReportsListActivity::class.java))
        }
        view.findViewById<Button>(R.id.btnEraseAllData).setOnClickListener {
            com.bloxenix.player.util.AdminConfirmationHelper.showEraseAllDataFlow(requireContext())
        }
        view.findViewById<Button>(R.id.btnTestConnections).setOnClickListener {
            showConnectionTestDialog()
        }

        val btnAiProvider = view.findViewById<Button>(R.id.btnAiProvider)
        if (btnAiProvider != null) {
            updateAiProviderButtonText(btnAiProvider)
            btnAiProvider.setOnClickListener {
                showAiProviderDialog(btnAiProvider)
            }
        }

        val switchWatermark = view.findViewById<Switch>(R.id.switchAppWatermark)
        val etWatermarkText = view.findViewById<EditText>(R.id.etWatermarkText)

        val adminPrefs = requireContext().getSharedPreferences("bloxenix_admin_prefs", Context.MODE_PRIVATE)
        val curWmEnabled = adminPrefs.getBoolean("wm_enabled", true)
        val curWmText = adminPrefs.getString("wm_text", "BLOXENIX BETA") ?: "BLOXENIX BETA"

        switchWatermark?.isChecked = curWmEnabled
        etWatermarkText?.setText(curWmText)

        fun saveWatermarkConfig(enabled: Boolean, text: String) {
            val finalText = text.trim().ifEmpty { "BLOXENIX BETA" }
            adminPrefs.edit().putBoolean("wm_enabled", enabled).putString("wm_text", finalText).apply()
            com.bloxenix.player.data.DatabaseManager.updateSystemConfig(
                requireContext(),
                watermarkEnabled = enabled,
                watermarkText = finalText
            )
        }

        switchWatermark?.setOnCheckedChangeListener { _, checked ->
            saveWatermarkConfig(checked, etWatermarkText?.text?.toString() ?: "BLOXENIX BETA")
        }

        etWatermarkText?.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                saveWatermarkConfig(switchWatermark?.isChecked == true, s?.toString() ?: "BLOXENIX BETA")
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        val etAnnouncement = view.findViewById<EditText>(R.id.etAnnouncement)
        view.findViewById<Button>(R.id.btnSendAnnouncement).setOnClickListener {
            val text = etAnnouncement.text.toString().trim()
            if (text.isNotEmpty()) {
                sendGlobalAnnouncement(text)
                etAnnouncement.setText("")
            }
        }

        val rv = view.findViewById<RecyclerView>(R.id.rvAdminUsers)
        rv.layoutManager = LinearLayoutManager(requireContext())
        val currentUser = SessionManager.getCachedUser()
        val isModerator = currentUser?.let { it.isModerator && !it.isAdmin } == true
        currentUserIsModerator = isModerator
        adapter = UserManagementAdapter(
            users = emptyList(),
            isModerator = isModerator,
            onFreeze = { user -> toggleFreeze(user) },
            onDeleteUser = { user -> confirmDeleteUser(user) },
            onBan = { user -> showBanDialog(user) },
            onToggleModerator = { user -> toggleModerator(user) },
            onLoginAsUser = { targetUser ->
                val currentAdminUid = SessionManager.currentUserId(requireContext())
                if (currentAdminUid != null) {
                    SessionManager.startImpersonating(requireContext(), currentAdminUid, targetUser.id)
                    val intent = android.content.Intent(requireContext(), com.bloxenix.player.ui.main.MainActivity::class.java)
                    intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
            },
            onToggleVerify = { user -> toggleVerify(user) },
            onToggleAppSupporter = { user -> toggleAppSupporter(user) }
        )
        rv.adapter = adapter

        val actionLogsView = view.findViewById<RecyclerView>(R.id.rvAdminActionLogs)
        actionLogsView.layoutManager = LinearLayoutManager(requireContext())
        actionLogAdapter = com.bloxenix.player.ui.admin.AdminActionLogAdapter(
            actions = emptyList(),
            isModerator = isModerator,
            onReverse = { actionId -> confirmReverseAction(actionId) }
        )
        actionLogsView.adapter = actionLogAdapter

        loadUsers("")
        loadActionLogs()

        view.findViewById<EditText>(R.id.etUserSearch).setOnEditorActionListener { tv, _, _ ->
            loadUsers(tv.text.toString())
            true
        }

        view.findViewById<ImageButton>(R.id.btnUserFilter).setOnClickListener { showFilterDialog(view) }
    }

    private fun loadUsers(query: String) {
        UserManagementRepository.searchUsers(
            query, searchByUsername,
            onSuccess = { users ->
                adapter.submitList(users)
                view?.findViewById<TextView>(R.id.tvUserCount)?.text = "${users.size} users"
            },
            onError = { }
        )
    }


    private fun loadActionLogs() {
        val since = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date(System.currentTimeMillis() - 24L * 60L * 60L * 1000L))
        SupabaseClient.getRecordsList(
            context = requireContext(),
            collectionId = "admin_action_logs",
            onSuccess = { actions -> actionLogAdapter.submitList(actions) },
            onError = { error ->
                activity?.runOnUiThread {
                    Toast.makeText(requireContext(), "Action log unavailable: $error", Toast.LENGTH_LONG).show()
                }
            },
            filter = "created_at >= $since",
            sort = "-created_at",
            perPage = 100
        )
    }

    private fun confirmReverseAction(actionId: String) {
        android.app.AlertDialog.Builder(requireContext())
            .setTitle("Reverse action?")
            .setMessage("This will restore the previous value for the affected account. The reversal will also be recorded.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reverse") { _, _ ->
                SupabaseClient.reverseAdminAction(
                    context = requireContext(),
                    actionId = actionId,
                    onSuccess = {
                        activity?.runOnUiThread {
                            Toast.makeText(requireContext(), "Action reversed", Toast.LENGTH_SHORT).show()
                            loadActionLogs()
                            loadUsers("")
                        }
                    },
                    onError = { error ->
                        activity?.runOnUiThread {
                            Toast.makeText(requireContext(), "Could not reverse action: $error", Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
            .show()
    }

    private fun showManagementError(message: String) {
        activity?.runOnUiThread {
            context?.let {
                Toast.makeText(it, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun toggleFreeze(user: User) {
        UserManagementRepository.toggleFreeze(
            user.id,
            !user.isFrozen,
            onComplete = { loadUsers(""); loadActionLogs() },
            onError = { showManagementError("Could not change freeze status: $it") }
        )
    }

    private fun toggleVerify(user: User) {
        UserManagementRepository.toggleVerified(
            user.id,
            !user.verified,
            onComplete = { loadUsers(""); loadActionLogs() },
            onError = { showManagementError("Could not change verification: $it") }
        )
    }

    private fun toggleAppSupporter(user: User) {
        UserManagementRepository.toggleAppSupporter(
            user.id,
            !user.isAppSupporter,
            onComplete = { loadUsers(""); loadActionLogs() },
            onError = { showManagementError("Could not change supporter status: $it") }
        )
    }

    private fun confirmDeleteUser(user: User) {
        com.bloxenix.player.ui.custom.AppCustomDialog(
            context = requireContext(),
            title = "Delete User (Warning 1/2)",
            message = "Permanently delete the account and its linked profile for ${user.nickname} (@${user.username})? This cannot be undone.",
            positiveText = "Next",
            negativeText = "Cancel",
            onPositive = {
                com.bloxenix.player.ui.custom.AppCustomDialog(
                    context = requireContext(),
                    title = "FINAL WARNING (2/2)",
                    message = "Confirm PERMANENT deletion of ${user.nickname}. This action CANNOT be undone!",
                    positiveText = "Delete User",
                    negativeText = "Cancel",
                    requireHoldToConfirm = true,
                    holdTimerSeconds = 5,
                    onPositive = {
                        UserManagementRepository.deleteUser(
                            user.id,
                            onComplete = { loadUsers(""); loadActionLogs() },
                            onError = { error ->
                                activity?.runOnUiThread {
                                    Toast.makeText(requireContext(), "Account deletion failed: $error", Toast.LENGTH_LONG).show()
                                }
                            }
                        )
                    }
                ).show()
            }
        ).show()
    }

    private fun toggleModerator(user: User) {
        UserManagementRepository.toggleModerator(
            user.id,
            !user.isModerator,
            onComplete = { loadUsers(""); loadActionLogs() },
            onError = { showManagementError("Could not change moderator role: $it") }
        )
    }

    private fun sendGlobalAnnouncement(text: String) {
        val announcement = mapOf(
            "text" to text,
            "createdAt" to System.currentTimeMillis()
        )
        FirebaseClient.createRecord(Constants.COLLECTION_ANNOUNCEMENTS, announcement, {}, {})
    }

    private fun showGroqKeyDialog() {
        val input = EditText(requireContext()).apply {
            hint = "gsk_..."
            setPadding(32, 24, 32, 24)
            setSingleLine(true)
        }

        com.bloxenix.player.util.GroqKeyManager.syncGroqKeyFromCloud(requireContext()) { currentKey ->
            activity?.runOnUiThread {
                input.setText(currentKey)
            }
        }

        com.bloxenix.player.ui.custom.AppCustomDialog(
            context = requireContext(),
            title = "Set Groq API Key",
            message = "Enter Groq API key for BxAI (starts with gsk_):",
            positiveText = "Save to Cloud",
            negativeText = "Cancel",
            onPositive = {
                val key = input.text.toString().trim()
                if (key.isNotEmpty()) {
                    com.bloxenix.player.util.GroqKeyManager.saveGroqKeyToCloud(
                        requireContext(),
                        key,
                        onSuccess = {
                            activity?.runOnUiThread {
                                Toast.makeText(requireContext(), "Groq API Key saved to cloud!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onError = { err ->
                            activity?.runOnUiThread {
                                Toast.makeText(requireContext(), "Failed to save to cloud: $err", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
            }
        ).apply { customView = input }.show()
    }

    private fun showFilterDialog(anchor: View) {
        val options = listOf(
            "Search by Username" to {
                searchByUsername = true
                anchor.findViewById<EditText>(R.id.etUserSearch)?.hint = "Search by username"
            },
            "Search by Display Name" to {
                searchByUsername = false
                anchor.findViewById<EditText>(R.id.etUserSearch)?.hint = "Search by display name"
            }
        )
        com.bloxenix.player.ui.custom.CustomMenuDialog(requireContext(), "Search Filter", options).show()
    }

    private fun showBanDialog(user: User) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_ban_user, null)
        val spinnerDuration = dialogView.findViewById<TextView>(R.id.spinnerBanDuration)
        val btnConfirm = dialogView.findViewById<Button>(R.id.btnConfirmBan)

        var selectedDuration = "6 hours"
        spinnerDuration.text = selectedDuration

        spinnerDuration.setOnClickListener {
            val durations = listOf("Warning", "6 hours", "12 hours", "1 day", "2 days", "3 days", "1 week", "2 weeks", "1 month", "2 months", "3 months", "6 months", "Account deletion").filterNot { currentUserIsModerator && it == "Account deletion" }
            val options = durations.map { d ->
                d to {
                    selectedDuration = d
                    spinnerDuration.text = d
                }
            }
            com.bloxenix.player.ui.custom.CustomMenuDialog(requireContext(), "Select Ban Duration", options).show()
        }

        val dialog = com.bloxenix.player.ui.custom.AppCustomDialog(
            context = requireContext(),
            title = "Ban ${user.nickname}",
            message = null,
            positiveText = "Close",
            onPositive = {}
        )
        dialog.customView = dialogView

        btnConfirm.setOnClickListener {
            val reason = dialogView.findViewById<EditText>(R.id.etBanReason).text.toString().trim()
            if (reason.isEmpty()) return@setOnClickListener

            UserManagementRepository.banUser(
                user.id,
                selectedDuration,
                reason,
                dialogView.findViewById<EditText>(R.id.etBanComment).text.toString().trim(),
                onComplete = {
                    dialog.dismiss()
                    loadUsers("")
                    loadActionLogs()
                },
                onError = { error ->
                    activity?.runOnUiThread {
                        Toast.makeText(requireContext(), "Moderation action failed: $error", Toast.LENGTH_LONG).show()
                    }
                }
            )
        }

        dialog.show()
    }

    private fun showConnectionTestDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            gravity = android.view.Gravity.CENTER
        }

        val tvStatus = TextView(requireContext()).apply {
            text = "Status: Ready to test Supabase"
            setTextColor(requireContext().getColor(R.color.text_secondary))
            textSize = 14f
            gravity = android.view.Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }
        layout.addView(tvStatus)

        val button = Button(requireContext()).apply {
            text = "Test Supabase Connection"
            setOnClickListener {
                tvStatus.text = "Testing Supabase..."
                val started = System.currentTimeMillis()
                SupabaseClient.getRecordsList(
                    context = requireContext(),
                    collectionId = Constants.COLLECTION_USERS,
                    onSuccess = {
                        tvStatus.text = "Supabase connected (\${System.currentTimeMillis() - started}ms)"
                        tvStatus.setTextColor(requireContext().getColor(R.color.online_green))
                    },
                    onError = { error ->
                        tvStatus.text = "Supabase error: \$error"
                        tvStatus.setTextColor(requireContext().getColor(R.color.error_red))
                    }
                )
            }
        }
        layout.addView(button)

        com.bloxenix.player.ui.custom.AppCustomDialog(
            context = requireContext(),
            title = "Database Connection Diagnostics",
            message = null,
            positiveText = "Close",
            onPositive = {}
        ).apply { customView = layout }.show()
    }

    private fun updateAiProviderButtonText(btn: Button) {
        val current = com.bloxenix.player.data.DatabaseManager.getActiveAiProvider(requireContext())
        btn.text = "AI Provider: $current"
    }

    private fun showAiProviderDialog(btn: Button) {
        val options = listOf(
            "Groq AI (BxAI / Default)" to {
                com.bloxenix.player.data.DatabaseManager.updateSystemConfig(requireContext(), aiProviderName = "Groq AI (BxAI)") {
                    updateAiProviderButtonText(btn)
                    Toast.makeText(requireContext(), "AI Provider set to Groq AI (synced to system_config)", Toast.LENGTH_SHORT).show()
                }
            },
            "OpenAI (ChatGPT)" to {
                com.bloxenix.player.data.DatabaseManager.updateSystemConfig(requireContext(), aiProviderName = "OpenAI (ChatGPT)") {
                    updateAiProviderButtonText(btn)
                    Toast.makeText(requireContext(), "AI Provider set to OpenAI (synced to system_config)", Toast.LENGTH_SHORT).show()
                }
            },
            "Google Gemini" to {
                com.bloxenix.player.data.DatabaseManager.updateSystemConfig(requireContext(), aiProviderName = "Google Gemini") {
                    updateAiProviderButtonText(btn)
                    Toast.makeText(requireContext(), "AI Provider set to Google Gemini (synced to system_config)", Toast.LENGTH_SHORT).show()
                }
            },
            "Local BxAI (Offline)" to {
                com.bloxenix.player.data.DatabaseManager.updateSystemConfig(requireContext(), aiProviderName = "Local BxAI (Offline)") {
                    updateAiProviderButtonText(btn)
                    Toast.makeText(requireContext(), "AI Provider set to Local BxAI (synced to system_config)", Toast.LENGTH_SHORT).show()
                }
            }
        )
        com.bloxenix.player.ui.custom.CustomMenuDialog(requireContext(), "Select AI Provider", options).show()
    }

}
