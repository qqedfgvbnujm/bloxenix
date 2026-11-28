package com.bloxenix.player.util

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.widget.FrameLayout
import android.widget.TextView

object AnnouncementManager {

    fun showInActivity(activity: Activity, text: String) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content)

        val container = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#88888888"))
        }

        val screenHeight = activity.resources.displayMetrics.heightPixels
        val fontSize = (screenHeight / 4f) / activity.resources.displayMetrics.scaledDensity

        val textView = TextView(activity).apply {
            this.text = text
            this.textSize = fontSize
            this.setTextColor(Color.WHITE)
            this.setSingleLine(true)
            this.gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        container.addView(textView)
        root.addView(container)

        val screenWidth = activity.resources.displayMetrics.widthPixels.toFloat()
        textView.measure(0, 0)
        val textWidth = textView.measuredWidth.toFloat()

        val anim = TranslateAnimation(screenWidth, -textWidth, 0f, 0f).apply {
            duration = 8000
            repeatCount = 2
            setAnimationListener(object : Animation.AnimationListener {
                override fun onAnimationStart(p0: Animation?) {}
                override fun onAnimationEnd(p0: Animation?) {
                    root.removeView(container)
                }
                override fun onAnimationRepeat(p0: Animation?) {}
            })
        }

        textView.startAnimation(anim)
    }
}
