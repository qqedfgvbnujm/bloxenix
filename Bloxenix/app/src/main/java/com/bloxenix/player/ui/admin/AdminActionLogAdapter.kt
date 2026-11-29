package com.bloxenix.player.ui.admin

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.google.gson.JsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class AdminActionLogAdapter(
    private var actions: List<JsonObject>,
    private val isModerator: Boolean,
    private val onReverse: (String) -> Unit
) : RecyclerView.Adapter<AdminActionLogAdapter.ActionViewHolder>() {

    class ActionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val actor: TextView = view.findViewById(R.id.tvActionActor)
        val role: TextView = view.findViewById(R.id.tvActionRole)
        val title: TextView = view.findViewById(R.id.tvActionTitle)
        val time: TextView = view.findViewById(R.id.tvActionTime)
        val reverse: Button = view.findViewById(R.id.btnReverseAction)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActionViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_admin_action_log, parent, false)
        return ActionViewHolder(view)
    }

    override fun onBindViewHolder(holder: ActionViewHolder, position: Int) {
        val item = actions[position]
        val id = item.get("id")?.asString.orEmpty()
        val actorName = item.get("actor_nickname")?.asString.orEmpty().ifBlank { "Unknown" }
        val actorRole = item.get("actor_role")?.asString.orEmpty()
        val title = item.get("title")?.asString.orEmpty()
        val createdAt = item.get("created_at")?.asString.orEmpty()
        val reversed = item.get("reversed_at")?.let { !it.isJsonNull && it.asString.isNotBlank() } ?: false
        val reversible = item.get("reversible")?.asBoolean == true

        holder.actor.text = actorName
        holder.role.text = actorRole
        holder.title.text = title
        holder.time.text = runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
            val date = parser.parse(createdAt)
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(date ?: Date())
        }.getOrDefault(createdAt)
        holder.reverse.visibility = if (reversible && !reversed && (!isModerator || item.get("actor_role")?.asString != "Admin" && item.get("action_type")?.asString == "isFrozen")) View.VISIBLE else View.GONE
        if (reversed) {
            holder.reverse.text = "Reversed"
            holder.reverse.isEnabled = false
            holder.reverse.visibility = View.VISIBLE
        } else {
            holder.reverse.text = "Undo"
            holder.reverse.isEnabled = true
            holder.reverse.setOnClickListener { if (id.isNotBlank()) onReverse(id) }
        }
    }

    override fun getItemCount(): Int = actions.size

    fun submitList(items: List<JsonObject>) {
        actions = items
        notifyDataSetChanged()
    }

}
