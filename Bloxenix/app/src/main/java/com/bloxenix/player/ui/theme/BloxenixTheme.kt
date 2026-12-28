package com.bloxenix.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import com.bloxenix.player.R
import com.bloxenix.player.util.ThemeManager

val BloxenixRed = Color(0xFFFF4B4B)
val BloxenixRedDark = Color(0xFFD32F2F)
val BackgroundPrimary = Color(0xFF0A0A0A)
val BackgroundSecondary = Color(0xFF141414)
val BackgroundCard = Color(0xFF1E1E1E)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF9E9E9E)
val GoldBloxys = Color(0xFFFFD700)

@Composable
fun BloxenixTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val accentInt = ThemeManager.getCachedAccentColor(context)
    val accent = Color(accentInt)
    val background = colorResource(R.color.background_primary)
    val surface = colorResource(R.color.background_card)
    val elevated = colorResource(R.color.surface_elevated)
    val text = colorResource(R.color.text_primary)
    val scheme = if (ThemeManager.isLightTheme(context)) {
        lightColorScheme(
            primary = accent,
            onPrimary = if (ThemeManager.isColorLight(accentInt)) Color.Black else Color.White,
            primaryContainer = elevated,
            onPrimaryContainer = text,
            secondary = colorResource(R.color.gold_bloxys),
            onSecondary = Color.Black,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = elevated,
            onSurfaceVariant = text,
            outline = colorResource(R.color.divider)
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = if (ThemeManager.isColorLight(accentInt)) Color.Black else Color.White,
            primaryContainer = Color(ThemeManager.darkenColor(accentInt, 0.25f)),
            secondary = BackgroundSecondary,
            onSecondary = TextPrimary,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = elevated
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
