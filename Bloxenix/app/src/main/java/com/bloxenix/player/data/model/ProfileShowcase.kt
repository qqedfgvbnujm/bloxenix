package com.bloxenix.player.data.model

data class ProfileShowcase(
    var userId: String = "",
    var bio: String = "Welcome to my Bloxenix profile!",
    var featuredGameIds: List<String> = emptyList(),
    var pinnedBadge: String = "ADMIN",
    var visitorCount: Long = 0,
    var favoriteItemIds: List<String> = emptyList()
)
