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
    private var isFetchingPositions = false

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
                    val currentPlayers = try {
                        com.google.gson.JsonParser.parseString(response)
                            .asJsonObject.get("currentPlayers")?.asInt
                    } catch (_: Exception) {
                        null
                    }
                    if (currentPlayers == 0) {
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

    private val publicProfileCache = mutableMapOf<String, com.google.gson.JsonObject>()
    private val profileLookupsInFlight = mutableSetOf<String>()
    private val resolvedProfileIds = mutableSetOf<String>()
    private val profileRetryAfter = mutableMapOf<String, Long>()
    private var latestPositionItems: List<com.google.gson.JsonObject> = emptyList()

    private fun fetchRemotePlayerPositions() {
        if (isFetchingPositions) return
        isFetchingPositions = true
        com.bloxenix.player.data.supabase.SupabaseClient.getRecordsList(
            context = com.bloxenix.player.BloxenixApp.instance,
            collectionId = "player_positions",
            onSuccess = { items ->
                isFetchingPositions = false
                val now = System.currentTimeMillis()
                latestPositionItems = items.filter { item ->
                    val id = item.get("user_id")?.asString ?: return@filter false
                    id != ownUserId &&
                        !blockedUserIds.contains(id) &&
                        now - (item.get("last_updated_at")?.asLong ?: 0L) < 20000L
                }

                val missingIds = latestPositionItems.mapNotNull { it.get("user_id")?.asString }
                    .filter { !resolvedProfileIds.contains(it) && !profileLookupsInFlight.contains(it) && (profileRetryAfter[it] ?: 0L) <= System.currentTimeMillis() }
                    .distinct()

                if (missingIds.isNotEmpty()) {
                    profileLookupsInFlight.addAll(missingIds)
                    com.bloxenix.player.data.supabase.SupabaseClient.getPublicProfilesByIds(
                        context = com.bloxenix.player.BloxenixApp.instance,
                        userIds = missingIds,
                        onSuccess = { profiles ->
                            profileLookupsInFlight.removeAll(missingIds.toSet())
                            publicProfileCache.putAll(profiles)
                            resolvedProfileIds.addAll(missingIds)
                            publishRemotePlayers()
                        },
                        onError = {
                            profileLookupsInFlight.removeAll(missingIds.toSet())
                            val retryAt = System.currentTimeMillis() + 5000L
                            missingIds.forEach { profileRetryAfter[it] = retryAt }
                            publishRemotePlayers()
                        }
                    )
                } else {
                    publishRemotePlayers()
                }
            },
            onError = {
                isFetchingPositions = false
            },
            filter = "server_id = '$serverId'",
            perPage = 50
        )
    }

    private fun publishRemotePlayers() {
        val remotePlayers = latestPositionItems.mapNotNull { item ->
            val userId = item.get("user_id")?.asString ?: return@mapNotNull null
            val profile = publicProfileCache[userId]
            val nickname = profile?.get("nickname")?.takeIf { it.isJsonPrimitive }?.asString
                ?.takeIf { it.isNotBlank() }
                ?: profile?.get("username")?.takeIf { it.isJsonPrimitive }?.asString
                    ?.takeIf { it.isNotBlank() }
                ?: "Player_${userId.take(4)}"

            RemotePlayer(
                userId = userId,
                nickname = nickname,
                avatarUrl = profile?.get("avatarUrl")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
                avatarColorHex = profile?.get("avatarColorHex")?.takeIf { it.isJsonPrimitive }?.asString
                    ?.takeIf { it.matches(Regex("#[0-9a-fA-F]{6}")) } ?: "#1E88E5",
                x = item.get("x")?.asFloat ?: 0f,
                y = item.get("y")?.asFloat ?: 0f,
                z = item.get("z")?.asFloat ?: 0f,
                yaw = item.get("yaw")?.asFloat ?: 0f,
                lastUpdatedAt = item.get("last_updated_at")?.asLong ?: 0L
            )
        }
        onRemotePlayersChanged?.invoke(remotePlayers)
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
        isFetchingPositions = false
        handler.removeCallbacks(fetchPositionsRunnable)
        handler.removeCallbacks(presenceCleanupRunnable)

        com.bloxenix.player.data.supabase.SupabaseClient.leaveGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId
        )
    }
}
