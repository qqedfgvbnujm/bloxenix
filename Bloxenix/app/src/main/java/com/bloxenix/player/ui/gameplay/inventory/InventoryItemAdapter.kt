package com.bloxenix.player.ui.gameplay.inventory

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bumptech.glide.Glide

class InventoryItemAdapter(private val items: List<InventoryItem>) :
    RecyclerView.Adapter<InventoryItemAdapter.ItemViewHolder>() {

    inner class ItemViewHolder(val imageView: ImageView) : RecyclerView.ViewHolder(imageView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemViewHolder {
        val imageView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_inventory_thumb, parent, false) as ImageView
        return ItemViewHolder(imageView)
    }

    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
        Glide.with(holder.imageView.context)
            .load(items[position].previewUrl)
            .placeholder(R.color.background_card)
            .into(holder.imageView)
    }

    override fun getItemCount(): Int = items.size
}