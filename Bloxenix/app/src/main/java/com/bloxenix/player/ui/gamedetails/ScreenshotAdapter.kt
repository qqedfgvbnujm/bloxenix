package com.bloxenix.player.ui.gamedetails

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bumptech.glide.Glide

class ScreenshotAdapter(private val screenshots: List<String>) :
    RecyclerView.Adapter<ScreenshotAdapter.ScreenshotViewHolder>() {

    inner class ScreenshotViewHolder(view: ImageView) : RecyclerView.ViewHolder(view) {
        val imageView: ImageView = view
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ScreenshotViewHolder {
        val imageView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_screenshot, parent, false) as ImageView
        return ScreenshotViewHolder(imageView)
    }

    override fun onBindViewHolder(holder: ScreenshotViewHolder, position: Int) {
        Glide.with(holder.imageView.context)
            .load(screenshots[position])
            .placeholder(R.color.background_card)
            .centerCrop()
            .into(holder.imageView)
    }

    override fun getItemCount(): Int = screenshots.size
}