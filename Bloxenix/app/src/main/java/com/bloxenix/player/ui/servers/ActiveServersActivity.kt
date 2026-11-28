package com.bloxenix.player.ui.servers

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Server
import com.bloxenix.player.data.repository.ServerRepository
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.gameloading.GameLoadingActivity
import com.bloxenix.player.util.Constants

class ActiveServersActivity : BaseActivity() {

    private var serversState = mutableStateOf<List<Server>>(emptyList())
    private lateinit var gameId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: run {
            finish()
            return
        }

        setContent {
            ActiveServersScreen(
                servers = serversState.value,
                onClose = { finish() },
                onServerClick = { server -> joinServer(server) }
            )
        }

        loadServers()
    }

    private fun loadServers() {
        ServerRepository.getServersForGame(
            gameId = gameId,
            minPlayers = 0,
            maxPlayers = Int.MAX_VALUE,
            minAgeMs = 0L,
            maxAgeMs = Constants.SERVER_MAX_AGE_MS,
            sortDescending = true,
            onSuccess = { servers ->
                serversState.value = servers
            },
            onError = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
        )
    }

    private fun joinServer(server: Server) {
        val intent = Intent(this, GameLoadingActivity::class.java)
        intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
        intent.putExtra(Constants.EXTRA_SERVER_ID, server.id)
        startActivity(intent)
    }
}

@Composable
fun ActiveServersScreen(
    servers: List<Server>,
    onClose: () -> Unit,
    onServerClick: (Server) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary))
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Active Servers",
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

            if (servers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No active servers found", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(servers) { server ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onServerClick(server) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Server #${server.id.take(6)}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorResource(R.color.text_primary)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Players: ${server.currentPlayers}/${server.maxPlayers}",
                                    fontSize = 14.sp,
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
