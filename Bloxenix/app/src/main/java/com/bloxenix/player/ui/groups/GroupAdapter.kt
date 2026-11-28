package com.bloxenix.player.ui.groups

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Group
import com.bloxenix.player.data.model.GroupRole
import com.bumptech.glide.Glide
import de.hdodenhof.circleimageview.CircleImageView

class GroupAdapter(
    private var groups: List<Pair<Group, GroupRole>>,
    private val onClick: (Group) -> Unit
) : RecyclerView.Adapter<GroupAdapter.GroupViewHolder>() {

    class GroupViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: CircleImageView = view.findViewById(R.id.ivGroupIcon)
        val name: TextView = view.findViewById(R.id.tvGroupNameItem)
        val role: TextView = view.findViewById(R.id.tvGroupRoleItem)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_group_card, parent, false)
        return GroupViewHolder(view)
    }

    override fun onBindViewHolder(holder: GroupViewHolder, position: Int) {
        val (group, role) = groups[position]
        holder.name.text = group.name
        holder.role.text = role.name
        Glide.with(holder.itemView.context).load(group.iconUrl).placeholder(R.color.background_card).into(holder.icon)
        holder.itemView.setOnClickListener { onClick(group) }
    }

    override fun getItemCount(): Int = groups.size

    fun submitList(newList: List<Pair<Group, GroupRole>>) {
        groups = newList
        notifyDataSetChanged()
    }
}