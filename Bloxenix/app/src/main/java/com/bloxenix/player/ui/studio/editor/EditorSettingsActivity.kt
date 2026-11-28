package com.bloxenix.player.ui.studio.editor

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.util.BloxenixTheme

class EditorSettingsActivity : AppCompatActivity() {

    private var moveGridStepState = mutableStateOf(10)
    private var rotateGridStepState = mutableStateOf(15)
    private var skyboxState = mutableStateOf("Day")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("bloxenix_editor_settings", Context.MODE_PRIVATE)
        moveGridStepState.value = prefs.getInt("moveGridStep", 10)
        rotateGridStepState.value = prefs.getInt("rotateGridStep", 15)
        skyboxState.value = prefs.getString("skyboxType", "Day") ?: "Day"

        setContent {
            BloxenixTheme {
                EditorSettingsScreen(
                    moveGridStep = moveGridStepState.value,
                    rotateGridStep = rotateGridStepState.value,
                    skybox = skyboxState.value,
                    onMoveGridChange = {
                        moveGridStepState.value = it
                        prefs.edit().putInt("moveGridStep", it).apply()
                    },
                    onRotateGridChange = {
                        rotateGridStepState.value = it
                        prefs.edit().putInt("rotateGridStep", it).apply()
                    },
                    onSkyboxChange = {
                        skyboxState.value = it
                        prefs.edit().putString("skyboxType", it).apply()
                    },
                    onClose = { finish() }
                )
            }
        }
    }
}

val skyboxOptions = listOf("Day", "Night", "Sunset", "Space")

@Composable
fun EditorSettingsScreen(
    moveGridStep: Int,
    rotateGridStep: Int,
    skybox: String,
    onMoveGridChange: (Int) -> Unit,
    onRotateGridChange: (Int) -> Unit,
    onSkyboxChange: (String) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorResource(R.color.background_primary)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Editor Settings",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.gold_bloxys)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = colorResource(R.color.text_primary)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Move Grid Step Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Move Grid Step",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.text_primary)
                        )
                        Text(
                            text = "Current: ${moveGridStep / 10f} studs",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.gold_bloxys),
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                        )
                        Slider(
                            value = moveGridStep.toFloat(),
                            onValueChange = { onMoveGridChange(it.toInt()) },
                            valueRange = 1f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = colorResource(R.color.gold_bloxys),
                                activeTrackColor = colorResource(R.color.gold_bloxys),
                                inactiveTrackColor = colorResource(R.color.divider)
                            )
                        )
                    }
                }

                // Rotate Grid Step Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Rotate Grid Step",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.text_primary)
                        )
                        Text(
                            text = "Current: $rotateGridStep°",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.gold_bloxys),
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                        )
                        Slider(
                            value = rotateGridStep.toFloat(),
                            onValueChange = { onRotateGridChange(it.toInt()) },
                            valueRange = 1f..90f,
                            colors = SliderDefaults.colors(
                                thumbColor = colorResource(R.color.gold_bloxys),
                                activeTrackColor = colorResource(R.color.gold_bloxys),
                                inactiveTrackColor = colorResource(R.color.divider)
                            )
                        )
                    }
                }

                // Skybox Atmosphere Selection Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Skybox Atmosphere",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.text_primary)
                        )
                        Text(
                            text = "Select environment lighting & background style:",
                            fontSize = 12.sp,
                            color = colorResource(R.color.text_secondary),
                            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            skyboxOptions.forEach { option ->
                                FilterChip(
                                    selected = skybox == option,
                                    onClick = { onSkyboxChange(option) },
                                    label = { Text(option, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colorResource(R.color.gold_bloxys),
                                        selectedLabelColor = Color.Black,
                                        containerColor = colorResource(R.color.surface_elevated),
                                        labelColor = colorResource(R.color.text_primary)
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
