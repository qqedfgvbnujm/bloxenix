package com.bloxenix.player.ui.gameplay

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.bloxenix.player.data.session.SessionManager
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.appcompat.app.AppCompatActivity
import com.bloxenix.player.R
import com.bloxenix.player.data.model.RemotePlayer
import com.bloxenix.player.data.supabase.SupabaseClient
import com.bloxenix.player.ui.main.MainActivity
import com.bloxenix.player.ui.servers.ActiveServersActivity
import com.bloxenix.player.ui.settings.SettingsActivity
import com.bloxenix.player.util.Constants

class PauseMenuActivity : AppCompatActivity() {

    private var serverId: String = ""
    private var gameId: String = ""
    private var isServerOwner by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        serverId = intent.getStringExtra(Constants.EXTRA_SERVER_ID) ?: ""
        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: ""

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                PauseMenuScreen(
                    serverId = serverId,
                    gameId = gameId,
                    isServerOwner = isServerOwner,
                    onShutdown = { confirmServerShutdown() },
                    onContinue = { finish() },
                    onRespawn = { isSilent ->
                        val msg = if (isSilent) "Respawned silently" else "Respawned"
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onLeave = { _ ->
                        if (serverId.isEmpty()) {
                            finishToMain()
                        } else {
                            SupabaseClient.leaveGameServer(
                                context = this,
                                serverId = serverId,
                                onSuccess = { finishToMain() },
                                onError = { message ->
                                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                                    finishToMain()
                                }
                            )
                        }
                    },
                    onOpenSettings = {
                        val intent = Intent(this, SettingsActivity::class.java)
                        intent.putExtra("extra_settings_tab", "in_game")
                        startActivity(intent)
                    },
                    onOpenOtherServers = {
                        val intent = Intent(this, ActiveServersActivity::class.java)
                        intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
                        startActivity(intent)
                    }
                )
            }
        }

        if (serverId.isNotBlank()) {
            SupabaseClient.getRecord(
                context = this,
                collectionId = "servers",
                documentId = serverId,
                onSuccess = { server ->
                    val ownerId = server.get("ownerId")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    runOnUiThread { isServerOwner = ownerId.isNotBlank() && ownerId == SessionManager.currentUserId() }
                },
                onError = {}
            )
        }
    }

    private fun confirmServerShutdown() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Shut down server?")
            .setMessage("This will close the server for every player and remove it from the server list.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Shut down") { _, _ ->
                SupabaseClient.shutdownGameServer(
                    context = this,
                    serverId = serverId,
                    onSuccess = { finishToMain() },
                    onError = { message -> Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
                )
            }
            .show()
    }

    private fun finishToMain() {
        setResult(RESULT_OK, Intent().putExtra("return_to_main", true))
        finish()
    }
}

@Composable
fun PauseMenuScreen(
    serverId: String,
    gameId: String,
    isServerOwner: Boolean,
    onShutdown: () -> Unit,
    onContinue: () -> Unit,
    onRespawn: (isSilent: Boolean) -> Unit,
    onLeave: (isSilent: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOtherServers: () -> Unit
) {
    var isRespawnSilent by remember { mutableStateOf(false) }
    var isLeaveSilent by remember { mutableStateOf(false) }

    // Mock players list for current server
    val players = remember {
        listOf(
            RemotePlayer(userId = "player_1", nickname = "Player One"),
            RemotePlayer(userId = "player_2", nickname = "Player Two")
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary).copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f)
                .clip(RoundedCornerShape(20.dp))
                .background(colorResource(R.color.background_card))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left Panel: Server Info Stats
            Card(
                modifier = Modifier
                    .weight(0.28f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Server Info",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Server ID: ${serverId.ifEmpty { "Local" }}", fontSize = 12.sp, color = colorResource(R.color.text_secondary))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Players: ${players.size} / 100", fontSize = 13.sp, color = colorResource(R.color.text_secondary))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Uptime: 04m 12s", fontSize = 13.sp, color = colorResource(R.color.text_secondary))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Ping: 24 ms", fontSize = 13.sp, color = colorResource(R.color.text_secondary))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Speed: R: 14 KB/s · W: 8 KB/s", fontSize = 12.sp, color = colorResource(R.color.text_secondary))
                }
            }

            // Center Panel: Pause Menu Action Buttons
            Card(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Game Paused",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 1. Continue playing
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Continue playing", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 2. Respawn (Split Button)
                    SplitActionButton(
                        label = if (isRespawnSilent) "Respawn silently" else "Respawn",
                        onClickMain = { onRespawn(isRespawnSilent) },
                        onClickSplit = { isRespawnSilent = !isRespawnSilent }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // 3. Leave (Split Button)
                    SplitActionButton(
                        label = if (isLeaveSilent) "Leave silently" else "Leave",
                        onClickMain = { onLeave(isLeaveSilent) },
                        onClickSplit = { isLeaveSilent = !isLeaveSilent }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (isServerOwner && serverId.isNotBlank()) {
                        Button(
                            onClick = onShutdown,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Shut down server", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // 4. Settings
                    Button(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.background_secondary),
                            contentColor = colorResource(R.color.text_primary)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Settings", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 5. Other servers
                    Button(
                        onClick = onOpenOtherServers,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.background_secondary),
                            contentColor = colorResource(R.color.text_primary)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Other servers", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Right Panel: Players on Server List
            Card(
                modifier = Modifier
                    .weight(0.28f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Players Here",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(players) { player ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = player.nickname.take(1).uppercase(),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Column {
                                        Text(
                                            text = player.nickname,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colorResource(R.color.text_primary)
                                        )
                                        Text(
                                            text = player.userId,
                                            fontSize = 10.sp,
                                            color = colorResource(R.color.text_secondary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SplitActionButton(
    label: String,
    onClickMain: () -> Unit,
    onClickSplit: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp)),
        color = colorResource(R.color.background_secondary)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Main Button Section
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onClickMain() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
            }

            // Divider Line
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight(0.6f)
                    .background(colorResource(R.color.divider))
            )

            // Right Split Toggle Section
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .clickable { onClickSplit() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⇄",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
