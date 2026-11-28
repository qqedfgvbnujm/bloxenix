package com.bloxenix.player.ui.subscription

import android.app.Activity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.billing.SubscriptionOffer
import com.bloxenix.player.util.ThemeManager

class SubscriptionOfferAdapter(
    private val offers: List<SubscriptionOffer>,
    private val onBuy: (SubscriptionOffer) -> Unit
) : RecyclerView.Adapter<SubscriptionOfferAdapter.OfferViewHolder>() {

    inner class OfferViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val duration: TextView = view.findViewById(R.id.tvSubDuration)
        val price: TextView = view.findViewById(R.id.tvSubPrice)
        val buyButton: Button = view.findViewById(R.id.btnBuySub)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OfferViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_subscription_offer, parent, false)
        return OfferViewHolder(view)
    }

    override fun onBindViewHolder(holder: OfferViewHolder, position: Int) {
        val offer = offers[position]
        holder.duration.text = offer.durationLabel
        holder.price.text = "$${String.format("%.2f", offer.priceUsd)}"
        holder.buyButton.setOnClickListener { onBuy(offer) }

        val ctx = holder.itemView.context
        val useGradient = ThemeManager.isGradientEnabled(ctx)
        if (useGradient) {
            holder.buyButton.post {
                holder.buyButton.background = ThemeManager.getAccentDrawable(ctx, 36f)
                holder.buyButton.backgroundTintList = null
            }
        } else {
            val accent = ThemeManager.getCachedAccentColor(ctx)
            holder.buyButton.backgroundTintList = android.content.res.ColorStateList.valueOf(accent)
        }

        (holder.itemView.context as? Activity)?.let { act ->
            ThemeManager.applyToActivity(act)
        }
    }

    override fun getItemCount(): Int = offers.size
}
