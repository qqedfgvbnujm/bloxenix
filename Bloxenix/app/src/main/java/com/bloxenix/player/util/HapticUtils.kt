package com.bloxenix.player.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

enum class HapticMode(val title: String, val description: String) {
    NO_HAPTICS("No haptics", "No vibration in app or in game"),
    HAPTICS("Haptics", "Standard vibration feedback"),
    HAPTICS_PLUS("Haptics+", "Vibration on every action")
}

object HapticUtils {

    private const val PREF_NAME = "bloxenix_haptic_prefs"
    private const val KEY_HAPTIC_MODE = "haptic_mode_key"

    fun getHapticMode(context: Context): HapticMode {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val modeStr = prefs.getString(KEY_HAPTIC_MODE, HapticMode.HAPTICS.name) ?: HapticMode.HAPTICS.name
        return try {
            HapticMode.valueOf(modeStr)
        } catch (_: Throwable) {
            HapticMode.HAPTICS
        }
    }

    fun setHapticMode(context: Context, mode: HapticMode) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_HAPTIC_MODE, mode.name).apply()
    }

    fun isVibrationEnabled(context: Context): Boolean {
        return getHapticMode(context) != HapticMode.NO_HAPTICS
    }

    fun setVibrationEnabled(context: Context, enabled: Boolean) {
        val newMode = if (enabled) HapticMode.HAPTICS else HapticMode.NO_HAPTICS
        setHapticMode(context, newMode)
    }

    fun vibrate(view: View?, forcePlus: Boolean = false) {
        if (view == null) return
        val mode = getHapticMode(view.context)
        if (mode == HapticMode.NO_HAPTICS) return
        if (forcePlus && mode != HapticMode.HAPTICS_PLUS) return

        try {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        } catch (_: Throwable) {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = view.context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    view.context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(20)
                }
            } catch (_: Throwable) {}
        }
    }

    fun performClick(view: View?) {
        vibrate(view)
    }

    fun performLongClick(view: View?) {
        if (view == null) return
        val mode = getHapticMode(view.context)
        if (mode == HapticMode.NO_HAPTICS) return
        try {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        } catch (_: Throwable) {}
    }
}
