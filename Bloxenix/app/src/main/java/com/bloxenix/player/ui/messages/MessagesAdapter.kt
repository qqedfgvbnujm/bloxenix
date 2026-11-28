package com.bloxenix.player.ui.messages

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.ChatSummary
import com.bumptech.glide.Glide
import de.hdodenhof.circleimageview.CircleImageView

class MessagesAdapter(
    private var chats: List<ChatSummary>,
    private val onClick: (ChatSummary) -> Unit
) : RecyclerView.Adapter<MessagesAdapter.ChatViewHolder>() {

    inner class ChatViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val avatar: CircleImageView = view.findViewById(R.id.ivChatAvatar)
        val nickname: TextView = view.findViewById(R.id.tvChatNickname)
        val lastMessage: TextView = view.findViewById(R.id.tvChatLastMessage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_message_chat, parent, false)
        return ChatViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val chat = chats[position]
        holder.nickname.text = chat.otherNickname
        holder.lastMessage.text = chat.lastMessage
        Glide.with(holder.itemView.context).load(chat.otherAvatarUrl).into(holder.avatar)
        holder.itemView.setOnClickListener { onClick(chat) }
    }

    override fun getItemCount(): Int = chats.size

    fun submitList(newChats: List<ChatSummary>) {
        chats = newChats
        notifyDataSetChanged()
    }
}