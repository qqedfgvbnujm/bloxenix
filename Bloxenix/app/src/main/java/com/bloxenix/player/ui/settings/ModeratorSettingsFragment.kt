package com.bloxenix.player.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.repository.UserManagementRepository
import com.bloxenix.player.ui.admin.UserManagementAdapter

class ModeratorSettingsFragment : Fragment() {

    private lateinit var adapter: UserManagementAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_admin_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.let { act -> com.bloxenix.player.util.ThemeManager.applyToActivity(act) }

        view.findViewById<Button>(R.id.btnViewReports).setOnClickListener {
            startActivity(android.content.Intent(requireContext(), com.bloxenix.player.ui.admin.ReportsListActivity::class.java))
        }

        val rv = view.findViewById<RecyclerView>(R.id.rvAdminUsers)
        rv.layoutManager = LinearLayoutManager(requireContext())
        adapter = UserManagementAdapter(
            users = emptyList(),
            isModerator = true,
            onFreeze = { },
            onDeleteUser = { },
            onBan = { user -> showBanDialog(user) },
            onToggleModerator = { },
            onLoginAsUser = { }
        )
        rv.adapter = adapter

        loadUsers("")
        view.findViewById<EditText>(R.id.etUserSearch).setOnEditorActionListener { tv, _, _ ->
            loadUsers(tv.text.toString())
            true
        }
    }

    private fun loadUsers(query: String) {
        UserManagementRepository.searchUsers(
            query, true,
            onSuccess = { users ->
                adapter.submitList(users)
            },
            onError = { }
        )
    }

    private fun showBanDialog(user: User) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_ban_user, null)
        val spinnerDuration = dialogView.findViewById<android.widget.TextView>(R.id.spinnerBanDuration)
        val etReason = dialogView.findViewById<EditText>(R.id.etBanReason)
        val etComment = dialogView.findViewById<EditText>(R.id.etBanComment)
        val btnConfirm = dialogView.findViewById<Button>(R.id.btnConfirmBan)

        var selectedDuration = "6 hours"
        spinnerDuration.text = selectedDuration

        spinnerDuration.setOnClickListener {
            val durations = listOf("Warning", "6 hours", "12 hours", "1 day", "2 days", "3 days", "1 week", "2 weeks", "1 month", "2 months", "3 months", "6 months", "Account deletion")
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
            val reason = etReason.text.toString().trim()
            if (reason.isEmpty()) return@setOnClickListener

            UserManagementRepository.banUser(
                user.id,
                selectedDuration,
                reason,
                etComment.text.toString().trim(),
                onComplete = {
                    dialog.dismiss()
                    loadUsers("")
                },
                onError = { error ->
                    android.widget.Toast.makeText(requireContext(), error, android.widget.Toast.LENGTH_LONG).show()
                }
            )
        }

        dialog.show()
    }
}
