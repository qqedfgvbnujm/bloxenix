package com.bloxenix.player.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Switch
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.bloxenix.player.R
import com.bloxenix.player.util.IconManager
import com.bloxenix.player.util.ThemeManager

class ThemeManagerFragment : Fragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_theme_manager, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val ctx = context ?: return
        val etMainText = view.findViewById<EditText>(R.id.etMainTextColor)
        val etSecondText = view.findViewById<EditText>(R.id.etSecondTextColor)
        val etCardBg = view.findViewById<EditText>(R.id.etCardBgColor)
        val etPrimary = view.findViewById<EditText>(R.id.etPrimaryActionColor)
        val etSecondary = view.findViewById<EditText>(R.id.etSecondaryActionColor)
        val etGlow = view.findViewById<EditText>(R.id.etAccentGlowColor)
        val etDivider = view.findViewById<EditText>(R.id.etDividerColor)
        val etError = view.findViewById<EditText>(R.id.etErrorColor)
        val etGradient2 = view.findViewById<EditText>(R.id.etGradientColor2)

        val switchGradient = view.findViewById<Switch>(R.id.switchGradientMode)

        val lightTheme = ThemeManager.isLightTheme(ctx)
        val defaultMainText = if (lightTheme) "#121212" else "#FFFFFF"
        val defaultSecondText = if (lightTheme) "#616161" else "#B0B0B0"
        val defaultCard = if (lightTheme) "#FFFFFF" else "#1E1E1E"
        val defaultSecondaryAction = if (lightTheme) "#EEEEEE" else "#333333"
        val defaultDivider = if (lightTheme) "#1F000000" else "#2C2C2C"

        try {
            etMainText?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_MAIN_TEXT_COLOR, defaultMainText).toHex())
            etSecondText?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_SECOND_TEXT_COLOR, defaultSecondText).toHex())
            etCardBg?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_CARD_BG_COLOR, defaultCard).toHex())
            etPrimary?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_PRIMARY_ACTION_COLOR, String.format("#%06X", 0xFFFFFF and ThemeManager.getCachedAccentColor(ctx))).toHex())
            etSecondary?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_SECONDARY_ACTION_COLOR, defaultSecondaryAction).toHex())
            etGlow?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_ACCENT_GLOW_COLOR, "#FFD700").toHex())
            etDivider?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_DIVIDER_COLOR, defaultDivider).toHex())
            etError?.setText(ThemeManager.getColor(ctx, ThemeManager.KEY_ERROR_COLOR, "#FF1744").toHex())
            etGradient2?.setText(ThemeManager.getGradientColor2(ctx).toHex())
            switchGradient?.isChecked = ThemeManager.isGradientEnabled(ctx)
        } catch (_: Exception) {}

        switchGradient?.setOnCheckedChangeListener { _, checked ->
            ThemeManager.saveGradientEnabled(ctx, checked)
        }

        val seekOpacity = view.findViewById<SeekBar>(R.id.seekMenuOpacity)
        seekOpacity?.progress = ThemeManager.getOpacityPercent(ctx)
        seekOpacity?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) ThemeManager.saveOpacityPercent(ctx, progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        fun applyPreset(hex: String) {
            etPrimary?.setText(hex)
            ThemeManager.cacheAccentColor(ctx, hex)
            IconManager.updateIcon(ctx, hex)
            activity?.let { act ->
                ThemeManager.applyToActivity(act)
                act.recreate()
            }
        }

        view.findViewById<Button>(R.id.btnColorRed)?.setOnClickListener { applyPreset("#E53935") }
        view.findViewById<Button>(R.id.btnColorOrange)?.setOnClickListener { applyPreset("#FB8C00") }
        view.findViewById<Button>(R.id.btnColorYellow)?.setOnClickListener { applyPreset("#FDD835") }
        view.findViewById<Button>(R.id.btnColorGreen)?.setOnClickListener { applyPreset("#43A047") }
        view.findViewById<Button>(R.id.btnColorCyan)?.setOnClickListener { applyPreset("#00ACC1") }
        view.findViewById<Button>(R.id.btnColorBlue)?.setOnClickListener { applyPreset("#1E88E5") }
        view.findViewById<Button>(R.id.btnColorPurple)?.setOnClickListener { applyPreset("#8E24AA") }
        view.findViewById<Button>(R.id.btnColorDark)?.setOnClickListener { applyPreset("#121212") }
        view.findViewById<Button>(R.id.btnColorWhite)?.setOnClickListener { applyPreset("#FFFFFF") }

        view.findViewById<Button>(R.id.btnSaveTheme)?.setOnClickListener {
            try {
                if (etMainText != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_MAIN_TEXT_COLOR, etMainText.text.toString().trim())
                if (etSecondText != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_SECOND_TEXT_COLOR, etSecondText.text.toString().trim())
                if (etCardBg != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_CARD_BG_COLOR, etCardBg.text.toString().trim())
                if (etPrimary != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_PRIMARY_ACTION_COLOR, etPrimary.text.toString().trim())
                if (etSecondary != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_SECONDARY_ACTION_COLOR, etSecondary.text.toString().trim())
                if (etGlow != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_ACCENT_GLOW_COLOR, etGlow.text.toString().trim())
                if (etDivider != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_DIVIDER_COLOR, etDivider.text.toString().trim())
                if (etError != null) ThemeManager.saveColor(ctx, ThemeManager.KEY_ERROR_COLOR, etError.text.toString().trim())
                if (etGradient2 != null) ThemeManager.saveGradientColor2(ctx, etGradient2.text.toString().trim())
                if (etPrimary != null) {
                    val pColor = etPrimary.text.toString().trim()
                    ThemeManager.cacheAccentColor(ctx, pColor)
                    IconManager.updateIcon(ctx, pColor)
                }

                activity?.let { act ->
                    ThemeManager.applyToActivity(act)
                    act.recreate()
                }
                Toast.makeText(ctx, "Theme settings saved!", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {}
        }

        view.findViewById<Button>(R.id.btnResetTheme)?.setOnClickListener {
            applyPreset("#E53935")
            val resetLightTheme = ThemeManager.isLightTheme(ctx)
            ThemeManager.saveColor(ctx, ThemeManager.KEY_MAIN_TEXT_COLOR, if (resetLightTheme) "#121212" else "#FFFFFF")
            ThemeManager.saveColor(ctx, ThemeManager.KEY_SECOND_TEXT_COLOR, if (resetLightTheme) "#616161" else "#B0B0B0")
            ThemeManager.saveColor(ctx, ThemeManager.KEY_CARD_BG_COLOR, if (resetLightTheme) "#FFFFFF" else "#1E1E1E")
            ThemeManager.saveColor(ctx, ThemeManager.KEY_SECONDARY_ACTION_COLOR, if (resetLightTheme) "#EEEEEE" else "#333333")
            ThemeManager.saveColor(ctx, ThemeManager.KEY_ACCENT_GLOW_COLOR, "#FFD700")
            ThemeManager.saveColor(ctx, ThemeManager.KEY_DIVIDER_COLOR, if (resetLightTheme) "#1F000000" else "#2C2C2C")
            ThemeManager.saveColor(ctx, ThemeManager.KEY_ERROR_COLOR, "#FF1744")
            ThemeManager.saveGradientEnabled(ctx, false)
            activity?.let { act ->
                ThemeManager.applyToActivity(act)
                act.recreate()
            }
            Toast.makeText(ctx, "Theme reset to default", Toast.LENGTH_SHORT).show()
        }
    }

    private fun Int.toHex(): String = String.format("#%06X", (0xFFFFFF and this))
}
