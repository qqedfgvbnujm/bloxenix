package com.bloxenix.player.ui.monetization

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.DeveloperProduct
import com.bumptech.glide.Glide

class DeveloperProductAdapter(
    private val products: List<DeveloperProduct>,
    private val onBuy: (DeveloperProduct) -> Unit
) : RecyclerView.Adapter<DeveloperProductAdapter.ProductViewHolder>() {

    inner class ProductViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.ivDevProductIcon)
        val name: TextView = view.findViewById(R.id.tvDevProductName)
        val description: TextView = view.findViewById(R.id.tvDevProductDescription)
        val buyButton: Button = view.findViewById(R.id.btnBuyDevProduct)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_devproduct_card, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = products[position]
        holder.name.text = product.name
        holder.description.text = product.description
        Glide.with(holder.itemView.context).load(product.iconUrl).into(holder.icon)
        holder.buyButton.text = "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(product.priceBloxys)} Bl"
        holder.buyButton.setOnClickListener { onBuy(product) }
    }

    override fun getItemCount(): Int = products.size
}