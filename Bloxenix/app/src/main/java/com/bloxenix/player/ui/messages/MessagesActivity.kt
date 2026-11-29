package com.bloxenix.player.ui.messages

import android.os.Bundle
import android.widget.ImageButton
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.asDateMillis
import com.bloxenix.player.data.firebase.safeGetAsJsonArray
import com.bloxenix.player.data.model.ChatSummary
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.chat.ChatDialog
import com.bloxenix.player.util.Constants

class MessagesActivity : BaseActivity() {

    private lateinit var rvMessages: RecyclerView
    private lateinit var adapter: MessagesAdapter
    private val chatList = mutableListOf<ChatSummary>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_messages)

        findViewById<ImageButton>(R.id.btnCloseMessages)?.setOnClickListener { finish() }

        rvMessages = findViewById(R.id.rvMessages)
        rvMessages.layoutManager = LinearLayoutManager(this)
        adapter = MessagesAdapter(chatList) { chat ->
            openChat(chat)
        }
        rvMessages.adapter = adapter

        loadChats()
    }

    private fun loadChats() {
        val uid = SessionManager.currentUserId() ?: return

        FirebaseClient.getRecord(Constants.COLLECTION_USERS, uid, { doc ->
            val friendIds = doc.safeGetAsJsonArray("friendIds")
            if (friendIds.isEmpty()) return@getRecord

            chatList.clear()
            var remaining = friendIds.size

            for (friendId in friendIds) {
                val chatKey = listOf(uid, friendId).sorted().joinToString("_")
                FirebaseClient.getRecordsList(
                    collection = "direct_messages",
                    filter = "chatKey = '$chatKey'",
                    sort = "-timestamp",
                    perPage = 1,
                    onSuccess = { items ->
                        val lastMsg = items.firstOrNull()
                        val text = lastMsg?.get("text")?.asString ?: ""
                        val timestamp = lastMsg?.get("timestamp")?.asDateMillis() ?: 0L

                        FirebaseClient.getRecord(Constants.COLLECTION_USERS, friendId, { friendDoc ->
                            val friend = FirebaseClient.gson.fromJson(friendDoc, User::class.java)
                            chatList.add(
                                ChatSummary(
                                    otherUserId = friendId,
                                    otherNickname = friend?.nickname ?: "",
                                    otherAvatarUrl = friend?.avatarUrl ?: "",
                                    lastMessage = text,
                                    lastTimestamp = timestamp
                                )
                            )
                            remaining--
                            if (remaining == 0) {
                                chatList.sortByDescending { it.lastTimestamp }
                                adapter.submitList(chatList)
                            }
                        }, {
                            remaining--
                            if (remaining == 0) adapter.submitList(chatList)
                        })
                    },
                    onError = {
                        remaining--
                        if (remaining == 0) adapter.submitList(chatList)
                    }
                )
            }
        }, {})
    }

    private fun openChat(chat: ChatSummary) {
        val uid = SessionManager.currentUserId() ?: return
        ChatDialog.newDirectInstance(uid, chat.otherUserId).show(supportFragmentManager, "dm")
    }
}
