package com.bloxenix.player.data.model

data class Plugin(
    var id: String = "",
    var type: String = "APP", // "APP" or "GAME"
    var name: String = "",
    var description: String = "",
    var authorId: String = "",
    var authorName: String = "",
    var isPublic: Boolean = true,
    var code: String = "", // Plugin UI bridging functions & script
    var files: Map<String, String> = emptyMap(), // Filename -> XML content
    var isGameSpecified: Boolean = false,
    var gameId: String? = null,
    var createdAt: Long = 0
)
