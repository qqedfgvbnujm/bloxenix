package com.bloxenix.player.data.model

data class GameReview(
    var id: String = "",
    var gameId: String = "",
    var authorId: String = "",
    var review: String = "",
    var rating: Double = 0.0,
    var createdAt: Long = 0
)
