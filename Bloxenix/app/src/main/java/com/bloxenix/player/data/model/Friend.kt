package com.bloxenix.player.data.model

data class FriendRelation(
    var id: String = "",
    var userId: String = "",
    var friendId: String = "",
    var createdAt: Long = 0
)

data class FriendRequest(
    var id: String = "",
    var fromUserId: String = "",
    var toUserId: String = "",
    var createdAt: Long = 0,
    var hiddenFromTarget: Boolean = false
)
