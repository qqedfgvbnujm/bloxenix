package com.bloxenix.player.ui.settings

import android.os.Bundle
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.IconManager
import com.bloxenix.player.util.ThemeManager
import com.bloxenix.player.ui.theme.BloxenixTheme

class ThemeManagerActivity : BaseActivity() {

    private var primaryColorState = mutableStateOf("#E53935")
    private var gradientColorState = mutableStateOf("#FB8C00")
    private var gradientEnabledState = mutableStateOf(false)
    private var lightThemeState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            primaryColorState.value = ThemeManager.getCachedAccentColor(this).toHex()
            gradientColorState.value = ThemeManager.getGradientColor2(this).toHex()
            gradientEnabledState.value = ThemeManager.isGradientEnabled(this)
            lightThemeState.value = ThemeManager.isLightTheme(this)
        } catch (_: Exception) {}

        setContent {
            BloxenixTheme {
            ThemeManagerScreen(
                primaryColor = primaryColorState.value,
                gradientColor = gradientColorState.value,
                gradientEnabled = gradientEnabledState.value,
                lightTheme = lightThemeState.value,
                onLightThemeChange = {
                    ThemeManager.setLightTheme(this, it)
                    lightThemeState.value = ThemeManager.isLightTheme(this)
                    primaryColorState.value = String.format("#%06X", 0xFFFFFF and ThemeManager.getCachedAccentColor(this))
                },
                onPrimaryColorChange = { primaryColorState.value = it },
                onGradientColorChange = { gradientColorState.value = it },
                onGradientEnabledChange = { gradientEnabledState.value = it },
                onClose = { finish() },
                onApply = {
                    try {
                        if (primaryColorState.value.isNotEmpty()) {
                            val parsedPrimary = ThemeManager.parseCustomColorString(primaryColorState.value).hex
                            AndroidColor.parseColor(parsedPrimary)
                            ThemeManager.cacheAccentColor(this, parsedPrimary)
                            IconManager.updateIcon(this, parsedPrimary)
                        }
                        if (gradientColorState.value.isNotEmpty()) {
                            ThemeManager.saveGradientColor2(this, gradientColorState.value)
                        }
                        ThemeManager.saveGradientEnabled(this, gradientEnabledState.value)
                        ThemeManager.applyToActivity(this)
                        finish()
                    } catch (_: Exception) {
                        finish()
                    }
                }
            )
            }
        }
    }

    private fun Int.toHex(): String = String.format("#%06X", (0xFFFFFF and this))
}

@Composable
fun ThemeManagerScreen(
    primaryColor: String,
    gradientColor: String,
    gradientEnabled: Boolean,
    lightTheme: Boolean,
    onLightThemeChange: (Boolean) -> Unit,
    onPrimaryColorChange: (String) -> Unit,
    onGradientColorChange: (String) -> Unit,
    onGradientEnabledChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onApply: () -> Unit
) {
    val presets = listOf(
        "Red" to "#E53935",
        "Orange" to "#FB8C00",
        "Yellow" to "#FDD835",
        "Green" to "#43A047",
        "Cyan" to "#00ACC1",
        "Blue" to "#1E88E5",
        "Purple" to "#8E24AA",
        "Gray" to "#9E9E9E",
        "Black" to "#121212"
    )

    val c1 = remember(primaryColor) {
        try {
            val res = ThemeManager.parseCustomColorString(primaryColor)
            Color(android.graphics.Color.parseColor(res.hex))
        } catch (_: Exception) { Color.Red }
    }
    val c2 = remember(gradientColor) {
        try {
            val res = ThemeManager.parseCustomColorString(gradientColor)
            Color(android.graphics.Color.parseColor(res.hex))
        } catch (_: Exception) { Color.Yellow }
    }

    val previewBrush = remember(c1, c2, gradientEnabled) {
        if (gradientEnabled) {
            Brush.linearGradient(listOf(c1, c2))
        } else {
            Brush.linearGradient(listOf(c1, c1))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Theme Customization",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = colorResource(R.color.text_primary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Light theme",
                            fontWeight = FontWeight.SemiBold,
                            color = colorResource(R.color.text_primary)
                        )
                        Text(
                            text = "Use a light app appearance",
                            fontSize = 12.sp,
                            color = colorResource(R.color.text_secondary)
                        )
                    }
                    Switch(
                        checked = lightTheme,
                        onCheckedChange = onLightThemeChange
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Live Gradient Preview Card
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(previewBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Live Theme Gradient Preview",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Preset Swatches
            Text(text = "Color Presets:", fontWeight = FontWeight.Bold, color = colorResource(R.color.text_primary))
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets) { (name, hex) ->
                    Button(
                        onClick = { onPrimaryColorChange(hex) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { Color.Gray }
                        )
                    ) {
                        Text(name, color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = primaryColor,
                onValueChange = onPrimaryColorChange,
                label = { Text("Color (Hex #E53935, #f00, or cmyk(0,100,100,0,80%))") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Enable Gradient Mode", color = colorResource(R.color.text_primary), fontWeight = FontWeight.Bold)
                Switch(
                    checked = gradientEnabled,
                    onCheckedChange = onGradientEnabledChange
                )
            }

            if (gradientEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = gradientColor,
                    onValueChange = onGradientColorChange,
                    label = { Text("Secondary Gradient Color (e.g. #FB8C00 or #f80)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onApply,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Apply Theme & Save")
            }
        }
    }
}
