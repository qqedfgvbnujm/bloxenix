package com.bloxenix.player.util

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.CustomWatermarkConfig
import com.bloxenix.player.ui.custom.WatermarkView

object WatermarkManager {

    fun attachToActivity(activity: Activity) {
        try {
            val decorView = activity.window?.decorView as? ViewGroup ?: return
            val existingView = decorView.findViewById<View>(R.id.global_watermark_view)
            if (existingView == null) {
                val watermarkView = WatermarkView(activity).apply {
                    id = R.id.global_watermark_view
                    elevation = 999999f
                    translationZ = 999999f
                }
                val params = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                decorView.addView(watermarkView, params)
                watermarkView.bringToFront()
            } else {
                existingView.elevation = 999999f
                existingView.translationZ = 999999f
                existingView.bringToFront()
            }
        } catch (_: Throwable) {}
    }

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
