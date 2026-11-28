package com.bloxenix.player.data.local

import android.content.Context
import android.os.Environment
import com.bloxenix.player.data.model.Game
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.File

object DownloadedGamesManager {

    private val gson = Gson()

    private fun getGamesDirectory(context: Context): File {
        val dir = File(context.filesDir, "games")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getGameBxwFile(context: Context, gameId: String): File {
        return File(getGamesDirectory(context), "$gameId.bxw")
    }

    fun saveGameBxwFile(context: Context, game: Game, worldJson: String = ""): File {
        val file = getGameBxwFile(context, game.id)
        val bundleMap = mapOf(
            "game" to game,
            "worldJson" to worldJson,
            "downloadedAt" to System.currentTimeMillis()
        )
        val jsonStr = gson.toJson(bundleMap)
        file.writeText(jsonStr)

        try {
            val sanitizeName = game.name.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { game.id }
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val publicFile = File(downloadsDir, "$sanitizeName.bxw")
            publicFile.writeText(jsonStr)
        } catch (_: Throwable) {}

        return file
    }

    fun getDownloadedGames(context: Context): List<Game> {
        val dir = getGamesDirectory(context)
        val files = dir.listFiles { _, name -> name.endsWith(".bxw") } ?: return emptyList()
        val list = mutableListOf<Game>()
        for (f in files) {
            try {
                val json = f.readText()
                val jsonObj = JsonParser.parseString(json).asJsonObject
                if (jsonObj.has("game")) {
                    val game = gson.fromJson(jsonObj.get("game"), Game::class.java)
                    if (game != null) list.add(game)
                } else {
                    val game = gson.fromJson(json, Game::class.java)
                    if (game != null) list.add(game)
                }
            } catch (_: Throwable) {}
        }
        return list
    }

    fun isDownloaded(context: Context, gameId: String): Boolean =
        getGameBxwFile(context, gameId).exists()

    fun getDownloadedGame(context: Context, gameId: String): Game? {
        val file = getGameBxwFile(context, gameId)
        if (!file.exists()) return null
        return try {
            val json = file.readText()
            val jsonObj = JsonParser.parseString(json).asJsonObject
            if (jsonObj.has("game")) {
                gson.fromJson(jsonObj.get("game"), Game::class.java)
            } else {
                gson.fromJson(json, Game::class.java)
            }
        } catch (_: Throwable) { null }
    }

    fun addDownloadedGame(context: Context, game: Game, worldJson: String = "") {
        saveGameBxwFile(context, game, worldJson)
    }

    fun removeDownloadedGame(context: Context, gameId: String) {
        val file = getGameBxwFile(context, gameId)
        if (file.exists()) file.delete()
    }
}
