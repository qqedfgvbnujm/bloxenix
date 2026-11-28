package com.bloxenix.player.data.model

data class World(
    var id: String = "",
    var name: String = "",
    var version: String = "1.0",
    var authorId: String = "",
    var groupId: String? = null,
    var published: Boolean = false,
    var isPrivate: Boolean = true,
    var allowDownload: Boolean = false,
    var maxPlayersPerServer: Int = 100,
    var hasServerLimit: Boolean = false,
    var maxServers: Int = 1000,
    var privateServerPrice: Double = 0.0,
    var ratingSum: Double = 0.0,
    var ratingCount: Long = 0,
    var likes: Int = 0,
    var dislikes: Int = 0,
    var createdAt: Long = 0,
    var updatedAt: Long = 0,
    var worldJson: String = ""
)
