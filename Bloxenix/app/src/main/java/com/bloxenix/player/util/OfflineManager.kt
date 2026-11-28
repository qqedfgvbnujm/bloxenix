package com.bloxenix.player.util

/** Offline gameplay mode is disabled while Bloxenix uses Supabase as its only backend. */
object OfflineManager {
    fun setOffline(offline: Boolean) = Unit
    fun isOffline(): Boolean = false
}
