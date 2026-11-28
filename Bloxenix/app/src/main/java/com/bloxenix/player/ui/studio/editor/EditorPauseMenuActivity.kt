package com.bloxenix.player.ui.studio.editor

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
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
import com.bloxenix.player.engine.editor.EditorState
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.BloxenixTheme
import com.google.gson.Gson

class EditorPauseMenuActivity : AppCompatActivity() {

    private var duplicateCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val worldJson = intent.getStringExtra("world_json") ?: "{}"
        val worldData = Gson().fromJson(worldJson, com.bloxenix.player.data.model.WorldData::class.java)
        val editorState = EditorState(worldData)
        val duplicateGroups = editorState.findDuplicateBlocks()
        duplicateCount = duplicateGroups.sumOf { it.size - 1 }

        setContent {
            BloxenixTheme {
                EditorPauseMenuScreen(
                    duplicateCount = duplicateCount,
                    onClose = { finish() },
                    onContinue = { finish() },
                    onSave = { returnWithAction("save") },
                    onSaveExit = { returnWithAction("save_exit") },
                    onExitNoSave = {
                        AppCustomDialog(
                            context = this,
                            title = "Exit without saving?",
                            message = "All unsaved changes will be lost.",
                            positiveText = "Exit",
                            negativeText = "Cancel",
                            onPositive = { returnWithAction("exit_no_save") }
                        ).show()
                    },
                    onSettings = { startActivity(Intent(this, EditorSettingsActivity::class.java)) },
                    onRemoveDuplicates = {
                        AppCustomDialog(
                            context = this,
                            title = "Delete duplicate blocks",
                            message = "Delete $duplicateCount duplicate blocks? This cannot be undone.",
                            positiveText = "Delete",
                            negativeText = "Cancel",
                            onPositive = { returnWithAction("remove_duplicates") }
                        ).show()
                    }
                )
            }
        }
    }

    private fun returnWithAction(action: String) {
        val result = Intent()
        result.putExtra("editor_pause_action", action)
        setResult(RESULT_OK, result)
        finish()
    }
}

@Composable
fun EditorPauseMenuScreen(
    duplicateCount: Int,
    onClose: () -> Unit,
    onContinue: () -> Unit,
    onSave: () -> Unit,
    onSaveExit: () -> Unit,
    onExitNoSave: () -> Unit,
    onSettings: () -> Unit,
    onRemoveDuplicates: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorResource(R.color.background_primary)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Editor Pause Menu",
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
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onContinue,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("▶ Continue Editing", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onSave,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorResource(R.color.gold_bloxys),
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("💾 Save", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onSaveExit,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorResource(R.color.surface_elevated),
                                contentColor = colorResource(R.color.text_primary)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("💾 Save & Exit", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onSettings,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorResource(R.color.surface_elevated),
                                contentColor = colorResource(R.color.text_primary)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("⚙ Editor Settings", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onRemoveDuplicates,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorResource(R.color.surface_elevated),
                                contentColor = colorResource(R.color.bloxenix_cyan)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("🗑 Delete duplicate blocks ($duplicateCount)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = colorResource(R.color.divider)
                        )

                        Button(
                            onClick = onExitNoSave,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorResource(R.color.error_red),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("❌ Exit without saving", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
