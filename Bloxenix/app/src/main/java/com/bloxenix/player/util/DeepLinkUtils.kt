package com.bloxenix.player.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.bloxenix.player.ui.gamedetails.GameDetailsActivity

object DeepLinkUtils {

    const val GAME_LINK_BASE_URL = "https://bloxenix.netlify.app/download/"

    fun buildGameLink(gameId: String): String {
        return GAME_LINK_BASE_URL + Uri.encode(gameId)
    }

    fun parseGameIdFromUrlString(fullStr: String?): String? {
        if (fullStr.isNullOrBlank()) return null

        if (fullStr.contains("bloxenix.netlify.app", ignoreCase = true) || fullStr.contains("bloxenix-download.netlify.app", ignoreCase = true)) {
            val idx = fullStr.indexOf("gameId=", ignoreCase = true)
            if (idx >= 0) {
                val rest = fullStr.substring(idx + 7)
                var endIdx = rest.length
                val ampIdx = rest.indexOf('&')
                if (ampIdx >= 0 && ampIdx < endIdx) endIdx = ampIdx
                val hashIdx = rest.indexOf('#')
                if (hashIdx >= 0 && hashIdx < endIdx) endIdx = hashIdx

                val clean = Uri.decode(rest.substring(0, endIdx).trim())
                if (clean.isNotBlank()) return clean
            }
        }

        val prefixes = listOf("bloxenix://game/", "bloxenix:/game/", "bloxenix://game?")
        for (prefix in prefixes) {
            if (fullStr.startsWith(prefix, ignoreCase = true)) {
                val rest = fullStr.substring(prefix.length).trimStart('/')
                val qIdx = rest.indexOf('?')
                val clean = if (qIdx >= 0) rest.substring(0, qIdx) else rest
                val trimmed = clean.trimEnd('/')
                if (trimmed.isNotBlank() && !trimmed.startsWith("id=", ignoreCase = true) && !trimmed.startsWith("gameId=", ignoreCase = true)) {
                    return Uri.decode(trimmed)
                }
            }
        }
        return null
    }

    fun extractGameIdFromUri(data: Uri?): String? {
        if (data == null) return null

        val scheme = data.scheme?.lowercase()
        val host = data.host?.lowercase()

        if (host == "bloxenix.netlify.app" || host == "bloxenix-download.netlify.app") {
            val gameId = data.getQueryParameter("gameId")
            if (!gameId.isNullOrBlank()) {
                return gameId.trim()
            }
            val id = data.getQueryParameter("id")
            if (!id.isNullOrBlank()) {
                return id.trim()
            }
            val segments = data.pathSegments
            val downloadIndex = segments.indexOfFirst { it.equals("download", ignoreCase = true) }
            if (downloadIndex >= 0 && downloadIndex + 1 < segments.size) {
                val pathId = segments[downloadIndex + 1].trim()
                if (pathId.isNotBlank() && !pathId.equals("index.html", ignoreCase = true)) {
                    return pathId
                }
            }
            val lastSeg = data.lastPathSegment
            if (!lastSeg.isNullOrBlank() && !lastSeg.equals("index.html", ignoreCase = true)) {
                return lastSeg.trimEnd('/')
            }
        }

        if (scheme == "bloxenix") {
            val gameIdParam = data.getQueryParameter("gameId")
            if (!gameIdParam.isNullOrBlank()) {
                return gameIdParam.trim()
            }

            if (host == "game") {
                val lastSeg = data.lastPathSegment
                if (!lastSeg.isNullOrBlank() && !lastSeg.equals("game", ignoreCase = true)) {
                    return lastSeg.trimEnd('/')
                }
                val queryId = data.getQueryParameter("id")
                if (!queryId.isNullOrBlank()) {
                    return queryId.trim()
                }
            }

            val fullStr = data.toString()
            val parsedStr = parseGameIdFromUrlString(fullStr)
            if (!parsedStr.isNullOrBlank()) return parsedStr

            val qId = data.getQueryParameter("id")
            if (!qId.isNullOrBlank()) return qId.trim()

            val lastSeg = data.lastPathSegment
            if (!lastSeg.isNullOrBlank() && !lastSeg.equals("game", ignoreCase = true)) {
                return lastSeg.trimEnd('/')
            }
        } else if ((scheme == "http" || scheme == "https") && host == "bloxenix.app") {
            val pathSegments = data.pathSegments
            if (pathSegments.size >= 2 && pathSegments[0].equals("game", ignoreCase = true)) {
                return pathSegments[1].trimEnd('/')
            }
        }

        val fallbackGameId = data.getQueryParameter("gameId")
        if (!fallbackGameId.isNullOrBlank()) {
            return fallbackGameId.trim()
        }

        return null
    }

    fun extractGameId(intent: Intent?): String? {
        if (intent == null) return null

        val extraId = intent.getStringExtra(Constants.EXTRA_GAME_ID)
        if (!extraId.isNullOrBlank()) return extraId

        return extractGameIdFromUri(intent.data)
    }

    fun extractGameId(data: Uri?): String? {
        return extractGameIdFromUri(data)
    }

    fun openGameDetails(context: Context, gameId: String) {
        val intent = Intent(context, GameDetailsActivity::class.java).apply {
            putExtra(Constants.EXTRA_GAME_ID, gameId)
        }
        context.startActivity(intent)
    }
}
