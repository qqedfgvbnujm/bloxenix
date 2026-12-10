package com.bloxenix.player.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.bloxenix.player.ui.gamedetails.GameDetailsActivity

object DeepLinkUtils {

    const val GAME_LINK_BASE_URL = "https://bloxenix.netlify.app/download/"

    private val NETLIFY_HOSTS = setOf("bloxenix.netlify.app", "bloxenix-download.netlify.app")
    private val NON_GAME_SEGMENTS = setOf("index.html", "download", "web", "verify", "verify.html", "captcha.html", "game")

    fun buildGameLink(gameId: String): String {
        return GAME_LINK_BASE_URL + encodePathSegment(gameId)
    }

    /** Percent-encodes everything except RFC 3986 unreserved characters (same output as Uri.encode). */
    internal fun encodePathSegment(value: String): String {
        val sb = StringBuilder()
        for (b in value.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
                sb.append(ch)
            } else {
                sb.append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 0x0F])
            }
        }
        return sb.toString()
    }

    /** Decodes %XX sequences as UTF-8; '+' is kept as-is (same behaviour as Uri.decode). */
    internal fun decodeComponent(value: String): String {
        if (!value.contains('%')) return value
        val out = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val hi = Character.digit(value[i + 1], 16)
                val lo = Character.digit(value[i + 2], 16)
                if (hi >= 0 && lo >= 0) { out.write(hi * 16 + lo); i += 3; continue }
            }
            val cp = value.codePointAt(i)
            val len = Character.charCount(cp)
            out.write(value.substring(i, i + len).toByteArray(Charsets.UTF_8))
            i += len
        }
        return out.toString("UTF-8")
    }

    private fun isValidGameId(id: String): Boolean =
        id.isNotBlank() && id.lowercase() !in NON_GAME_SEGMENTS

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

                val clean = decodeComponent(rest.substring(0, endIdx).trim())
                if (clean.isNotBlank()) return clean
            }
            val dlIdx = fullStr.indexOf("/download/", ignoreCase = true)
            if (dlIdx >= 0) {
                val rest = fullStr.substring(dlIdx + "/download/".length)
                val end = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
                val clean = decodeComponent(rest.substring(0, end).trim())
                if (isValidGameId(clean)) return clean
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
                    return decodeComponent(trimmed)
                }
            }
        }
        return null
    }

    fun extractGameIdFromUri(data: Uri?): String? {
        if (data == null) return null

        val scheme = data.scheme?.lowercase()
        val host = data.host?.lowercase()

        if (host in NETLIFY_HOSTS) {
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
                if (isValidGameId(pathId)) {
                    return pathId
                }
            }
            // Other site pages (/web, /verify.html, ...) are not game links.
            return null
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
