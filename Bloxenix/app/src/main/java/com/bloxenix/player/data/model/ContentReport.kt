package com.bloxenix.player.data.model

data class ContentReport(
    var id: String = "",
    var type: String = "user",
    var reportedUserId: String = "",
    var reporterId: String = "",
    var reason: String = "",
    var description: String = "",
    var createdAt: Long = 0,
    var resolved: Boolean = false,
    var recordingAvailable: Boolean = false,
    var recordingJson: String = ""
)
