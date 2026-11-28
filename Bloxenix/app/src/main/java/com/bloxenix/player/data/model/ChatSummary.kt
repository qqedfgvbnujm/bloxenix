package com.bloxenix.player.data.model

data class ChatSummary(
    var otherUserId: String = "",
    var otherNickname: String = "",
    var otherAvatarUrl: String = "",
    var lastMessage: String = "",
    var lastTimestamp: Long = 0
)