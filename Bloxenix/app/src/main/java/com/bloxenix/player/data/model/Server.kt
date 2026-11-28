package com.bloxenix.player.data.model

data class Server(
    var id: String = "",
    var gameId: String = "",
    var isPrivate: Boolean = false,
    var privacyMode: String = "",
    var ownerId: String = "",
    var currentPlayers: Int = 0,
    var maxPlayers: Int = 100,
    var createdAt: Long = 0,
    var playerIds: List<String> = emptyList()
) {
    fun ageMillis(): Long = System.currentTimeMillis() - createdAt
    fun fillRatio(): Float = if (maxPlayers == 0) 0f else currentPlayers.toFloat() / maxPlayers.toFloat()
}