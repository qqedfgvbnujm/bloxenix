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
    private var errorState = mutableStateOf<String?>(null)
    private var retryAvailableState = mutableStateOf(false)
    private var retryAction: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID)
        val offline = intent.getBooleanExtra(Constants.EXTRA_OFFLINE, false)
        val serverId = intent.getStringExtra(Constants.EXTRA_SERVER_ID)

        setContent {
            GameLoadingScreen(
                progress = progressState.value,
                status = statusState.value,
                error = errorState.value,
                canRetry = retryAvailableState.value,
                onRetry = { retryAction?.invoke() },
                onBack = { finish() }
            )
        }

        if (gameId == null) {
            showLoadError("Invalid game request", null)
            return
        }

        if (offline) {
            loadOfflineAssets(gameId)
        } else {
            loadOnlineAssets(gameId, serverId)
        }
    }

    private fun loadOfflineAssets(gameId: String) {
        errorState.value = null
        progressState.value = 0
        statusState.value = "Loading offline game..."
        retryAction = { loadOfflineAssets(gameId) }

        val localGame = DownloadedGamesManager.getDownloadedGame(this, gameId)
        val worldPath = localGame?.localWorldPath
        if (worldPath.isNullOrBlank()) {
            showLoadError("This game is not downloaded on this device.", null)
            return
        }
        simulateProgress {
            try {
                val worldFile = File(worldPath)
                if (!worldFile.isFile || !worldFile.canRead()) {
                    showLoadError("Downloaded game files are missing or unavailable.", retryAction)
                } else {
                    launchGameplay(gameId, worldFile.readText(), null)
                }
            } catch (error: Exception) {
                showLoadError(error.localizedMessage ?: "Could not read downloaded game files.", retryAction)
            }
        }
    }

    private fun loadOnlineAssets(gameId: String, serverId: String?) {
        errorState.value = null
        progressState.value = 0
        statusState.value = "Connecting..."
        retryAction = { loadOnlineAssets(gameId, serverId) }

        GameRepository.getGameById(
            gameId,
            onSuccess = { game ->
                if (game == null) {
                    showLoadError("This game is no longer available.", retryAction)
                    return@getGameById
                }
                statusState.value = "Loading assets"
                simulateProgress {
                    launchGameplay(gameId, "{}", serverId)
                }
            },
            onError = { message ->
                showLoadError(message.ifBlank { "Could not connect to the game service." }, retryAction)
            }
        )
    }

    private fun showLoadError(message: String, retry: (() -> Unit)?) {
        errorState.value = message
        retryAction = retry
        retryAvailableState.value = retry != null
        statusState.value = "Unable to load game"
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
    status: String,
    error: String?,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary)),
        contentAlignment = Alignment.Center
    ) {
        if (error != null) {
            AlertDialog(
                onDismissRequest = onBack,
                title = { Text("Unable to load game") },
                text = { Text(error) },
                confirmButton = {
                    if (canRetry) {
                        TextButton(onClick = onRetry) { Text("Retry") }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onBack) { Text("Back") }
                }
            )
        }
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
