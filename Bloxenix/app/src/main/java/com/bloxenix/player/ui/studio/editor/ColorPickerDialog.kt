package com.bloxenix.player.ui.studio.editor

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.widget.SeekBar
import android.widget.TextView
import com.bloxenix.player.R

object ColorPickerDialog {

    fun show(context: Context, initialHex: String, onColorSelected: (String) -> Unit) {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_color_picker, null)

        val preview = view.findViewById<android.view.View>(R.id.viewColorPreview)
        val seekRed = view.findViewById<SeekBar>(R.id.seekRed)
        val seekGreen = view.findViewById<SeekBar>(R.id.seekGreen)
        val seekBlue = view.findViewById<SeekBar>(R.id.seekBlue)
        val tvHex = view.findViewById<TextView>(R.id.tvColorHex)

        val initialColor = try {
            Color.parseColor(initialHex)
        } catch (e: IllegalArgumentException) {
            Color.parseColor("#9E9E9E")
        }

        seekRed.progress = Color.red(initialColor)
        seekGreen.progress = Color.green(initialColor)
        seekBlue.progress = Color.blue(initialColor)

        fun updatePreview() {
            val color = Color.rgb(seekRed.progress, seekGreen.progress, seekBlue.progress)
            preview.setBackgroundColor(color)
            tvHex.text = String.format("#%02X%02X%02X", seekRed.progress, seekGreen.progress, seekBlue.progress)
        }
        updatePreview()

        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) { updatePreview() }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }
        seekRed.setOnSeekBarChangeListener(listener)
        seekGreen.setOnSeekBarChangeListener(listener)
        seekBlue.setOnSeekBarChangeListener(listener)

        val dialog = com.bloxenix.player.ui.custom.AppCustomDialog(
            context = context,
            title = "Select Color",
            message = null,
            positiveText = "Confirm",
            negativeText = "Cancel",
            onPositive = {
                val hex = String.format("#%02X%02X%02X", seekRed.progress, seekGreen.progress, seekBlue.progress)
                onColorSelected(hex)
            }
        )
        dialog.customView = view
        dialog.show()
    }
}
