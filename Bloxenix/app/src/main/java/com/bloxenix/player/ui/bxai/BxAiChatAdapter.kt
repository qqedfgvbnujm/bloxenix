package com.bloxenix.player.ui.bxai

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R

class BxAiChatAdapter(private val lines: List<BxAiChatLine>) :
    RecyclerView.Adapter<BxAiChatAdapter.LineViewHolder>() {

    inner class LineViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LineViewHolder {
        val textView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_bxai_message, parent, false) as TextView
        return LineViewHolder(textView)
    }

    override fun onBindViewHolder(holder: LineViewHolder, position: Int) {
        val line = lines[position]
        holder.textView.text = line.text
        holder.textView.setBackgroundColor(
            holder.itemView.context.getColor(if (line.isUser) R.color.background_card else R.color.background_secondary)
        )
    }

    override fun getItemCount(): Int = lines.size
}