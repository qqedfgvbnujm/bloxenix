package com.bloxenix.player.util

import com.bloxenix.player.data.firebase.FirebaseClient
import java.util.UUID

data class ContentReport(
    var reportId: String = "",
    var reporterId: String = "",
    var targetId: String = "",
    var targetType: String = "Game", // Game, User, Asset, Message
    var reason: String = "",
    var status: String = "Open", // Open, Resolved, Dismissed
    var createdAt: Long = System.currentTimeMillis()
)

object ModerationManager {
    private const val COLLECTION_REPORTS = Constants.COLLECTION_REPORTS

    private val forbiddenWords = listOf("cheat", "hack", "exploit", "spam", "scam")

    fun containsBannedContent(text: String): Boolean {
        val lower = text.lowercase()
        return forbiddenWords.any { lower.contains(it) }
    }

    fun submitReport(report: ContentReport, onSuccess: () -> Unit, onError: (String) -> Unit) {
        report.reportId = IdGenerator.generate(IdGenerator.PREFIX_REPORT)
        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(report), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(COLLECTION_REPORTS, map, { onSuccess() }, { err -> onError(err) })
    }
}
