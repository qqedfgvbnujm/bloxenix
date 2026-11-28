package com.bloxenix.player.data.model

data class Party(
    var id: String = "",
    var leaderId: String = "",
    var members: List<String> = emptyList(),
    var createdAt: Long = 0
)
