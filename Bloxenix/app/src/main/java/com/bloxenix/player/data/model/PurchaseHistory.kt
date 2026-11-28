package com.bloxenix.player.data.model

data class PurchaseHistory(
    var id: String = "",
    var userId: String = "",
    var productId: String = "",
    var gameId: String = "",
    var type: String = "GamePass",
    var purchasedAt: Long = 0
)
