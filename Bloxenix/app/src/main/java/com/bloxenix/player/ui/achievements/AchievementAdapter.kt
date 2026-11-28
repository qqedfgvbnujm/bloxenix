package com.bloxenix.player.ui.achievements

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Achievement
import com.bumptech.glide.Glide

class AchievementAdapter(
    private val achievements: List<Achievement>,
    private val unlockedIds: Set<String>
) : RecyclerView.Adapter<AchievementAdapter.AchievementViewHolder>() {

    inner class AchievementViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.ivAchIcon)
        val name: TextView = view.findViewById(R.id.tvAchName)
        val desc: TextView = view.findViewById(R.id.tvAchDesc)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AchievementViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_achievement, parent, false)
        return AchievementViewHolder(view)
    }

    override fun onBindViewHolder(holder: AchievementViewHolder, position: Int) {
        val achievement = achievements[position]
        val isUnlocked = unlockedIds.contains(achievement.id)

        holder.name.text = achievement.name
        holder.desc.text = if (isUnlocked) achievement.description else "Locked"
        holder.itemView.alpha = if (isUnlocked) 1f else 0.35f

        Glide.with(holder.itemView.context).load(achievement.iconUrl).into(holder.icon)
    }

    override fun getItemCount(): Int = achievements.size
}