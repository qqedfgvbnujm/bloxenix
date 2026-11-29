package com.bloxenix.player.data.repository

import com.bloxenix.player.BloxenixApp
import com.bloxenix.player.data.model.Server
import com.bloxenix.player.data.supabase.SupabaseClient
import com.google.gson.Gson

object ServerRepository {

    private val gson = Gson()

    fun getServersForGame(
        gameId: String,
        minPlayers: Int,
        maxPlayers: Int,
        minAgeMs: Long,
        maxAgeMs: Long,
        sortDescending: Boolean,
        onSuccess: (List<Server>) -> Unit,
        onError: (String) -> Unit
    ) {
        if (gameId.isBlank() || !gameId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
            onError("Invalid game")
            return
        }

        SupabaseClient.getRecordsList(
            context = BloxenixApp.instance,
            collectionId = "servers",
            filter = "gameId = '$gameId'",
            perPage = 500,
            onSuccess = { items ->
                val now = System.currentTimeMillis()
                val servers = items.mapNotNull { item ->
                    runCatching { gson.fromJson(item, Server::class.java) }.getOrNull()
                }.filter { server ->
                    val age = now - server.createdAt
                    server.currentPlayers in minPlayers..maxPlayers && age in minAgeMs..maxAgeMs
                }.let { filtered ->
                    if (sortDescending) {
                        filtered.sortedByDescending { it.currentPlayers }
                    } else {
                        filtered.sortedBy { it.currentPlayers }
                    }
                }
                onSuccess(servers)
            },
            onError = onError
        )
    }

    fun createServer(
        gameId: String,
        ownerId: String,
        isPrivate: Boolean,
        privacyMode: String,
        maxPlayers: Int,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (gameId.isBlank() || !gameId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
            onError("Invalid game")
            return
        }

        val normalizedPrivacyMode = when (privacyMode.trim().lowercase().replace(' ', '_')) {
            "friends" -> "friends"
            "friendsoffriends", "friends_of_friends" -> "friends_of_friends"
            "onlyme", "only_me" -> "only_me"
            else -> {
                onError("Invalid privacy mode")
                return
            }
        }
        if (maxPlayers !in 1..100) {
            onError("Player limit must be between 1 and 100")
            return
        }

        SupabaseClient.createGameServer(
            context = BloxenixApp.instance,
            gameId = gameId,
            isPrivate = isPrivate,
            privacyMode = normalizedPrivacyMode,
            maxPlayers = maxPlayers,
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun shutdownServer(
        serverId: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        SupabaseClient.shutdownGameServer(
            context = BloxenixApp.instance,
            serverId = serverId,
            onSuccess = onComplete,
            onError = onError
        )
    }

    fun hasFriendsOnServer(server: Server, friendIds: List<String>): Boolean {
        return server.playerIds.any { it in friendIds }
    }
}
