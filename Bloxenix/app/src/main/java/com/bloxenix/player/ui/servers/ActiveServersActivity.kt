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
                onServerClick = { server -> joinServer(server) },
                onApplyFilters = { minPlayers, maxPlayers, minAgeMs, maxAgeMs, sortDescending ->
                    loadServers(minPlayers, maxPlayers, minAgeMs, maxAgeMs, sortDescending)
                }
            )
        }

        loadServers()
    }

    private fun loadServers(
        minPlayers: Int = 0,
        maxPlayers: Int = Int.MAX_VALUE,
        minAgeMs: Long = 0L,
        maxAgeMs: Long = Constants.SERVER_MAX_AGE_MS,
        sortDescending: Boolean = true
    ) {
        ServerRepository.getServersForGame(
            gameId = gameId,
            minPlayers = minPlayers,
            maxPlayers = maxPlayers,
            minAgeMs = minAgeMs,
            maxAgeMs = maxAgeMs,
            sortDescending = sortDescending,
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
    onServerClick: (Server) -> Unit,
    onApplyFilters: (Int, Int, Long, Long, Boolean) -> Unit
) {
    var playerRange by remember { mutableStateOf(0f..100f) }
    var ageRangeHours by remember { mutableStateOf(0f..168f) }
    var sortDescending by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Players: ${playerRange.start.toInt()}–${playerRange.endInclusive.toInt()}",
                    color = colorResource(R.color.text_primary)
                )
                RangeSlider(
                    value = playerRange,
                    onValueChange = { playerRange = it },
                    valueRange = 0f..100f
                )
                Text(
                    text = "Server age: ${ageRangeHours.start.toInt()}–${ageRangeHours.endInclusive.toInt()} hours",
                    color = colorResource(R.color.text_primary)
                )
                RangeSlider(
                    value = ageRangeHours,
                    onValueChange = { ageRangeHours = it },
                    valueRange = 0f..168f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Sort by players", color = colorResource(R.color.text_primary))
                    FilterChip(
                        selected = sortDescending,
                        onClick = { sortDescending = !sortDescending },
                        label = { Text(if (sortDescending) "Most first" else "Fewest first") }
                    )
                }
                Button(
                    onClick = {
                        onApplyFilters(
                            playerRange.start.toInt(),
                            playerRange.endInclusive.toInt(),
                            playerRange.start.let { ageRangeHours.start.toLong() } * 60L * 60L * 1000L,
                            ageRangeHours.endInclusive.toLong() * 60L * 60L * 1000L,
                            sortDescending
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apply filters")
                }
            }

            if (servers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No active servers found",
                        color = colorResource(R.color.text_secondary)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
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
