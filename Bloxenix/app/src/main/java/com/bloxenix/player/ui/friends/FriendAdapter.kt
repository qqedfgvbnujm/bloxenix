package com.bloxenix.player.ui.friends

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.User
import com.bumptech.glide.Glide
import de.hdodenhof.circleimageview.CircleImageView

class FriendAdapter(
    private var friends: List<User>,
    private val onClick: (User) -> Unit
) : RecyclerView.Adapter<FriendAdapter.FriendViewHolder>() {

    class FriendViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val avatar: CircleImageView = view.findViewById(R.id.ivFriendAvatar)
        val nickname: TextView = view.findViewById(R.id.tvFriendNickname)
        val username: TextView = view.findViewById(R.id.tvFriendUsername)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FriendViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_friend_card, parent, false)
        return FriendViewHolder(view)
    }

    override fun onBindViewHolder(holder: FriendViewHolder, position: Int) {
        val friend = friends[position]
        holder.nickname.text = friend.nickname
        holder.username.text = "@${friend.username}"
        Glide.with(holder.itemView.context).load(friend.avatarUrl).into(holder.avatar)
        holder.itemView.setOnClickListener { onClick(friend) }
    }

    override fun getItemCount(): Int = friends.size

    fun submitList(newFriends: List<User>) {
        friends = newFriends
        notifyDataSetChanged()
    }
}