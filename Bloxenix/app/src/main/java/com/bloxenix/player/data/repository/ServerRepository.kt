package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.Server
import com.bloxenix.player.util.Constants

object ServerRepository {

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
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_SERVERS,
            filter = "gameId = '$gameId'",
            perPage = 500,
            onSuccess = { items ->
                val now = System.currentTimeMillis()
                var servers = items.mapNotNull { FirebaseClient.gson.fromJson(it, Server::class.java) }
                servers = servers.filter { server ->
                    val age = now - server.createdAt
                    server.currentPlayers in minPlayers..maxPlayers && age in minAgeMs..maxAgeMs
                }
                servers = if (sortDescending) {
                    servers.sortedByDescending { it.currentPlayers }
                } else {
                    servers.sortedBy { it.currentPlayers }
                }
                onSuccess(servers)
            },
            onError = { err -> onError(err) }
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
        val normalizedPrivacyMode = when (privacyMode.trim().lowercase().replace(' ', '_')) {
            "friendsoffriends", "friends_of_friends" -> "friends_of_friends"
            "onlyme", "only_me" -> "only_me"
            else -> "friends"
        }
        com.bloxenix.player.data.supabase.SupabaseClient.createGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            gameId = gameId,
            isPrivate = isPrivate,
            privacyMode = normalizedPrivacyMode,
            maxPlayers = maxPlayers.coerceIn(1, 100),
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun shutdownServer(serverId: String, onComplete: () -> Unit) {
        com.bloxenix.player.data.supabase.SupabaseClient.shutdownGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId,
            onSuccess = onComplete,
            onError = { onComplete() }
        )
    }

    fun hasFriendsOnServer(server: Server, friendIds: List<String>): Boolean {
        return server.playerIds.any { it in friendIds }
    }
}
