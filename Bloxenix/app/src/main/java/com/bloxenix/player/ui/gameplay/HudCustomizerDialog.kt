package com.bloxenix.player.ui.gameplay

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.bloxenix.player.R
import com.bloxenix.player.util.HapticUtils

class HudCustomizerDialog(
    context: Context,
    private val onApply: () -> Unit
) : Dialog(context) {

    private fun prefs(): SharedPreferences =
        context.getSharedPreferences("bloxenix_hud_prefs", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val dialogBg = GradientDrawable().apply {
            setColor(Color.parseColor("#1E1E28"))
            cornerRadius = 32f
            setStroke(2, Color.parseColor("#3A3A4A"))
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            background = dialogBg
        }

        val titleTv = TextView(context).apply {
            text = "HUD Controls Customizer"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        root.addView(titleTv)

        val prefs = prefs()

        // Joystick Scale
        val tvScale = TextView(context).apply {
            text = "Joystick Size: ${prefs.getInt("joystick_scale", 100)}%"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        val seekScale = SeekBar(context).apply {
            max = 100 // 50% to 150% mapped as 0..100
            progress = prefs.getInt("joystick_scale", 100) - 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, valVal: Int, fromUser: Boolean) {
                    val scale = valVal + 50
                    tvScale.text = "Joystick Size: $scale%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(tvScale)
        root.addView(seekScale)

        // Control Opacity
        val tvOpacity = TextView(context).apply {
            text = "Button Opacity: ${prefs.getInt("hud_opacity", 100)}%"
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, 24, 0, 0)
        }
        val seekOpacity = SeekBar(context).apply {
            max = 80 // 20% to 100% mapped as 0..80
            progress = prefs.getInt("hud_opacity", 100) - 20
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, valVal: Int, fromUser: Boolean) {
                    val op = valVal + 20
                    tvOpacity.text = "Button Opacity: $op%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(tvOpacity)
        root.addView(seekOpacity)

        // Left Handed Mode
        val cbLeftHanded = CheckBox(context).apply {
            text = "Left-Handed Layout (Swap Joystick & Jump)"
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("left_handed_mode", false)
            setPadding(0, 20, 0, 20)
        }
        root.addView(cbLeftHanded)

        // Performance HUD Toggle
        val cbPerfHud = CheckBox(context).apply {
            text = "Show FPS & Network Ping Overlay"
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("show_perf_hud", true)
            setPadding(0, 10, 0, 20)
        }
        root.addView(cbPerfHud)

        // Buttons
        val btnContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, 24, 0, 0)
        }

        val btnReset = Button(context).apply {
            text = "Reset"
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.LTGRAY)
            setOnClickListener { view ->
                HapticUtils.vibrate(view)
                prefs.edit().clear().apply()
                seekScale.progress = 50
                seekOpacity.progress = 80
                cbLeftHanded.isChecked = false
                cbPerfHud.isChecked = true
            }
        }

        val btnSave = Button(context).apply {
            text = "Apply Settings"
            setBackgroundResource(R.drawable.bg_card_rounded)
            setTextColor(Color.WHITE)
            setOnClickListener { view ->
                HapticUtils.vibrate(view)
                prefs.edit()
                    .putInt("joystick_scale", seekScale.progress + 50)
                    .putInt("hud_opacity", seekOpacity.progress + 20)
                    .putBoolean("left_handed_mode", cbLeftHanded.isChecked)
                    .putBoolean("show_perf_hud", cbPerfHud.isChecked)
                    .apply()
                onApply()
                dismiss()
            }
        }

        btnContainer.addView(btnReset)
        btnContainer.addView(btnSave)
        root.addView(btnContainer)

        setContentView(root)

        window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
}
