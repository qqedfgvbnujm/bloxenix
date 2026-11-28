package com.bloxenix.player.ui.servers

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Server

class ServerAdapter(
    private var servers: List<Server>,
    private val friendIds: List<String>,
    private val onServerClick: (Server) -> Unit
) : RecyclerView.Adapter<ServerAdapter.ServerViewHolder>() {

    inner class ServerViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvBadge: TextView = view.findViewById(R.id.tvServerBadge)
        val tvPlayers: TextView = view.findViewById(R.id.tvServerPlayers)
        val progressFill: ProgressBar = view.findViewById(R.id.progressServerFill)
        val tvFriends: TextView = view.findViewById(R.id.tvFriendsPlaying)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ServerViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_server_card, parent, false)
        return ServerViewHolder(view)
    }

    override fun onBindViewHolder(holder: ServerViewHolder, position: Int) {
        val server = servers[position]
        val context = holder.itemView.context

        if (server.isPrivate) {
            holder.tvBadge.text = "Private"
            holder.tvBadge.setBackgroundColor(context.getColor(R.color.badge_private))
        } else {
            holder.tvBadge.text = "Public"
            holder.tvBadge.setBackgroundColor(context.getColor(R.color.badge_public))
        }

        holder.tvPlayers.text = "${server.currentPlayers}/${server.maxPlayers}"
        holder.progressFill.max = server.maxPlayers
        holder.progressFill.progress = server.currentPlayers

        val hasFriends = server.playerIds.any { it in friendIds }
        holder.tvFriends.visibility = if (hasFriends) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener { onServerClick(server) }
    }

    override fun getItemCount(): Int = servers.size

    fun submitList(newServers: List<Server>) {
        servers = newServers
        notifyDataSetChanged()
    }
}