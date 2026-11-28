package com.bloxenix.player.ui.gameplay

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.User

class PeopleHereAdapter(
    private var players: List<User>,
    private var speakingUserIds: Set<String> = emptySet(),
    private val onReport: (User) -> Unit,
    private val onBlock: (User) -> Unit
) : RecyclerView.Adapter<PeopleHereAdapter.PersonViewHolder>() {

    inner class PersonViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val tvNickname: TextView = view.findViewById(R.id.tvPersonNickname)
        val tvUsername: TextView = view.findViewById(R.id.tvPersonUsername)
        val ivSpeaking: android.widget.ImageView = view.findViewById(R.id.ivPersonSpeaking)
        val btnReport: ImageButton = view.findViewById(R.id.btnPersonReport)
        val btnBlock: ImageButton = view.findViewById(R.id.btnPersonBlock)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PersonViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_person_here, parent, false)
        return PersonViewHolder(view)
    }

    override fun onBindViewHolder(holder: PersonViewHolder, position: Int) {
        val user = players[position]
        holder.tvNickname.text = user.nickname
        holder.tvUsername.text = "@${user.username}"
        holder.ivSpeaking.visibility = if (speakingUserIds.contains(user.id)) android.view.View.VISIBLE else android.view.View.GONE
        holder.btnReport.setOnClickListener { onReport(user) }
        holder.btnBlock.setOnClickListener { onBlock(user) }
    }

    override fun getItemCount(): Int = players.size

    fun submitList(newPlayers: List<User>, newSpeakingUserIds: Set<String> = speakingUserIds) {
        players = newPlayers
        speakingUserIds = newSpeakingUserIds
        notifyDataSetChanged()
    }
}