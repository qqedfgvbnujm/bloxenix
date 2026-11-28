package com.bloxenix.player.ui.shop

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.ShopItem
import com.bumptech.glide.Glide

class ShopItemAdapter(
    private val items: List<ShopItem>,
    private val ownedItemIds: Set<String>,
    private val onClick: (ShopItem) -> Unit
) : RecyclerView.Adapter<ShopItemAdapter.ShopViewHolder>() {

    inner class ShopViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val preview: ImageView = view.findViewById(R.id.ivShopItemPreview)
        val name: TextView = view.findViewById(R.id.tvShopItemName)
        val price: TextView = view.findViewById(R.id.tvShopItemPrice)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShopViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_shop_item, parent, false)
        return ShopViewHolder(view)
    }

    override fun onBindViewHolder(holder: ShopViewHolder, position: Int) {
        val item = items[position]
        Glide.with(holder.itemView.context).load(item.previewUrl).into(holder.preview)
        holder.name.text = item.name
        holder.price.text = if (ownedItemIds.contains(item.id)) "Owned" else "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(item.priceBloxys)} Bl"
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size
}