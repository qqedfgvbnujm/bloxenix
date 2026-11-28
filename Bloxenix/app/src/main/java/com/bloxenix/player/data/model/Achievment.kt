package com.bloxenix.player.data.model

data class Achievement(
    var id: String = "",
    var gameId: String = "",
    var title: String = "",
    var name: String = "",
    var description: String = "",
    var xpReward: Long = 0,
    var iconUrl: String = "",
    var unlockedAt: Long = 0
) {
    fun displayTitle(): String = if (title.isNotEmpty()) title else name
}