package com.bloxenix.player.data.model

data class ShopItem(
    var id: String = "",
    var name: String = "",
    var previewUrl: String = "",
    var priceBloxys: Double = 0.0,
    var category: String = "avatar",
    var accessoryType: String = "Hat",
    var modelName: String = ""
)