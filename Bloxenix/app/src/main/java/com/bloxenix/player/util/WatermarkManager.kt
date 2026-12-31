package com.bloxenix.player.util

import android.app.Activity
import android.content.Context
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.CustomWatermarkConfig

object WatermarkManager {

    // Standard application watermark is intentionally disabled.
    fun attachToActivity(activity: Activity) = Unit

    fun saveCustomWatermark(context: Context, gameId: String, config: CustomWatermarkConfig) {
        try {
            val json = FirebaseClient.gson.toJson(config)
            context.getSharedPreferences("bloxenix_game_watermarks", Context.MODE_PRIVATE)
                .edit().putString("wm_$gameId", json).apply()
        } catch (_: Throwable) {}
    }

    fun getCustomWatermark(context: Context, gameId: String): CustomWatermarkConfig? {
        return try {
            val json = context.getSharedPreferences("bloxenix_game_watermarks", Context.MODE_PRIVATE)
                .getString("wm_$gameId", null) ?: return null
            FirebaseClient.gson.fromJson(json, CustomWatermarkConfig::class.java)
        } catch (_: Throwable) { null }
    }
}
