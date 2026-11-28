package com.bloxenix.player.ui.gameplay

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.bloxenix.player.R
import com.bloxenix.player.util.HapticUtils

class EmoteWheelDialog(
    context: Context,
    private val customEmotes: List<CustomEmote> = emptyList(),
    private val onEmoteSelected: (emoteName: String) -> Unit
) : Dialog(context) {

    data class CustomEmote(val name: String, val emoji: String, val animationId: String? = null)

    private lateinit var rootLayout: LinearLayout
    private lateinit var gridContainer: GridLayout
    private lateinit var emptyTv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val dialogBg = GradientDrawable().apply {
            setColor(Color.parseColor("#1E1E28"))
            cornerRadius = 32f
            setStroke(2, Color.parseColor("#3A3A4A"))
        }

        rootLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            background = dialogBg
        }

        val titleTv = TextView(context).apply {
            text = "Custom Emotes"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        rootLayout.addView(titleTv)

        gridContainer = GridLayout(context).apply {
            columnCount = 4
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }

        emptyTv = TextView(context).apply {
            text = "No custom emotes available."
            textSize = 14f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 32)
        }

        rootLayout.addView(gridContainer)
        rootLayout.addView(emptyTv)

        val hintTv = TextView(context).apply {
            text = "Tap an emote to perform"
            textSize = 11f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        rootLayout.addView(hintTv)

        setContentView(rootLayout)

        window?.setLayout(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        refreshEmotesGrid()
    }

    private fun refreshEmotesGrid() {
        gridContainer.removeAllViews()

        if (customEmotes.isEmpty()) {
            emptyTv.visibility = View.VISIBLE
            gridContainer.visibility = View.GONE
        } else {
            emptyTv.visibility = View.GONE
            gridContainer.visibility = View.VISIBLE

            customEmotes.forEach { emote ->
                val emoteCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(20, 20, 20, 20)
                    background = context.getDrawable(R.drawable.bg_card_rounded)
                    val params = GridLayout.LayoutParams().apply {
                        width = 160
                        height = 170
                        setMargins(10, 10, 10, 10)
                    }
                    layoutParams = params

                    setOnClickListener { view ->
                        HapticUtils.vibrate(view)
                        onEmoteSelected("${emote.name} ${emote.emoji}")
                        dismiss()
                    }
                }

                val emojiTv = TextView(context).apply {
                    text = emote.emoji
                    textSize = 30f
                    gravity = Gravity.CENTER
                }

                val nameTv = TextView(context).apply {
                    text = emote.name
                    textSize = 12f
                    setTextColor(Color.WHITE)
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    maxLines = 1
                }

                emoteCard.addView(emojiTv)
                emoteCard.addView(nameTv)
                gridContainer.addView(emoteCard)
            }
        }
    }
}
