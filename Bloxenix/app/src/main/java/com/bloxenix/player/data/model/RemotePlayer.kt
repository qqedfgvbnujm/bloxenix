package com.bloxenix.player.data.model

data class RemotePlayer(
    var userId: String = "",
    var nickname: String = "",
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var lastUpdatedAt: Long = 0
)