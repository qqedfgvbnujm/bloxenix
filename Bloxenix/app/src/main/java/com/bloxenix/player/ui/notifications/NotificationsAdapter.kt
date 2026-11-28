package com.bloxenix.player.ui.notifications

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.AppNotification
import java.text.SimpleDateFormat
import java.util.*

class NotificationsAdapter(
    private var notifications: List<AppNotification>,
    private val onClick: (AppNotification) -> Unit
) : RecyclerView.Adapter<NotificationsAdapter.NotifViewHolder>() {

    inner class NotifViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvNotifTitle)
        val body: TextView = view.findViewById(R.id.tvNotifBody)
        val date: TextView = view.findViewById(R.id.tvNotifDate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotifViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_notification, parent, false)
        return NotifViewHolder(view)
    }

    override fun onBindViewHolder(holder: NotifViewHolder, position: Int) {
        val n = notifications[position]
        holder.title.text = n.title
        holder.body.text = n.body
        val sdf = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
        holder.date.text = sdf.format(Date(n.createdAt))
        holder.itemView.alpha = if (n.read) 0.6f else 1f
        holder.itemView.setOnClickListener { onClick(n) }
    }

    override fun getItemCount(): Int = notifications.size

    fun submitList(newList: List<AppNotification>) {
        notifications = newList
        notifyDataSetChanged()
    }
}