package com.bloxenix.player.data.model

data class OwnedGamePass(
    var id: String = "",
    var userId: String = "",
    var gamePassId: String = "",
    var gameId: String = "",
    var purchasedAt: Long = 0
)
