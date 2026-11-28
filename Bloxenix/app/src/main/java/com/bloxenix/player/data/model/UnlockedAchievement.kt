package com.bloxenix.player.data.model

data class UnlockedAchievement(
    var id: String = "",
    var userId: String = "",
    var gameId: String = "",
    var achievementId: String = "",
    var unlockedAt: Long = 0
)
