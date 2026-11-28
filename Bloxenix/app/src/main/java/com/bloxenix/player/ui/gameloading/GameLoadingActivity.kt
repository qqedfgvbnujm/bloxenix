package com.bloxenix.player.ui.gameloading

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.local.DownloadedGamesManager
import com.bloxenix.player.data.repository.GameRepository
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.gameplay.GameplayActivity
import com.bloxenix.player.util.Constants
import java.io.File

class GameLoadingActivity : BaseActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var progressState = mutableStateOf(0)
    private var statusState = mutableStateOf("Connecting...")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID)
        val offline = intent.getBooleanExtra(Constants.EXTRA_OFFLINE, false)
        val serverId = intent.getStringExtra(Constants.EXTRA_SERVER_ID)

        if (gameId == null) {
            finish()
            return
        }

        setContent {
            GameLoadingScreen(
                progress = progressState.value,
                status = statusState.value
            )
        }

        if (offline) {
            loadOfflineAssets(gameId)
        } else {
            loadOnlineAssets(gameId, serverId)
        }
    }

    private fun loadOfflineAssets(gameId: String) {
        val localGame = DownloadedGamesManager.getDownloadedGame(this, gameId)
        if (localGame?.localWorldPath == null) {
            finish()
            return
        }
        simulateProgress {
            val worldFile = File(localGame.localWorldPath!!)
            launchGameplay(gameId, worldFile.readText(), null)
        }
    }

    private fun loadOnlineAssets(gameId: String, serverId: String?) {
        GameRepository.getGameById(
            gameId,
            onSuccess = { game ->
                if (game == null) {
                    finish()
                    return@getGameById
                }
                statusState.value = "Loading assets"
                simulateProgress {
                    launchGameplay(gameId, "{}", serverId)
                }
            },
            onError = {
                finish()
            }
        )
    }

    private fun simulateProgress(onComplete: () -> Unit) {
        var progress = 0
        val runnable = object : Runnable {
            override fun run() {
                progress += 20
                progressState.value = progress.coerceAtMost(100)
                if (progress < 100) {
                    handler.postDelayed(this, 120)
                } else {
                    onComplete()
                }
            }
        }
        handler.post(runnable)
    }

    private fun launchGameplay(gameId: String, worldJson: String, serverId: String?) {
        val intent = Intent(this, GameplayActivity::class.java)
        intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
        intent.putExtra("world_json", worldJson)
        if (serverId != null) intent.putExtra(Constants.EXTRA_SERVER_ID, serverId)
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}

@Composable
fun GameLoadingScreen(
    progress: Int,
    status: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = status,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.text_primary)
            )
            Spacer(modifier = Modifier.height(16.dp))
            LinearProgressIndicator(
                progress = { (progress.toFloat() / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$progress%",
                fontSize = 14.sp,
                color = colorResource(R.color.text_secondary)
            )
        }
    }
}
