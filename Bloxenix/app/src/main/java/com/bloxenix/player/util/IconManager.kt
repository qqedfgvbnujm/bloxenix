package com.bloxenix.player.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import kotlin.math.sqrt

object IconManager {

    private val iconAliases = listOf(
        "com.bloxenix.player.IconRed",
        "com.bloxenix.player.IconOrange",
        "com.bloxenix.player.IconYellow",
        "com.bloxenix.player.IconGreen",
        "com.bloxenix.player.IconCyan",
        "com.bloxenix.player.IconBlue",
        "com.bloxenix.player.IconPurple",
        "com.bloxenix.player.IconWhite",
        "com.bloxenix.player.IconGray",
        "com.bloxenix.player.IconDark"
    )

    private val colorToAlias = mapOf(
        "#E53935" to "com.bloxenix.player.IconRed",
        "#FB8C00" to "com.bloxenix.player.IconOrange",
        "#FDD835" to "com.bloxenix.player.IconYellow",
        "#43A047" to "com.bloxenix.player.IconGreen",
        "#00ACC1" to "com.bloxenix.player.IconCyan",
        "#1E88E5" to "com.bloxenix.player.IconBlue",
        "#8E24AA" to "com.bloxenix.player.IconPurple",
        "#FFFFFF" to "com.bloxenix.player.IconWhite",
        "#9E9E9E" to "com.bloxenix.player.IconGray",
        "#121212" to "com.bloxenix.player.IconDark"
    )

    fun findClosestIconColor(hexColor: String): String {
        val cleanHex = hexColor.trim().let { if (it.startsWith("#")) it.uppercase() else "#${it.uppercase()}" }
        for (hex in colorToAlias.keys) {
            if (hex.uppercase() == cleanHex) {
                return hex
            }
        }

        val targetColor = try {
            Color.parseColor(cleanHex)
        } catch (_: Throwable) {
            Color.parseColor("#E53935")
        }
        val targetR = Color.red(targetColor)
        val targetG = Color.green(targetColor)
        val targetB = Color.blue(targetColor)

        var closestHex = "#E53935"
        var minDistance = Double.MAX_VALUE

        for ((hex, _) in colorToAlias) {
            val c = try { Color.parseColor(hex) } catch (_: Throwable) { continue }
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)

            val dist = sqrt(
                ((targetR - r) * (targetR - r) +
                 (targetG - g) * (targetG - g) +
                 (targetB - b) * (targetB - b)).toDouble()
            )
            if (dist < minDistance) {
                minDistance = dist
                closestHex = hex
            }
        }
        return closestHex
    }

    fun updateIcon(context: Context, hexColor: String) {
        try {
            val matchedHex = findClosestIconColor(hexColor)
            val targetAlias = colorToAlias[matchedHex] ?: return
            val pm = context.packageManager

            for (alias in iconAliases) {
                val component = ComponentName(context, alias)
                val currentState = try { pm.getComponentEnabledSetting(component) } catch (_: Throwable) { continue }
                val targetState = if (alias == targetAlias) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }

                if (currentState != targetState) {
                    pm.setComponentEnabledSetting(
                        component,
                        targetState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        } catch (t: Throwable) {
            android.util.Log.e("IconManager", "Failed to update icon alias safely: ${t.localizedMessage}")
        }
    }
}
