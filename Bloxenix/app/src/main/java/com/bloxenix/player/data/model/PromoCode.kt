package com.bloxenix.player.data.model

data class PromoCode(
    var id: String = "",
    var code: String = "",
    var maxRedemptions: Int = 0,
    var currentRedemptions: Int = 0,
    var expiresAt: Long = 0,
    var creatorId: String = "",
    var bloxysReward: Double = 0.0,
    var subscriptionMonths: Int = 0
)
