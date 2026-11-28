package com.bloxenix.player.data.model

data class AdminUserView(
    var user: User = User(),
    var inactiveMonths: Int = 0
)