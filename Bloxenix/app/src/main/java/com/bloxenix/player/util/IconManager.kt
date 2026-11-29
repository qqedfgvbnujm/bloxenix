package com.bloxenix.player.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import kotlin.math.sqrt

object IconManager {
    private val colorToSuffix = linkedMapOf(
        "#E53935" to "Red", "#FB8C00" to "Orange", "#FDD835" to "Yellow",
        "#43A047" to "Green", "#00ACC1" to "Cyan", "#1E88E5" to "Blue",
        "#8E24AA" to "Purple", "#FFFFFF" to "White", "#9E9E9E" to "Gray", "#121212" to "Black"
    )
    private val darkAliases = colorToSuffix.mapValues { (_, suffix) ->
        if (suffix == "Black") "com.bloxenix.player.IconWhite" else "com.bloxenix.player.Icon$suffix"
    }
    private val lightAliases = colorToSuffix.mapValues { (_, suffix) -> "com.bloxenix.player.IconLight$suffix" }
    private val iconAliases = (darkAliases.values + lightAliases.values).distinct()

    fun findClosestIconColor(hexColor: String): String {
        val cleanHex = hexColor.trim().let { if (it.startsWith("#")) it.uppercase() else "#${it.uppercase()}" }
        colorToSuffix.keys.firstOrNull { it == cleanHex }?.let { return it }
        val target = try { Color.parseColor(cleanHex) } catch (_: Throwable) { Color.parseColor("#E53935") }
        var closest = "#E53935"
        var minDistance = Double.MAX_VALUE
        for (hex in colorToSuffix.keys) {
            val color = try { Color.parseColor(hex) } catch (_: Throwable) { continue }
            val dr = Color.red(target) - Color.red(color)
            val dg = Color.green(target) - Color.green(color)
            val db = Color.blue(target) - Color.blue(color)
            val distance = sqrt((dr * dr + dg * dg + db * db).toDouble())
            if (distance < minDistance) { minDistance = distance; closest = hex }
        }
        return closest
    }

    fun updateIcon(context: Context, hexColor: String) {
        try {
            val matchedHex = findClosestIconColor(hexColor)
            val aliases = if (ThemeManager.isLightTheme(context)) lightAliases else darkAliases
            val targetAlias = aliases[matchedHex] ?: return
            val pm = context.packageManager
            for (alias in iconAliases) {
                val component = ComponentName(context, alias)
                val current = try { pm.getComponentEnabledSetting(component) } catch (_: Throwable) { continue }
                val target = if (alias == targetAlias) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                if (current != target) pm.setComponentEnabledSetting(component, target, PackageManager.DONT_KILL_APP)
            }
        } catch (t: Throwable) {
            android.util.Log.e("IconManager", "Failed to update launcher icon safely: ${t.localizedMessage}")
        }
    }
}
