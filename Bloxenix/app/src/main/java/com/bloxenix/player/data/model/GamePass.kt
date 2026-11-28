package com.bloxenix.player.data.model

data class GamePass(
    var id: String = "",
    var gameId: String = "",
    var name: String = "",
    var description: String = "",
    var iconUrl: String = "",
    var priceBloxys: Double = 0.0,
    var createdAt: Long = 0
)