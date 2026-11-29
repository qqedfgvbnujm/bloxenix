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
    private var reconnectAttempt = 0
    private var reconnectInFlight = false
    private var reconnectScheduled = false
    private var joinRequestInFlight = false
    private var leaveRequested = false
    private var sessionGeneration = 0L

    var onRemotePlayersChanged: ((List<RemotePlayer>) -> Unit)? = null
    var onServerJoined: (() -> Unit)? = null
    var onServerJoinError: ((String) -> Unit)? = null
    var onServerClosed: (() -> Unit)? = null
    var onConnectionRestored: (() -> Unit)? = null
    var onAuthenticationRequired: (() -> Unit)? = null

    private val reconnectRunnable = Runnable {
        reconnectScheduled = false
        if (!isSyncing || serverId.isEmpty() || ownUserId.isEmpty() || reconnectInFlight) return@Runnable
        reconnectInFlight = true
        val requestGeneration = sessionGeneration
        com.bloxenix.player.data.supabase.SupabaseClient.joinGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId,
            onSuccess = {
                if (requestGeneration != sessionGeneration || !isSyncing) return@joinGameServer
                reconnectInFlight = false
                reconnectAttempt = 0
                handler.removeCallbacks(fetchPositionsRunnable)
                handler.removeCallbacks(presenceCleanupRunnable)
                handler.post(fetchPositionsRunnable)
                handler.postDelayed(presenceCleanupRunnable, 5000L)
                onConnectionRestored?.invoke()
            },
            onError = { message ->
                if (requestGeneration != sessionGeneration || !isSyncing) return@joinGameServer
                reconnectInFlight = false
                if (message.contains("Server not found", ignoreCase = true)) {
                    isSyncing = false
                    handler.removeCallbacks(fetchPositionsRunnable)
                    handler.removeCallbacks(presenceCleanupRunnable)
                    onServerClosed?.invoke()
                } else if (isDefinitiveAuthenticationFailure(message)) {
                    isSyncing = false
                    handler.removeCallbacks(fetchPositionsRunnable)
                    handler.removeCallbacks(presenceCleanupRunnable)
                    onAuthenticationRequired?.invoke()
                } else {
                    scheduleReconnect()
                }
            }
        )
    }

    private fun isDefinitiveAuthenticationFailure(message: String): Boolean {
        val normalized = message.lowercase()
        return normalized.contains("no active supabase session") ||
            normalized.contains("jwt expired") ||
            normalized.contains("invalid_grant") ||
            normalized.contains("invalid refresh token") ||
            normalized.contains("refresh token not found") ||
            normalized.contains("refresh token expired") ||
            normalized.contains("refresh token revoked") ||
            normalized.contains("refresh token already used") ||
            normalized.contains("supabase auth error (401)") ||
            normalized.contains("supabase error 401:")
    }

    private fun scheduleReconnect() {
        if (!isSyncing || serverId.isEmpty() || ownUserId.isEmpty() || reconnectInFlight || reconnectScheduled) return
        val delays = longArrayOf(2000L, 4000L, 8000L, 16000L, 30000L)
        val delay = delays[reconnectAttempt.coerceAtMost(delays.lastIndex)]
        reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(delays.lastIndex)
        reconnectScheduled = true
        handler.removeCallbacks(fetchPositionsRunnable)
        handler.postDelayed(reconnectRunnable, delay)
    }

    private val fetchPositionsRunnable = object : Runnable {
        override fun run() {
            if (!isSyncing || serverId.isEmpty() || reconnectScheduled || reconnectInFlight) return
            fetchRemotePlayerPositions()
            handler.postDelayed(this, 300L)
        }
    }

    private val presenceCleanupRunnable = object : Runnable {
        override fun run() {
            if (!isSyncing || serverId.isEmpty()) return
            val requestGeneration = sessionGeneration
            com.bloxenix.player.data.supabase.SupabaseClient.cleanupStaleGameServerPlayers(
                context = com.bloxenix.player.BloxenixApp.instance,
                serverId = serverId,
                onSuccess = { response ->
                    if (requestGeneration != sessionGeneration || !isSyncing) return@cleanupStaleGameServerPlayers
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
        if (serverId.isEmpty() || userId.isBlank() || joinRequestInFlight || isSyncing) return
        ownUserId = userId
        sessionGeneration += 1
        leaveRequested = false
        joinRequestInFlight = true
        resetSessionPlayerState()

        com.bloxenix.player.data.supabase.SupabaseClient.joinGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId,
            onSuccess = {
                joinRequestInFlight = false
                if (leaveRequested) {
                    leaveRequested = false
                    com.bloxenix.player.data.supabase.SupabaseClient.leaveGameServer(
                        context = com.bloxenix.player.BloxenixApp.instance,
                        serverId = serverId
                    )
                    return@joinGameServer
                }
                isSyncing = true
                val profileRequestGeneration = sessionGeneration
                SessionManager.getCurrentUserProfile { user ->
                    if (profileRequestGeneration == sessionGeneration && isSyncing) {
                        blockedUserIds = user?.blockedUserIds ?: emptyList()
                    }
                }
                reconnectAttempt = 0
                reconnectInFlight = false
                reconnectScheduled = false
                handler.removeCallbacks(reconnectRunnable)
                handler.removeCallbacks(fetchPositionsRunnable)
                handler.removeCallbacks(presenceCleanupRunnable)
                handler.post(fetchPositionsRunnable)
                handler.postDelayed(presenceCleanupRunnable, 5000L)
                onServerJoined?.invoke()
            },
            onError = { message ->
                joinRequestInFlight = false
                isSyncing = false
                if (!leaveRequested) onServerJoinError?.invoke(message)
                leaveRequested = false
            }
        )
    }

    private val publicProfileCache = mutableMapOf<String, com.google.gson.JsonObject>()
    private val profileLookupsInFlight = mutableSetOf<String>()
    private val resolvedProfileIds = mutableSetOf<String>()
    private val profileRetryAfter = mutableMapOf<String, Long>()
    private var latestPositionItems: List<com.google.gson.JsonObject> = emptyList()

    private fun resetSessionPlayerState() {
        isFetchingPositions = false
        publicProfileCache.clear()
        profileLookupsInFlight.clear()
        resolvedProfileIds.clear()
        profileRetryAfter.clear()
        latestPositionItems = emptyList()
        blockedUserIds = emptyList()
    }

    private fun fetchRemotePlayerPositions() {
        if (isFetchingPositions) return
        isFetchingPositions = true
        val requestGeneration = sessionGeneration
        com.bloxenix.player.data.supabase.SupabaseClient.getRecordsList(
            context = com.bloxenix.player.BloxenixApp.instance,
            collectionId = "player_positions",
            onSuccess = { items ->
                if (requestGeneration != sessionGeneration || !isSyncing) return@getRecordsList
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
                            if (requestGeneration != sessionGeneration || !isSyncing) return@getPublicProfilesByIds
                            profileLookupsInFlight.removeAll(missingIds.toSet())
                            publicProfileCache.putAll(profiles)
                            resolvedProfileIds.addAll(missingIds)
                            publishRemotePlayers()
                        },
                        onError = {
                            if (requestGeneration != sessionGeneration || !isSyncing) return@getPublicProfilesByIds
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
                if (requestGeneration != sessionGeneration || !isSyncing) return@getRecordsList
                isFetchingPositions = false
                scheduleReconnect()
            },
            filter = "server_id = '$serverId'",
            perPage = 50
        )
    }

    private fun publishRemotePlayers() {
        if (!isSyncing) return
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
        if (!isSyncing || serverId.isEmpty() || ownUserId.isEmpty() ||
            reconnectScheduled || reconnectInFlight) return
        val requestGeneration = sessionGeneration
        com.bloxenix.player.data.supabase.SupabaseClient.updateGameServerPosition(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId,
            x = position.x,
            y = position.y,
            z = position.z,
            yaw = yaw,
            onError = {
                if (requestGeneration == sessionGeneration && isSyncing) {
                    scheduleReconnect()
                }
            }
        )
    }

    fun leaveServer() {
        if (serverId.isEmpty() || ownUserId.isEmpty()) return
        sessionGeneration += 1
        leaveRequested = true
        isSyncing = false
        resetSessionPlayerState()
        reconnectInFlight = false
        reconnectScheduled = false
        handler.removeCallbacks(reconnectRunnable)
        handler.removeCallbacks(fetchPositionsRunnable)
        handler.removeCallbacks(presenceCleanupRunnable)

        // If join is still pending, wait for its result. The success callback
        // will issue leave after the membership insert has definitely completed.
        if (joinRequestInFlight) return

        leaveRequested = false
        com.bloxenix.player.data.supabase.SupabaseClient.leaveGameServer(
            context = com.bloxenix.player.BloxenixApp.instance,
            serverId = serverId
        )
    }
}
