package com.bloxenix.player.ui.custom

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.bloxenix.player.R
import com.bloxenix.player.util.ThemeManager

class CustomMenuDialog(
    context: Context,
    private val title: String?,
    private val options: List<Pair<String, () -> Unit>>
) : Dialog(context, R.style.Theme_Bloxenix) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_custom_menu)

        window?.setBackgroundDrawableResource(android.R.color.transparent)
        window?.setGravity(Gravity.CENTER)
        window?.setLayout(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val container = findViewById<LinearLayout>(R.id.containerMenuOptions)
        val tvTitle = findViewById<TextView>(R.id.tvMenuTitle)

        if (!title.isNullOrEmpty()) {
            tvTitle.text = title
            tvTitle.visibility = android.view.View.VISIBLE
        } else {
            tvTitle.visibility = android.view.View.GONE
        }

        container.removeAllViews()
        for ((label, action) in options) {
            val tvOption = TextView(context).apply {
                text = label
                setTextColor(context.getColor(R.color.text_primary))
                textSize = 15f
                setPadding(24, 20, 24, 20)
                setBackgroundResource(android.R.drawable.list_selector_background)
                setOnClickListener {
                    dismiss()
                    action()
                }
            }
            container.addView(tvOption)
        }

        ThemeManager.applyToDialog(this)
    }
}
