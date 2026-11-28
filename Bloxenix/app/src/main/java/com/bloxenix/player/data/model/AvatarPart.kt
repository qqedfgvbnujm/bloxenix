package com.bloxenix.player.data.model

data class AvatarPart(
    var id: String = "",
    var name: String = "",
    var description: String = "",
    var partType: String = "Head", // Head, Torso, LeftArm, RightArm, LeftLeg, RightLeg
    var modelUrl: String = "",
    var textureUrl: String = "",
    var authorId: String = "",
    var authorName: String = "",
    var priceBloxys: Double = 0.0,
    var isPublic: Boolean = true,
    var createdAt: Long = System.currentTimeMillis()
)
