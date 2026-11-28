package com.bloxenix.player.ui.monetization

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.GamePass
import com.bumptech.glide.Glide

class GamePassAdapter(
    private var passes: List<GamePass>,
    private var ownedIds: Set<String>,
    private val onBuy: (GamePass) -> Unit
) : RecyclerView.Adapter<GamePassAdapter.PassViewHolder>() {

    inner class PassViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.ivGamePassIcon)
        val name: TextView = view.findViewById(R.id.tvGamePassName)
        val description: TextView = view.findViewById(R.id.tvGamePassDescription)
        val buyButton: Button = view.findViewById(R.id.btnBuyGamePass)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PassViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_gamepass_card, parent, false)
        return PassViewHolder(view)
    }

    override fun onBindViewHolder(holder: PassViewHolder, position: Int) {
        val pass = passes[position]
        holder.name.text = pass.name
        holder.description.text = pass.description
        Glide.with(holder.itemView.context).load(pass.iconUrl).into(holder.icon)

        val isOwned = ownedIds.contains(pass.id)
        holder.buyButton.text = if (isOwned) "Owned" else "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(pass.priceBloxys)} Bl"
        holder.buyButton.isEnabled = !isOwned
        holder.buyButton.setOnClickListener { onBuy(pass) }
    }

    override fun getItemCount(): Int = passes.size

    fun submitList(newPasses: List<GamePass>, newOwnedIds: Set<String>) {
        passes = newPasses
        ownedIds = newOwnedIds
        notifyDataSetChanged()
    }
}