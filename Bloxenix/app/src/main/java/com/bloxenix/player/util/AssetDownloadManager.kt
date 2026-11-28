package com.bloxenix.player.util

import android.content.Context
import com.bloxenix.player.data.local.DownloadedGamesManager
import com.bloxenix.player.data.model.Game
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks

object AssetDownloadManager {
    fun downloadAsset(assetUrl: String): Task<String> {
        return Tasks.forResult("local/path/to/asset")
    }

    fun downloadGameForOffline(
        context: Context,
        game: Game,
        onProgress: (Int) -> Unit,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            onProgress(50)
            DownloadedGamesManager.saveGameBxwFile(context, game)
            onProgress(100)
            onSuccess()
        } catch (e: Exception) {
            onError("Failed to save .bxw file: ${e.localizedMessage}")
        }
    }
}
