package com.bloxenix.player.data.model

data class Prefab(
    var id: String = "",
    var name: String = "",
    var authorName: String = "Bloxenix",
    var category: String = "General",
    var dataJson: String = "",
    var objectsJson: String = ""
) {
    fun effectiveDataJson(): String = if (dataJson.isNotEmpty()) dataJson else objectsJson
}
