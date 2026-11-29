package com.bloxenix.player.ui.chat

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.ChatMessage
import com.bloxenix.player.ui.custom.AppCustomDialog

class ChatDialog : DialogFragment() {

    private lateinit var serverId: String
    private lateinit var ownUserId: String
    private var initialDirectUserId: String? = null

    private val tabs = mutableMapOf<String?, MutableList<ChatMessage>>()
    private var activeTabUserId: String? = null

    private lateinit var rvMessages: RecyclerView
    private lateinit var adapter: ChatMessageAdapter
    private lateinit var etMessage: EditText
    private lateinit var layoutTabs: LinearLayout

    companion object {
        fun newInstance(serverId: String, ownUserId: String, directUserId: String? = null): ChatDialog {
            return ChatDialog().apply {
                arguments = Bundle().apply {
                    putString("server_id", serverId)
                    putString("own_user_id", ownUserId)
                    putString("direct_user_id", directUserId)
                }
            }
        }

        fun newDirectInstance(ownUserId: String, directUserId: String): ChatDialog {
            return newInstance("", ownUserId, directUserId)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        serverId = arguments?.getString("server_id") ?: ""
        ownUserId = arguments?.getString("own_user_id") ?: ""
        initialDirectUserId = arguments?.getString("direct_user_id")

        val view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_chat, null)
        rvMessages = view.findViewById(R.id.rvChatMessages)
        etMessage = view.findViewById(R.id.etChatMessage)
        layoutTabs = view.findViewById(R.id.chatTabsContainer)
        val btnSend = view.findViewById<android.view.View>(R.id.btnSendChat)

        btnSend.setOnClickListener { sendMessage() }

        rvMessages.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        adapter = ChatMessageAdapter { msg -> openPlayerCard(msg.senderId, msg.senderNickname) }
        rvMessages.adapter = adapter

        tabs[null] = mutableListOf()
        if (serverId.isNotEmpty()) {
            listenServerChat()
        }

        initialDirectUserId?.let { directUserId ->
            tabs[directUserId] = mutableListOf()
            listenPrivateChat(directUserId)
            activeTabUserId = directUserId
        }

        renderTabs()
        refreshMessages()

        val dialog = AppCustomDialog(
            context = requireContext(),
            title = "Chat",
            message = null,
            positiveText = "Close",
            onPositive = {}
        )
        dialog.customView = view
        return dialog
    }

    private fun listenServerChat() {
        FirebaseClient.getRecordsList(
            collection = "messages",
            filter = "serverId = '$serverId'",
            sort = "timestamp",
            onSuccess = { items ->
                // The shared filter helper supports OR conditions, not SQL-style AND.
                // Fetch this server's messages first, then exclude private records locally.
                val list = items.mapNotNull { item ->
                    runCatching { FirebaseClient.gson.fromJson(item, ChatMessage::class.java) }.getOrNull()
                }.filter { !it.isPrivate && it.serverId == serverId }
                tabs[null] = list.toMutableList()
                if (activeTabUserId == null) refreshMessages()
            },
            onError = { error ->
                android.widget.Toast.makeText(requireContext(), error, android.widget.Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun listenPrivateChat(otherUserId: String) {
        val chatKey = privateChatKey(ownUserId, otherUserId)
        FirebaseClient.getRecordsList(
            collection = "direct_messages",
            filter = "chatKey = '$chatKey'",
            sort = "timestamp",
            onSuccess = { items ->
                val list = items.mapNotNull { FirebaseClient.gson.fromJson(it, ChatMessage::class.java) }
                tabs[otherUserId] = list.toMutableList()
                if (activeTabUserId == otherUserId) refreshMessages()
            },
            onError = {}
        )
    }

    private fun privateChatKey(a: String, b: String): String =
        listOf(a, b).sorted().joinToString("_")

    private fun sendMessage() {
        val text = etMessage.text.toString().trim()
        if (text.isEmpty()) return

        com.bloxenix.player.data.session.SessionManager.getCurrentUserProfile { user ->
            val isPriv = activeTabUserId != null
            val messageMap = mapOf(
                "senderId" to ownUserId,
                "senderNickname" to (user?.nickname ?: "Player"),
                "text" to text,
                "timestamp" to System.currentTimeMillis(),
                "isPrivate" to isPriv,
                "recipientId" to (activeTabUserId ?: ""),
                "serverId" to serverId,
                "chatKey" to if (isPriv) privateChatKey(ownUserId, activeTabUserId!!) else ""
            )

            if (isPriv) {
                com.bloxenix.player.data.supabase.SupabaseClient.sendDirectMessage(
                    requireContext(),
                    activeTabUserId!!,
                    text,
                    onSuccess = {
                        etMessage.setText("")
                        listenPrivateChat(activeTabUserId!!)
                    },
                    onError = { error ->
                        android.widget.Toast.makeText(requireContext(), error, android.widget.Toast.LENGTH_LONG).show()
                    }
                )
            } else {
                FirebaseClient.createRecord("messages", messageMap, {
                    etMessage.setText("")
                    listenServerChat()
                }, { error ->
                    android.widget.Toast.makeText(requireContext(), error, android.widget.Toast.LENGTH_LONG).show()
                })
            }
        }
    }

    private fun openPlayerCard(userId: String, nickname: String) {
        AppCustomDialog(
            context = requireContext(),
            title = nickname,
            message = "Player profile options:",
            positiveText = "Send message",
            negativeText = "Close",
            onPositive = { openPrivateTab(userId, nickname) }
        ).show()
    }

    private fun openPrivateTab(userId: String, nickname: String) {
        if (!tabs.containsKey(userId)) {
            tabs[userId] = mutableListOf()
            listenPrivateChat(userId)
        }
        activeTabUserId = userId
        renderTabs()
        refreshMessages()
    }

    private fun renderTabs() {
        layoutTabs.removeAllViews()
        for (userId in tabs.keys) {
            val tv = TextView(requireContext())
            tv.text = if (userId == null) "Server" else "Private"
            tv.setPadding(16, 8, 16, 8)
            tv.setTextColor(if (activeTabUserId == userId) requireContext().getColor(R.color.text_primary) else requireContext().getColor(R.color.text_secondary))
            tv.setOnClickListener {
                activeTabUserId = userId
                renderTabs()
                refreshMessages()
            }
            layoutTabs.addView(tv)
        }
    }

    private fun refreshMessages() {
        val list = tabs[activeTabUserId] ?: emptyList()
        adapter.submitList(list.toList()) {
            if (list.isNotEmpty()) {
                rvMessages.scrollToPosition(list.size - 1)
            }
        }
    }
}
