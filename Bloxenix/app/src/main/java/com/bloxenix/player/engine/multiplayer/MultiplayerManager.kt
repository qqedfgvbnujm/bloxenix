package com.bloxenix.player.engine.multiplayer

import android.os.Handler
import android.os.Looper
import com.bloxenix.player.data.model.RemotePlayer
import com.bloxenix.player.data.model.Vec3
import com.bloxenix.player.data.session.SessionManager

class MultiplayerManager(private val serverId: String) {

    private var ownUserId: String = ""
    private var blockedUserIds: List<String> = emptyList()
    private val handler = Handler(Looper.getMainLooper())
    private var isSyncing = false

    var onRemotePlayersChanged: ((List<RemotePlayer>) -> Unit)? = null
    var onServerJoined: (() -> Unit)? = null
    var onServerJoinError: ((String) -> Unit)? = null
    var onServerClosed: (() -> Unit)? = null

    private val fetchPositionsRunnable = object : Runnable {
        override fun run() {
            if (!isSyncing || serverId.isEmpty()) return
            fetchRemotePlayerPositions()
            handler.postDelayed(this, 300L)
        }
    }

    private val presenceCleanupRunnable = object : Runnable {
        override fun run() {
            if (!isSyncing || serverId.isEmpty()) return
            com.bloxenix.player.data.supabase.SupabaseClient.cleanupStaleGameServerPlayers(
                context = com.bloxenix.player.BloxenixApp.instance,
                serverId = serverId,
                onSuccess = { response ->
                    if (response.contains("\"currentPlayers\":0")) {
                        isSyncing = false
                        handler.removeCallbacks(fetchPositionsRunnable)
                        onServerClosed?.invoke()
                    }
                }
            )
            handler.postDelayed(this, 5000L)
        }
    }

    fun joinServer(userId: String) {
        if (serverId.isEmpty() || userId.isBlank()) return
        ownUserId = userId

        com.bloxenix.player.data.supabase.SupabaseClient.joinGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId,
            onSuccess = {
                SessionManager.getCurrentUserProfile { user ->
                    blockedUserIds = user?.blockedUserIds ?: emptyList()
                }
                isSyncing = true
                handler.removeCallbacks(fetchPositionsRunnable)
                handler.post(fetchPositionsRunnable)
                handler.postDelayed(presenceCleanupRunnable, 5000L)
                onServerJoined?.invoke()
            },
            onError = { message ->
                isSyncing = false
                onServerJoinError?.invoke(message)
            }
        )
    }

    private fun fetchRemotePlayerPositions() {
        com.bloxenix.player.data.supabase.SupabaseClient.getRecordsList(
            context = com.bloxenix.player.BloxenixApp.instance,
            collectionId = "player_positions",
            onSuccess = { items ->
                val now = System.currentTimeMillis()
                val remotePlayers = mutableListOf<RemotePlayer>()

                for (item in items) {
                    val itemUserId = item.get("user_id")?.asString ?: continue
                    if (itemUserId == ownUserId || blockedUserIds.contains(itemUserId)) continue

                    val x = item.get("x")?.asFloat ?: 0f
                    val y = item.get("y")?.asFloat ?: 0f
                    val z = item.get("z")?.asFloat ?: 0f
                    val yaw = item.get("yaw")?.asFloat ?: 0f
                    val lastUpdated = item.get("last_updated_at")?.asLong ?: 0L

                    if (now - lastUpdated < 20000L) {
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
            onError = {},
            filter = "server_id = '$serverId'",
            perPage = 50
        )
    }

    fun updateOwnPosition(position: Vec3, yaw: Float) {
        if (serverId.isEmpty() || ownUserId.isEmpty()) return
        com.bloxenix.player.data.supabase.SupabaseClient.updateGameServerPosition(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId,
            x = position.x,
            y = position.y,
            z = position.z,
            yaw = yaw
        )
    }

    fun leaveServer() {
        if (!isSyncing || serverId.isEmpty() || ownUserId.isEmpty()) return
        isSyncing = false
        handler.removeCallbacks(fetchPositionsRunnable)
        handler.removeCallbacks(presenceCleanupRunnable)

        com.bloxenix.player.data.supabase.SupabaseClient.leaveGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId
        )
    }
}
