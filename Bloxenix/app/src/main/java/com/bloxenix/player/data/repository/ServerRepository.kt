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
        val server = Server(
            gameId = gameId,
            ownerId = ownerId,
            isPrivate = isPrivate,
            privacyMode = privacyMode,
            currentPlayers = 0,
            maxPlayers = maxPlayers,
            createdAt = System.currentTimeMillis(),
            playerIds = emptyList()
        )
        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(server), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(Constants.COLLECTION_SERVERS, map, { json ->
            onSuccess(json.get("id")?.asString ?: "")
        }, { err -> onError(err) })
    }

    fun shutdownServer(serverId: String, onComplete: () -> Unit) {
        FirebaseClient.deleteRecord(Constants.COLLECTION_SERVERS, serverId, { onComplete() }, { onComplete() })
    }

    fun hasFriendsOnServer(server: Server, friendIds: List<String>): Boolean {
        return server.playerIds.any { it in friendIds }
    }
}
