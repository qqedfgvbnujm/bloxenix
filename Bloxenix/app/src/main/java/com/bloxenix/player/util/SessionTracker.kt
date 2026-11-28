package com.bloxenix.player.util

object SessionTracker {
    private var sessionStartTime = System.currentTimeMillis()

    fun resetSession() {
        sessionStartTime = System.currentTimeMillis()
    }

    fun getSessionDurationMs(): Long {
        return System.currentTimeMillis() - sessionStartTime
    }

    fun getIntensity(): Float {
        val rampTimeMs = 20 * 1000f // 20 seconds ramp
        val duration = getSessionDurationMs().toFloat()
        return (0.02f + (duration / rampTimeMs) * 0.98f).coerceAtMost(1.0f)
    }
}