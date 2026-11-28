package com.bloxenix.player.ui.studio

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bloxenix.player.R
import com.bloxenix.player.data.model.CustomWatermarkConfig
import com.bloxenix.player.data.model.WatermarkTextItem
import com.bloxenix.player.util.WatermarkManager

@Composable
fun WatermarkEditorDialog(
    gameId: String,
    hasGameIcon: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val initialConfig = remember(gameId) {
        WatermarkManager.getCustomWatermark(context, gameId) ?: CustomWatermarkConfig()
    }

    var showGameIcon by remember { mutableStateOf(initialConfig.showGameIcon) }
    val textItems = remember { mutableStateListOf<WatermarkTextItem>().apply { addAll(initialConfig.textItems) } }

    var editingItem by remember { mutableStateOf<WatermarkTextItem?>(null) }
    var editTextValue by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(20.dp),
            color = colorResource(R.color.background_card)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Dialog Title
                Text(
                    text = "Custom Screenshot Watermark Editor",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Rainbow Gradient Preview Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFFFF1744),
                                    Color(0xFFFF9100),
                                    Color(0xFFFFEA00),
                                    Color(0xFF00E676),
                                    Color(0xFF00B0FF),
                                    Color(0xFF651FFF),
                                    Color(0xFFD500F9)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Placeholder Text in Center
                    Text(
                        text = "Your game content will show here.\nThis game screenshot watermark will only apply to your game.",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )

                    // Render Game Icon if added
                    if (showGameIcon) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                                .background(Color.Black.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_b),
                                contentDescription = "Game Icon",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    // Render Text Items (Max 3)
                    textItems.take(3).forEach { item ->
                        Box(
                            modifier = Modifier
                                .align(
                                    when (textItems.indexOf(item)) {
                                        0 -> Alignment.TopStart
                                        1 -> Alignment.BottomStart
                                        else -> Alignment.BottomEnd
                                    }
                                )
                                .padding(12.dp)
                                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Text Content (Click to edit)
                                Text(
                                    text = item.text,
                                    color = Color.White,
                                    fontSize = (13 * item.scale).sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable {
                                            editingItem = item
                                            editTextValue = item.text
                                        }
                                        .padding(end = 4.dp)
                                )

                                // Scale Controls (- / +)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .background(Color.Gray, CircleShape)
                                            .clickable {
                                                val newScale = (item.scale - 0.15f).coerceAtLeast(0.5f)
                                                val idx = textItems.indexOf(item)
                                                if (idx >= 0) textItems[idx] = item.copy(scale = newScale)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("-", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Spacer(modifier = Modifier.width(2.dp))

                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .background(Color.Gray, CircleShape)
                                            .clickable {
                                                val newScale = (item.scale + 0.15f).coerceAtMost(1.75f)
                                                val idx = textItems.indexOf(item)
                                                if (idx >= 0) textItems[idx] = item.copy(scale = newScale)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("+", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.width(4.dp))

                                // Delete Button (Top-Right of item)
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(Color.Red, CircleShape)
                                        .clickable {
                                            textItems.remove(item)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("✕", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Control Buttons below preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Button to add Game Icon
                    OutlinedButton(
                        onClick = {
                            if (!hasGameIcon) {
                                Toast.makeText(context, "Game icon is not added by author yet", Toast.LENGTH_SHORT).show()
                            } else {
                                showGameIcon = !showGameIcon
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (showGameIcon) "Remove Icon" else "+ Game Icon", fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Button to add Text (Max 3)
                    OutlinedButton(
                        onClick = {
                            if (textItems.size >= 3) {
                                Toast.makeText(context, "Maximum 3 text elements allowed", Toast.LENGTH_SHORT).show()
                            } else {
                                textItems.add(WatermarkTextItem(text = "Click to edit this text"))
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ Text", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Save & Cancel Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            val config = CustomWatermarkConfig(
                                showGameIcon = showGameIcon,
                                textItems = textItems.toMutableList()
                            )
                            WatermarkManager.saveCustomWatermark(context, gameId, config)
                            Toast.makeText(context, "Custom watermark saved!", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    ) {
                        Text("Save Watermark")
                    }
                }
            }
        }
    }

    // Dialog for Editing Text Content
    editingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Edit Watermark Text") },
            text = {
                OutlinedTextField(
                    value = editTextValue,
                    onValueChange = { editTextValue = it },
                    label = { Text("Watermark text") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalText = editTextValue.trim().ifEmpty { "Click to edit this text" }
                        val idx = textItems.indexOf(item)
                        if (idx >= 0) {
                            textItems[idx] = item.copy(text = finalText)
                        }
                        editingItem = null
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
