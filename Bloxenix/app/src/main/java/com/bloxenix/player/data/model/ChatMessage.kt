package com.bloxenix.player.data.model

data class ChatMessage(
    var id: String = "",
    var senderId: String = "",
    var senderNickname: String = "",
    var text: String = "",
    var timestamp: Long = 0,
    var isPrivate: Boolean = false,
    var recipientId: String = "",
    var serverId: String = "",
    var chatKey: String = ""
)
