package com.bloxenix.player.ui.more

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.util.AnimationUtils
import com.bloxenix.player.util.ThemeManager

class MoreMenuAdapterV2(
    private val items: List<MoreMenuItem>
) : RecyclerView.Adapter<MoreMenuAdapterV2.ItemViewHolder>() {

    class ItemViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.ivMoreItemIcon)
        val title: TextView = view.findViewById(R.id.tvMoreItemTitle)
        val lockOverlay: View? = view.findViewById(R.id.layoutLockOverlay)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_more_grid, parent, false)
        return ItemViewHolder(view)
    }

    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
        val item = items[position]
        holder.icon.setImageResource(item.iconRes)
        if (item.iconRes == R.drawable.ic_b) {
            holder.icon.imageTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#FFD700"))
        } else if (item.iconRes == R.drawable.ic_subscription_x || item.iconRes == R.drawable.ic_subscription_badge) {
            holder.icon.imageTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#8E24AA"))
        } else {
            val ctx = holder.itemView.context
            val displayMetrics = ctx.resources.displayMetrics
            val screenW = displayMetrics.widthPixels.toFloat()
            val screenH = displayMetrics.heightPixels.toFloat()

            holder.itemView.post {
                val location = IntArray(2)
                holder.icon.getLocationOnScreen(location)
                val vx = location[0].toFloat() + holder.icon.width / 2f
                val vy = location[1].toFloat() + holder.icon.height / 2f

                val color = if (ThemeManager.isGradientEnabled(ctx)) {
                    ThemeManager.getGradientColorAtLocation(ctx, vx, vy, screenW, screenH)
                } else {
                    ThemeManager.getCachedAccentColor(ctx)
                }
                holder.icon.imageTintList = android.content.res.ColorStateList.valueOf(color)
            }
        }
        holder.title.text = item.title

        if (item.isLocked) {
            holder.lockOverlay?.visibility = View.VISIBLE
            holder.itemView.isClickable = false
            holder.itemView.isFocusable = false
            holder.itemView.setOnClickListener(null)
        } else {
            holder.lockOverlay?.visibility = View.GONE
            holder.itemView.isClickable = true
            holder.itemView.isFocusable = true
            AnimationUtils.applyPressScale(holder.itemView)
            holder.itemView.setOnClickListener {
                item.action()
            }
        }
    }

    override fun getItemCount(): Int = items.size
}
