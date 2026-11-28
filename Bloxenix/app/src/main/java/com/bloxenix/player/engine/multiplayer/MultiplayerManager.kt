package com.bloxenix.player.engine.multiplayer

import android.os.Handler
import android.os.Looper
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.safeGetAsJsonArray
import com.bloxenix.player.data.model.RemotePlayer
import com.bloxenix.player.data.model.Vec3
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.util.Constants

class MultiplayerManager(private val serverId: String) {

    private var ownUserId: String = ""
    private var blockedUserIds: List<String> = emptyList()
    private val handler = Handler(Looper.getMainLooper())
    private var isSyncing = false

    var onRemotePlayersChanged: ((List<RemotePlayer>) -> Unit)? = null
    var onServerClosed: (() -> Unit)? = null

    private val fetchPositionsRunnable = object : Runnable {
        override fun run() {
            if (!isSyncing || serverId.isEmpty()) return
            fetchRemotePlayerPositions()
            handler.postDelayed(this, 300L)
        }
    }

    fun joinServer(userId: String) {
        if (serverId.isEmpty()) return
        ownUserId = userId

        FirebaseClient.getRecord(Constants.COLLECTION_SERVERS, serverId, { json ->
            val count = json.get("currentPlayers")?.asInt ?: 0
            val playerIds = json.safeGetAsJsonArray("playerIds").toMutableList()
            val isNewPlayer = !playerIds.contains(userId)
            if (isNewPlayer) playerIds.add(userId)
            val newCount = if (isNewPlayer) count + 1 else count
            FirebaseClient.updateRecord(Constants.COLLECTION_SERVERS, serverId, mapOf("currentPlayers" to newCount, "playerIds" to playerIds), {}, {})
        }, {
            onServerClosed?.invoke()
        })

        SessionManager.getCurrentUserProfile { user ->
            blockedUserIds = user?.blockedUserIds ?: emptyList()
        }

        isSyncing = true
        handler.post(fetchPositionsRunnable)
    }

    private fun fetchRemotePlayerPositions() {
        FirebaseClient.getRecordsList(
            collection = "player_positions",
            perPage = 50,
            onSuccess = { items ->
                val now = System.currentTimeMillis()
                val remotePlayers = mutableListOf<RemotePlayer>()

                for (item in items) {
                    val id = item.get("id")?.asString ?: ""
                    if (!id.startsWith("${serverId}_")) continue

                    val itemUserId = id.removePrefix("${serverId}_")
                    if (itemUserId == ownUserId || blockedUserIds.contains(itemUserId)) continue

                    val x = item.get("x")?.asFloat ?: 0f
                    val y = item.get("y")?.asFloat ?: 0f
                    val z = item.get("z")?.asFloat ?: 0f
                    val yaw = item.get("yaw")?.asFloat ?: 0f
                    val lastUpdated = item.get("lastUpdatedAt")?.asLong ?: 0L

                    if (now - lastUpdated < 15000L) {
                        remotePlayers.add(
                            RemotePlayer(
                                userId = itemUserId,
                                nickname = "Player_${itemUserId.take(4)}",
                                x = x, y = y, z = z, yaw = yaw,
                                lastUpdatedAt = lastUpdated
                            )
                        )
                    }
                }
                onRemotePlayersChanged?.invoke(remotePlayers)
            },
            onError = {}
        )
    }

    fun updateOwnPosition(position: Vec3, yaw: Float) {
        if (serverId.isEmpty() || ownUserId.isEmpty()) return
        val update = mapOf(
            "x" to position.x,
            "y" to position.y,
            "z" to position.z,
            "yaw" to yaw,
            "lastUpdatedAt" to System.currentTimeMillis()
        )
        FirebaseClient.updateRecord("player_positions", "${serverId}_$ownUserId", update, {}, {})
    }

    fun leaveServer() {
        isSyncing = false
        handler.removeCallbacks(fetchPositionsRunnable)
        if (serverId.isEmpty() || ownUserId.isEmpty()) return

        FirebaseClient.getRecord(Constants.COLLECTION_SERVERS, serverId, { json ->
            val count = json.get("currentPlayers")?.asInt ?: 1
            val playerIds = json.safeGetAsJsonArray("playerIds").toMutableList()
            playerIds.remove(ownUserId)
            FirebaseClient.updateRecord(Constants.COLLECTION_SERVERS, serverId, mapOf("currentPlayers" to (count - 1).coerceAtLeast(0), "playerIds" to playerIds), {}, {})
        }, {})
    }
}
