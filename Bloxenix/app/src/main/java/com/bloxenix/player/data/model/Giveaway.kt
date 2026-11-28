package com.bloxenix.player.data.model

data class Giveaway(
    var id: String = "",
    var title: String = "",
    var rewards: List<String> = emptyList(),
    var maxWinners: Int = 3,
    var startTimeMillis: Long = System.currentTimeMillis() + 60000L,
    var endTimeMillis: Long = System.currentTimeMillis() + 360000L,
    var participantUserIds: List<String> = emptyList(),
    var winnerUserIds: Map<String, Int> = emptyMap(),
    var isCompleted: Boolean = false,
    var creatorId: String = ""
)
