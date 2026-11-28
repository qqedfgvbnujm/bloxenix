package com.bloxenix.player.data.model

data class ModeratorCode(
    var id: String = "",
    var targetUsername: String = "",
    var expiresAt: Long = 0,
    var createdAt: Long = 0
)
