package com.bloxenix.player.util

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import com.bloxenix.player.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.tabs.TabLayout
import androidx.compose.runtime.Composable
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.platform.LocalContext

@Composable
fun BloxenixTheme(
    context: Context = LocalContext.current,
    content: @Composable () -> Unit
) {
    val accentInt = ThemeManager.getCachedAccentColor(context)
    val accentColor = androidx.compose.ui.graphics.Color(accentInt)

    val colorScheme = if (ThemeManager.isLightTheme(context)) androidx.compose.material3.lightColorScheme(
        primary = accentColor,
        onPrimary = androidx.compose.ui.graphics.Color.Black,
        primaryContainer = androidx.compose.ui.res.colorResource(R.color.surface_elevated),
        onPrimaryContainer = androidx.compose.ui.res.colorResource(R.color.text_primary),
        secondary = androidx.compose.ui.res.colorResource(R.color.gold_bloxys),
        onSecondary = androidx.compose.ui.graphics.Color.Black,
        background = androidx.compose.ui.res.colorResource(R.color.background_primary),
        onBackground = androidx.compose.ui.res.colorResource(R.color.text_primary),
        surface = androidx.compose.ui.res.colorResource(R.color.background_card),
        onSurface = androidx.compose.ui.res.colorResource(R.color.text_primary),
        surfaceVariant = androidx.compose.ui.res.colorResource(R.color.surface_elevated),
        onSurfaceVariant = androidx.compose.ui.res.colorResource(R.color.text_primary),
        outline = androidx.compose.ui.res.colorResource(R.color.divider),
        error = androidx.compose.ui.res.colorResource(R.color.bloxenix_red),
        onError = androidx.compose.ui.graphics.Color.White
    ) else androidx.compose.material3.darkColorScheme(
        primary = accentColor, onPrimary = androidx.compose.ui.graphics.Color.Black,
        primaryContainer = androidx.compose.ui.res.colorResource(R.color.surface_elevated),
        onPrimaryContainer = androidx.compose.ui.res.colorResource(R.color.text_primary),
        secondary = androidx.compose.ui.res.colorResource(R.color.gold_bloxys), onSecondary = androidx.compose.ui.graphics.Color.Black,
        background = androidx.compose.ui.res.colorResource(R.color.background_primary),
        onBackground = androidx.compose.ui.res.colorResource(R.color.text_primary),
        surface = androidx.compose.ui.res.colorResource(R.color.background_card),
        onSurface = androidx.compose.ui.res.colorResource(R.color.text_primary),
        surfaceVariant = androidx.compose.ui.res.colorResource(R.color.surface_elevated),
        onSurfaceVariant = androidx.compose.ui.res.colorResource(R.color.text_primary),
        outline = androidx.compose.ui.res.colorResource(R.color.divider),
        error = androidx.compose.ui.res.colorResource(R.color.bloxenix_red), onError = androidx.compose.ui.graphics.Color.White
    )

    androidx.compose.material3.MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

object ThemeManager {

    private const val PREFS_NAME = "bloxenix_theme_prefs"
    private const val KEY_HAS_SAVED_ACCENT = "has_user_saved_accent"

    const val KEY_ACCENT_COLOR = "accent_color_hex"
    const val KEY_MAIN_TEXT_COLOR = "main_text_color_hex"
    const val KEY_SECOND_TEXT_COLOR = "second_text_color_hex"
    const val KEY_CARD_BG_COLOR = "card_bg_color_hex"
    const val KEY_PRIMARY_ACTION_COLOR = "primary_action_color_hex"
    const val KEY_SECONDARY_ACTION_COLOR = "secondary_action_color_hex"
    const val KEY_ACCENT_GLOW_COLOR = "accent_glow_color_hex"
    const val KEY_DIVIDER_COLOR = "divider_color_hex"
    const val KEY_ERROR_COLOR = "error_color_hex"

    data class ParsedColorResult(
        val hex: String,
        val opacityPercent: Int? = null
    )

    fun parseCustomColorString(input: String, context: Context? = null): ParsedColorResult {
        val clean = input.trim().lowercase()
        if (clean.isBlank()) return ParsedColorResult("#E53935")

        var detectedOpacity: Int? = null

        // 1. Check for CMYK / CMYKA format
        if (clean.contains("cmyk") || clean.contains("cmyka") || (clean.contains(",") && clean.split(",").size in 4..5)) {
            val numbersStr = clean.replace("cmyka", "").replace("cmyk", "").replace("(", "").replace(")", "").trim()
            val parts = numbersStr.split(Regex("[,\\s]+")).filter { it.isNotBlank() }
            if (parts.size >= 4) {
                val c = parseCmykComponent(parts[0])
                val m = parseCmykComponent(parts[1])
                val y = parseCmykComponent(parts[2])
                val k = parseCmykComponent(parts[3])

                val r = (255 * (1f - c) * (1f - k)).toInt().coerceIn(0, 255)
                val g = (255 * (1f - m) * (1f - k)).toInt().coerceIn(0, 255)
                val b = (255 * (1f - y) * (1f - k)).toInt().coerceIn(0, 255)

                if (parts.size >= 5) {
                    detectedOpacity = parseAlphaComponent(parts[4])
                }

                val hex = String.format("#%02X%02X%02X", r, g, b)
                if (context != null && detectedOpacity != null) {
                    saveOpacityPercent(context, detectedOpacity)
                }
                return ParsedColorResult(hex, detectedOpacity)
            }
        }

        // 2. Check for RGBA / RGB format e.g. rgba(255, 0, 0, 80%)
        if (clean.contains("rgb")) {
            val numbersStr = clean.replace("rgba", "").replace("rgb", "").replace("(", "").replace(")", "").trim()
            val parts = numbersStr.split(Regex("[,\\s]+")).filter { it.isNotBlank() }
            if (parts.size >= 3) {
                val r = parseRgbComponent(parts[0])
                val g = parseRgbComponent(parts[1])
                val b = parseRgbComponent(parts[2])

                if (parts.size >= 4) {
                    detectedOpacity = parseAlphaComponent(parts[3])
                }

                val hex = String.format("#%02X%02X%02X", r, g, b)
                if (context != null && detectedOpacity != null) {
                    saveOpacityPercent(context, detectedOpacity)
                }
                return ParsedColorResult(hex, detectedOpacity)
            }
        }

        // 3. Hex code parsing (3-digit shorthand, 4-digit shorthand with alpha, 6-digit, 8-digit with alpha)
        val hexStr = clean.removePrefix("#")
        val (expandedHex, opacity) = when (hexStr.length) {
            3 -> {
                val r = "${hexStr[0]}${hexStr[0]}"
                val g = "${hexStr[1]}${hexStr[1]}"
                val b = "${hexStr[2]}${hexStr[2]}"
                "$r$g$b" to null
            }
            4 -> {
                val r = "${hexStr[0]}${hexStr[0]}"
                val g = "${hexStr[1]}${hexStr[1]}"
                val b = "${hexStr[2]}${hexStr[2]}"
                val aHex = "${hexStr[3]}${hexStr[3]}"
                val aVal = aHex.toIntOrNull(16) ?: 255
                val pct = (aVal * 100f / 255f).toInt().coerceIn(10, 100)
                "$r$g$b" to pct
            }
            8 -> {
                val rgbPart = hexStr.substring(0, 6)
                val alphaPart = hexStr.substring(6, 8)
                val aVal = alphaPart.toIntOrNull(16) ?: 255
                val pct = (aVal * 100f / 255f).toInt().coerceIn(10, 100)
                rgbPart to pct
            }
            else -> hexStr to null
        }

        val finalHex = "#$expandedHex"
        if (context != null && opacity != null) {
            saveOpacityPercent(context, opacity)
        }

        return ParsedColorResult(finalHex, opacity)
    }

    private fun parseCmykComponent(str: String): Float {
        val clean = str.trim()
        return if (clean.endsWith("%")) {
            (clean.dropLast(1).toFloatOrNull() ?: 0f) / 100f
        } else {
            val valFloat = clean.toFloatOrNull() ?: 0f
            if (valFloat > 1.0f) valFloat / 100f else valFloat
        }.coerceIn(0f, 1f)
    }

    private fun parseAlphaComponent(str: String): Int {
        val clean = str.trim()
        val valFloat = if (clean.endsWith("%")) {
            clean.dropLast(1).toFloatOrNull() ?: 100f
        } else {
            val f = clean.toFloatOrNull() ?: 1.0f
            if (f <= 1.0f) f * 100f else f
        }
        return valFloat.toInt().coerceIn(10, 100)
    }

    private fun parseRgbComponent(str: String): Int {
        val clean = str.trim()
        return if (clean.endsWith("%")) {
            ((clean.dropLast(1).toFloatOrNull() ?: 0f) * 2.55f).toInt()
        } else {
            clean.toIntOrNull() ?: 0
        }.coerceIn(0, 255)
    }

    fun normalizeHex(hex: String): String = parseCustomColorString(hex).hex

    fun isColorDark(color: Int): Boolean {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val brightness = (r * 0.299 + g * 0.587 + b * 0.114)
        return brightness < 130
    }

    fun isColorLight(color: Int): Boolean = !isColorDark(color)

    fun lightenColor(color: Int, amount: Float = 0.20f): Int {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val newR = (r + (255 - r) * amount).toInt().coerceIn(0, 255)
        val newG = (g + (255 - g) * amount).toInt().coerceIn(0, 255)
        val newB = (b + (255 - b) * amount).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), newR, newG, newB)
    }

    fun darkenColor(color: Int, amount: Float = 0.40f): Int {
        val r = (Color.red(color) * (1f - amount)).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - amount)).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - amount)).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private const val KEY_LIGHT_THEME = "light_theme_enabled"

    fun isLightTheme(context: Context): Boolean = try {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_LIGHT_THEME, false)
    } catch (_: Throwable) { false }

    private fun isNearWhiteAccent(color: Int): Boolean =
        IconManager.findClosestIconColor(String.format("#%06X", 0xFFFFFF and color)) == "#FFFFFF"

    private fun isNearBlackAccent(color: Int): Boolean =
        IconManager.findClosestIconColor(String.format("#%06X", 0xFFFFFF and color)) == "#121212"

    private fun adjustAccentForTheme(context: Context, lightTheme: Boolean) {
        val accent = getCachedAccentColor(context)
        val replacement = when {
            lightTheme && isNearWhiteAccent(accent) -> "#121212"
            !lightTheme && isNearBlackAccent(accent) -> "#FFFFFF"
            else -> null
        } ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACCENT_COLOR, replacement)
            .putString(KEY_PRIMARY_ACTION_COLOR, replacement)
            .putBoolean(KEY_HAS_SAVED_ACCENT, true)
            .apply()
    }

    fun applySavedTheme(context: Context) {
        val lightTheme = isLightTheme(context)
        adjustAccentForTheme(context, lightTheme)
        AppCompatDelegate.setDefaultNightMode(if (lightTheme) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES)
        IconManager.updateIcon(context, String.format("#%06X", 0xFFFFFF and getCachedAccentColor(context)))
    }

    fun setLightTheme(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_LIGHT_THEME, enabled).apply()
            adjustAccentForTheme(context, enabled)
            AppCompatDelegate.setDefaultNightMode(if (enabled) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES)
            IconManager.updateIcon(context, String.format("#%06X", 0xFFFFFF and getCachedAccentColor(context)))
        } catch (t: Throwable) { Log.e("ThemeManager", "Unable to change app theme", t) }
    }

    fun hasUserSavedAccentColor(context: Context): Boolean {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_HAS_SAVED_ACCENT, false)
        } catch (_: Throwable) { false }
    }

    fun saveOpacityPercent(context: Context, percent: Int) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putInt("menu_opacity_percent", percent.coerceIn(10, 100)).apply()
        } catch (_: Throwable) {}
    }

    fun getOpacityPercent(context: Context): Int {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt("menu_opacity_percent", 85)
        } catch (_: Throwable) { 85 }
    }

    fun isGradientEnabled(context: Context): Boolean {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("gradient_enabled", false)
        } catch (_: Throwable) { false }
    }

    fun saveGradientEnabled(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean("gradient_enabled", enabled).apply()
        } catch (_: Throwable) {}
    }

    fun getGradientColor2(context: Context): Int {
        return getColor(context, "gradient_color_2_hex", "#FB8C00")
    }

    fun saveGradientColor2(context: Context, hex: String) {
        saveColor(context, "gradient_color_2_hex", hex)
    }

    fun getGradientDirection(context: Context): String {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("gradient_direction", "TL_BR") ?: "TL_BR"
        } catch (_: Throwable) { "TL_BR" }
    }

    fun saveGradientDirection(context: Context, direction: String) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString("gradient_direction", direction).apply()
        } catch (_: Throwable) {}
    }

    fun getGradientColorAtLocation(context: Context, screenX: Float, screenY: Float, screenWidth: Float, screenHeight: Float): Int = getCachedAccentColor(context)

    fun saveColor(context: Context, key: String, input: String) {
        val clean = input.trim()
        if (clean.isBlank()) return
        val result = parseCustomColorString(clean, context)
        try {
            Color.parseColor(result.hex)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(key, result.hex).apply()
        } catch (_: Throwable) {}
    }

    fun getColor(context: Context, key: String, defaultHex: String): Int {
        val raw = try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(key, defaultHex) ?: defaultHex
        } catch (_: Throwable) { defaultHex }
        val formatted = parseCustomColorString(raw).hex
        return try {
            Color.parseColor(formatted)
        } catch (_: Throwable) {
            try { Color.parseColor(parseCustomColorString(defaultHex).hex) } catch (_: Throwable) { Color.RED }
        }
    }

    fun cacheAccentColor(context: Context, input: String) {
        val clean = input.trim()
        if (clean.isBlank()) return
        val result = parseCustomColorString(clean, context)
        try {
            Color.parseColor(result.hex)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACCENT_COLOR, result.hex)
                .putString(KEY_PRIMARY_ACTION_COLOR, result.hex)
                .putBoolean(KEY_HAS_SAVED_ACCENT, true)
                .apply()
            val currentLightTheme = isLightTheme(context)
            val selectedAccent = Color.parseColor(result.hex)
            val conflictsWithTheme = (currentLightTheme && isNearWhiteAccent(selectedAccent)) ||
                (!currentLightTheme && isNearBlackAccent(selectedAccent))
            if (conflictsWithTheme) setLightTheme(context, !currentLightTheme)
            else IconManager.updateIcon(context, result.hex)
        } catch (_: Throwable) {}
    }

    fun getCachedAccentColor(context: Context): Int {
        return getColor(context, KEY_ACCENT_COLOR, "#E53935")
    }

    /**
     * Color opposite to the user's main (accent) color: RGB inversion of the accent.
     * Recomputed on every call, so it follows the accent chosen in theme settings.
     */
    fun getOppositeAccentColor(context: Context): Int = oppositeColor(getCachedAccentColor(context))

    /** RGB inversion of [color] (opaque). */
    fun oppositeColor(color: Int): Int =
        Color.rgb(255 - Color.red(color), 255 - Color.green(color), 255 - Color.blue(color))

    /** Readable content color (black/white) for an element painted with [oppositeColor]. */
    fun contentColorFor(background: Int): Int =
        if (isColorDark(background)) Color.WHITE else Color.BLACK

    fun getBrandIconDrawableRes(context: Context): Int {
        val hex = String.format("#%06X", 0xFFFFFF and getCachedAccentColor(context))
        val light = isLightTheme(context)
        return when (IconManager.findClosestIconColor(hex)) {
            "#FB8C00" -> if (light) R.mipmap.ic_launcher_light_orange else R.mipmap.ic_launcher_orange
            "#FDD835" -> if (light) R.mipmap.ic_launcher_light_yellow else R.mipmap.ic_launcher_yellow
            "#43A047" -> if (light) R.mipmap.ic_launcher_light_green else R.mipmap.ic_launcher_green
            "#00ACC1" -> if (light) R.mipmap.ic_launcher_light_cyan else R.mipmap.ic_launcher_cyan
            "#1E88E5" -> if (light) R.mipmap.ic_launcher_light_blue else R.mipmap.ic_launcher_blue
            "#8E24AA" -> if (light) R.mipmap.ic_launcher_light_purple else R.mipmap.ic_launcher_purple
            "#FFFFFF" -> R.mipmap.ic_launcher_white
            "#121212" -> if (light) R.mipmap.ic_launcher_light_black else R.mipmap.ic_launcher_white
            "#9E9E9E" -> if (light) R.mipmap.ic_launcher_light_gray else R.mipmap.ic_launcher_gray
            else -> if (light) R.mipmap.ic_launcher_light_red else R.mipmap.ic_launcher_red
        }
    }

    fun getAccentDrawable(context: Context, cornerRadiusPx: Float = 36f): Drawable {
        val accent = getCachedAccentColor(context)
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(accent, accent)).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
        }
    }

    fun applyToActivity(activity: Activity) {
        try {
            val accent = getCachedAccentColor(activity)
            val accentHex = String.format("#%06X", 0xFFFFFF and accent)
            val lightTheme = isLightTheme(activity)
            val mainText = getColor(activity, KEY_MAIN_TEXT_COLOR, if (lightTheme) "#121212" else "#FFFFFF")
            val secondText = getColor(activity, KEY_SECOND_TEXT_COLOR, if (lightTheme) "#616161" else "#B0B0B0")
            val baseCardBg = getColor(activity, KEY_CARD_BG_COLOR, if (lightTheme) "#FFFFFF" else "#1E1E1E")
            val primaryAction = getColor(activity, KEY_PRIMARY_ACTION_COLOR, accentHex)
            val errorColor = getColor(activity, KEY_ERROR_COLOR, "#FF1744")

            val isAccentDark = isColorDark(accent)
            val cardBg = if (isAccentDark && isColorDark(baseCardBg)) lightenColor(baseCardBg, 0.15f) else baseCardBg

            try {
                val systemBarColor = if (lightTheme) Color.parseColor("#F5F5F5") else Color.parseColor("#0A0A0A")
                activity.window.statusBarColor = systemBarColor
                activity.window.navigationBarColor = systemBarColor
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    val flags = activity.window.decorView.systemUiVisibility
                    activity.window.decorView.systemUiVisibility = if (lightTheme) flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    else flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
                }
            } catch (_: Throwable) {}

            val alpha = (getOpacityPercent(activity) / 100f).coerceIn(0.1f, 1f)
            activity.window.decorView.background = null

            val root = activity.findViewById<View>(android.R.id.content)
            if (root != null) {
                val rootBg = if (lightTheme) Color.parseColor("#F5F5F5") else Color.parseColor("#0A0A0A")
                root.setBackgroundColor(rootBg)
            }

            applyToViewGroup(root, accent, mainText, secondText, cardBg, primaryAction, errorColor, alpha)
            WatermarkManager.attachToActivity(activity)
        } catch (t: Throwable) {
            Log.e("ThemeManager", "Safe error applying theme", t)
        }
    }

    fun applyToDialog(dialog: android.app.Dialog) {
        try {
            val ctx = dialog.context
            if (ctx is Activity) {
                applyToActivity(ctx)
            }
            val root = dialog.window?.decorView
            val accent = getCachedAccentColor(ctx)
            val lightTheme = isLightTheme(ctx)
            val mainText = getColor(ctx, KEY_MAIN_TEXT_COLOR, if (lightTheme) "#121212" else "#FFFFFF")
            val secondText = getColor(ctx, KEY_SECOND_TEXT_COLOR, if (lightTheme) "#616161" else "#B0B0B0")
            var cardBg = getColor(ctx, KEY_CARD_BG_COLOR, if (lightTheme) "#FFFFFF" else "#1E1E1E")
            val primaryAction = getColor(ctx, KEY_PRIMARY_ACTION_COLOR, String.format("#%06X", 0xFFFFFF and accent))
            val errorColor = getColor(ctx, KEY_ERROR_COLOR, "#FF1744")

            val isAccentDark = isColorDark(accent)

            if (!lightTheme && (isAccentDark || isColorDark(cardBg))) {
                cardBg = lightenColor(cardBg, 0.20f)
            }

            applyToViewGroup(root, accent, mainText, secondText, cardBg, primaryAction, errorColor, 1f)
        } catch (_: Throwable) {}
    }

    fun applyGradientToImageView(imageView: ImageView, context: Context) {
        try {
            val accent = getCachedAccentColor(context)
            imageView.imageTintList = ColorStateList.valueOf(accent)
        } catch (_: Throwable) {}
    }

    fun applyGradientToImageView(imageView: ImageView, iconRes: Int) {
        try {
            imageView.setImageResource(iconRes)
            if (iconRes == R.drawable.ic_b) {
                imageView.imageTintList = ColorStateList.valueOf(Color.parseColor("#FFD700"))
            } else if (iconRes == R.drawable.ic_subscription_x || iconRes == R.drawable.ic_subscription_badge) {
                imageView.imageTintList = ColorStateList.valueOf(Color.parseColor("#8E24AA"))
            } else {
                val accent = getCachedAccentColor(imageView.context)
                imageView.imageTintList = ColorStateList.valueOf(accent)
            }
        } catch (_: Throwable) {}
    }

    private fun applyToViewGroup(
        view: View?,
        accent: Int,
        mainText: Int,
        secondText: Int,
        cardBg: Int,
        primaryAction: Int,
        errorColor: Int,
        alpha: Float
    ) {
        if (view == null) return

        try {
            val parentName = view.parent?.javaClass?.name ?: ""
            if (parentName.contains("TabLayout") || parentName.contains("SlidingTab")) {
                return
            }

            val resName = try {
                if (view.id != View.NO_ID) view.resources.getResourceEntryName(view.id).lowercase() else ""
            } catch (_: Throwable) { "" }

            val tagStr = (view.tag as? String)?.lowercase().orEmpty()

            val isAccentDark = isColorDark(accent)
            val lightTheme = isLightTheme(view.context)

            if (view.background != null && (tagStr == "card" || view.id == R.id.playerCard ||
                view.background.javaClass.name.contains("Gradient") ||
                view.background.javaClass.name.contains("Shape"))
            ) {
                view.alpha = alpha
            }

            // 1. Buttons
            if (view is Button) {
                AnimationUtils.applyPressScale(view)
                val isSecondary = tagStr.contains("secondary") || resName.contains("secondary") || resName.contains("cancel") || resName.contains("outline") ||
                        view.id == R.id.btnLogOut || view.id == R.id.btnInfo
                if (!isSecondary) {
                    val shape = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 36f
                        setColor(primaryAction)
                    }
                    view.background = shape
                    view.backgroundTintList = null

                    if (isColorLight(primaryAction)) {
                        view.setTextColor(Color.parseColor("#121212"))
                    } else {
                        view.setTextColor(Color.WHITE)
                    }
                } else {
                    view.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                    val strokeC = if (accent == Color.WHITE) Color.parseColor("#121212") else accent
                    if (view is MaterialButton) {
                        view.strokeColor = ColorStateList.valueOf(strokeC)
                    }
                    val secTextColor = if (isColorLight(accent)) Color.parseColor("#121212") else accent
                    view.setTextColor(secTextColor)
                }
            }

            // MaterialCardView & Card outlines
            if (view is com.google.android.material.card.MaterialCardView) {
                if (view.isClickable) {
                    AnimationUtils.applyPressScale(view)
                }
                if (resName.contains("accent") || tagStr.contains("accent")) {
                    view.strokeColor = accent
                }
                if (!resName.contains("accent") && !tagStr.contains("accent")) {
                    view.setCardBackgroundColor(cardBg)
                }
            }

            // 2. ImageViews & ImageButtons
            if (view is ImageView) {
                if (view.isClickable) {
                    AnimationUtils.applyPressScale(view)
                }
                val isAppLogo = tagStr.contains("app_logo") || tagStr.contains("no_tint") ||
                        resName.contains("ivbrandicon") || resName.contains("applogo") ||
                        resName.contains("launcher") || resName.contains("logo")

                val isCurrencyIcon = resName.contains("currency") || resName.contains("bloxys") ||
                        tagStr.contains("currency") || tagStr.contains("gold") ||
                        resName.contains("ic_b") || resName == "ic_b"

                val isSubscriptionIcon = resName.contains("subscription") || tagStr.contains("subscription")

                val isGameMenu = resName.contains("btngamemenu") || resName == "btngamemenu"

                val isTopBarIcon = (resName.contains("topbar") || resName.contains("top_bar") ||
                        resName.contains("toolbar") || resName.contains("header") ||
                        tagStr.contains("topbar") || tagStr.contains("top_bar") ||
                        tagStr.contains("toolbar") || tagStr.contains("header") ||
                        isViewInTopBar(view)) && !isCurrencyIcon && !isSubscriptionIcon && !isGameMenu

                if (isAppLogo) {
                    view.imageTintList = null
                    view.clearColorFilter()
                    view.setImageResource(getBrandIconDrawableRes(view.context))
                } else if (isCurrencyIcon) {
                    view.imageTintList = ColorStateList.valueOf(Color.parseColor("#FFD700"))
                } else if (isSubscriptionIcon) {
                    view.imageTintList = ColorStateList.valueOf(Color.parseColor("#8E24AA"))
                } else if (isGameMenu) {
                    view.imageTintList = ColorStateList.valueOf(secondText)
                } else if (isTopBarIcon) {
                    view.imageTintList = ColorStateList.valueOf(accent)
                } else if (view.id != R.id.ivGameIcon && view !is de.hdodenhof.circleimageview.CircleImageView) {
                    val isOnLight = isViewOnLightBg(view)
                    val iconTint = if (accent == Color.WHITE || (isColorLight(accent) && isOnLight)) Color.parseColor("#121212") else accent
                    view.imageTintList = ColorStateList.valueOf(iconTint)
                }
            }

            // 3. TextViews
            if (view is TextView && view !is Button) {
                val isOnLightBg = isViewOnLightBg(view)
                if (resName.contains("moreitemtitle")) {
                    view.setTextColor(if (lightTheme) Color.parseColor("#121212") else Color.WHITE)
                } else if (tagStr == "error" || resName.contains("error")) {
                    view.setTextColor(errorColor)
                } else if (tagStr == "secondary" || resName.contains("subtitle") || resName.contains("second")) {
                    val targetSecColor = if (isOnLightBg) Color.parseColor("#424242") else secondText
                    view.setTextColor(targetSecColor)
                } else if (tagStr == "main_text") {
                    val targetMainColor = if (isOnLightBg) Color.parseColor("#121212") else mainText
                    view.setTextColor(targetMainColor)
                } else if (tagStr.contains("accent") || tagStr.contains("brand") ||
                    resName.contains("accent") || resName.contains("exp") ||
                    resName.contains("header") || resName.contains("badge") ||
                    resName.contains("highlight") || resName.contains("status") ||
                    resName.contains("streak")
                ) {
                    view.paint.shader = null
                    val accentTextColor = if (isOnLightBg && (accent == Color.WHITE || isColorLight(accent))) Color.parseColor("#121212") else accent
                    view.setTextColor(accentTextColor)
                } else {
                    val defaultText = if (isOnLightBg) Color.parseColor("#121212") else mainText
                    view.setTextColor(defaultText)
                }
            }

            // 4. Input Fields (EditText)
            if (view is EditText) {
                val isOnLightBg = isViewOnLightBg(view)
                if (isOnLightBg) {
                    view.setTextColor(Color.parseColor("#121212"))
                    view.setHintTextColor(Color.parseColor("#666666"))
                } else {
                    view.setTextColor(mainText)
                    view.setHintTextColor(secondText)
                }
            }

            // 5. ProgressBars & SeekBars
            if (view is SeekBar) {
                val barTint = if (accent == Color.WHITE) Color.parseColor("#121212") else accent
                view.progressTintList = ColorStateList.valueOf(barTint)
                view.thumbTintList = ColorStateList.valueOf(barTint)
            } else if (view is ProgressBar) {
                val barTint = if (accent == Color.WHITE) Color.parseColor("#121212") else accent
                view.progressTintList = ColorStateList.valueOf(barTint)
                view.indeterminateTintList = ColorStateList.valueOf(barTint)
            }

            // 6. Switches & CheckBoxes / RadioButtons
            if (view is Switch || view is CompoundButton) {
                // Do not tint switches
            }

            // 7. FloatingActionButton
            if (view is FloatingActionButton) {
                val fabColor = accent
                val shape = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(fabColor)
                }
                view.background = shape
                view.backgroundTintList = ColorStateList.valueOf(fabColor)
                val iconTint = if (isColorLight(fabColor)) Color.BLACK else Color.WHITE
                view.imageTintList = ColorStateList.valueOf(iconTint)
            }

            // 8. TabLayout
            if (view is TabLayout) {
                val tabAccent = if (accent == Color.WHITE) Color.parseColor("#FFFFFF") else accent
                val tabSec = secondText
                view.setSelectedTabIndicatorColor(tabAccent)
                view.tabRippleColor = ColorStateList.valueOf(tabAccent)
                view.setTabTextColors(tabSec, tabAccent)
            }

            // 9. BottomNavigationView
            if (view is com.google.android.material.bottomnavigation.BottomNavigationView) {
                val navAccent = if (accent == Color.WHITE) Color.parseColor("#FFFFFF") else accent
                val navSec = secondText
                view.itemIconTintList = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(navAccent, navSec)
                )
                view.itemTextColor = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(navAccent, navSec)
                )
            }

            // Recursive traversal
            if (view is ViewGroup && !view.javaClass.name.contains("TabLayout")) {
                for (i in 0 until view.childCount) {
                    applyToViewGroup(view.getChildAt(i), accent, mainText, secondText, cardBg, primaryAction, errorColor, alpha)
                }
            }
        } catch (t: Throwable) {
            Log.e("ThemeManager", "Safe error in view tinting", t)
        }
    }

    private fun isViewOnLightBg(view: View): Boolean {
        var parent = view.parent
        while (parent is View) {
            if (parent is com.google.android.material.card.MaterialCardView) {
                val bg = parent.cardBackgroundColor.defaultColor
                if (Color.alpha(bg) > 20 && isColorLight(bg)) return true
            }
            val drawable = parent.background
            if (drawable is android.graphics.drawable.ColorDrawable) {
                val color = drawable.color
                if (Color.alpha(color) > 20 && isColorLight(color)) return true
            }
            parent = parent.parent
        }
        return false
    }

    private fun isViewInTopBar(view: View): Boolean {
        var parent = view.parent
        var depth = 0
        while (parent is View && depth < 4) {
            val parentView = parent as View
            val pResName = try {
                if (parentView.id != View.NO_ID) parentView.resources.getResourceEntryName(parentView.id).lowercase() else ""
            } catch (_: Throwable) { "" }
            val pTag = (parentView.tag as? String)?.lowercase().orEmpty()
            if (pResName.contains("topbar") || pResName.contains("top_bar") || pResName.contains("toolbar") ||
                pTag.contains("topbar") || pTag.contains("top_bar") || pTag.contains("toolbar")) {
                return true
            }
            parent = parentView.parent
            depth++
        }
        return false
    }

    private fun tintDrawable(drawable: Drawable?, color: Int) {
        try {
            drawable?.mutate()?.setColorFilter(color, PorterDuff.Mode.SRC_IN)
        } catch (_: Throwable) {}
    }

    private fun darken(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt()
        val g = (Color.green(color) * factor).toInt()
        val b = (Color.blue(color) * factor).toInt()
        return Color.argb(a, r, g, b)
    }
}
