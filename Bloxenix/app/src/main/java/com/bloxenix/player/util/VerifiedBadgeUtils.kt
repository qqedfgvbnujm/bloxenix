package com.bloxenix.player.util

import android.content.res.ColorStateList
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import com.bloxenix.player.R

object VerifiedBadgeUtils {

    fun setVerifiedBadge(textView: TextView, isVerified: Boolean) {
        if (!isVerified) {
            textView.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null)
            return
        }
        val context = textView.context ?: return
        val drawable = AppCompatResources.getDrawable(context, R.drawable.ic_verified)?.mutate() ?: return
        val accentColor = ThemeManager.getCachedAccentColor(context)
        drawable.setTintList(ColorStateList.valueOf(accentColor))

        val density = context.resources.displayMetrics.density
        val iconSize = (16 * density).toInt()
        drawable.setBounds(0, 0, iconSize, iconSize)

        textView.compoundDrawablePadding = (6 * density).toInt()
        textView.setCompoundDrawables(null, null, drawable, null)
    }
}
