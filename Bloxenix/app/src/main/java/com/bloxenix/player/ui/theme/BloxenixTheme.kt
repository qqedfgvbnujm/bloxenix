package com.bloxenix.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BloxenixRed = Color(0xFFFF4B4B)
val BloxenixRedDark = Color(0xFFD32F2F)
val BackgroundPrimary = Color(0xFF0A0A0A)
val BackgroundSecondary = Color(0xFF141414)
val BackgroundCard = Color(0xFF1E1E1E)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF9E9E9E)
val GoldBloxys = Color(0xFFFFD700)

private val DarkColorScheme = darkColorScheme(
    primary = BloxenixRed,
    onPrimary = Color.White,
    primaryContainer = BloxenixRedDark,
    secondary = BackgroundSecondary,
    onSecondary = TextPrimary,
    background = BackgroundPrimary,
    onBackground = TextPrimary,
    surface = BackgroundCard,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF252525)
)

@Composable
fun BloxenixTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
