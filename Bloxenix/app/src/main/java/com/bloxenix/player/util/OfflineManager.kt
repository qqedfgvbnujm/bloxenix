package com.bloxenix.player.util

object OfflineManager {
    private var isOffline = false

    fun setOffline(offline: Boolean) {
        isOffline = offline
    }

    fun isOffline(): Boolean = isOffline
}
