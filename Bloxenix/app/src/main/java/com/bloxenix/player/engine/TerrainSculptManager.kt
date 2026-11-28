package com.bloxenix.player.engine

import com.bloxenix.player.data.model.Vec3
import kotlin.math.sqrt

object TerrainSculptManager {

    fun sculptHeightmap(heights: FloatArray, width: Int, height: Int, brushX: Float, brushZ: Float, radius: Float, deltaHeight: Float) {
        for (z in 0 until height) {
            for (x in 0 until width) {
                val dx = x - brushX
                val dz = z - brushZ
                val dist = sqrt(dx * dx + dz * dz)
                if (dist <= radius) {
                    val falloff = (1.0f - (dist / radius)).coerceIn(0f, 1f)
                    val idx = z * width + x
                    if (idx in heights.indices) {
                        heights[idx] += deltaHeight * falloff
                    }
                }
            }
        }
    }
}
