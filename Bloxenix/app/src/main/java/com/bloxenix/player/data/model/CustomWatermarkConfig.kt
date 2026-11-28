package com.bloxenix.player.data.model

import java.util.UUID

data class WatermarkTextItem(
    val id: String = com.bloxenix.player.util.IdGenerator.generate("wm"),
    var text: String = "Click to edit this text",
    var xPercent: Float = 0.5f,
    var yPercent: Float = 0.5f,
    var scale: Float = 1.0f // range: 0.5f (50%) to 1.75f (175%)
)

data class CustomWatermarkConfig(
    var showGameIcon: Boolean = false,
    var gameIconXPercent: Float = 0.5f,
    var gameIconYPercent: Float = 0.2f,
    var textItems: MutableList<WatermarkTextItem> = mutableListOf()
)
