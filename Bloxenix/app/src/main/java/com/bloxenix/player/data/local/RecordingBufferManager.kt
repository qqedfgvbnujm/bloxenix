package com.bloxenix.player.data.local

import com.bloxenix.player.data.model.Vec3
import com.google.gson.Gson

data class RecordingFrame(
    val timestamp: Long,
    val playerPositions: Map<String, Vec3>,
    val objectPositions: Map<String, Vec3>,
    val chatMessages: List<String>
)

class RecordingBufferManager {

    private val frames = ArrayDeque<RecordingFrame>()
    private val maxDurationMs = com.bloxenix.player.util.Constants.REPORT_RECORDING_DURATION_MS

    fun pushFrame(
        playerPositions: Map<String, Vec3>,
        objectPositions: Map<String, Vec3>,
        chatMessages: List<String>
    ) {
        val now = System.currentTimeMillis()
        frames.addLast(RecordingFrame(now, playerPositions, objectPositions, chatMessages))
        while (frames.isNotEmpty() && now - frames.first().timestamp > maxDurationMs) {
            frames.removeFirst()
        }
    }

    fun exportLast10Minutes(): String {
        return Gson().toJson(frames.toList())
    }

    fun clear() {
        frames.clear()
    }
}