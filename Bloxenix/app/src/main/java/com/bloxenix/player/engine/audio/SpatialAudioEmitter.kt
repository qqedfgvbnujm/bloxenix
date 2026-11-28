package com.bloxenix.player.engine.audio

import com.bloxenix.player.data.model.Vec3
import kotlin.math.sqrt

class SpatialAudioEmitter(
    var soundId: String = "",
    var position: Vec3 = Vec3(),
    var maxHearingDistance: Float = 50.0f,
    var volume: Float = 1.0f,
    var isLooping: Boolean = true
) {
    fun calculateVolumeForListener(listenerPos: Vec3): Float {
        val dx = position.x - listenerPos.x
        val dy = position.y - listenerPos.y
        val dz = position.z - listenerPos.z
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist >= maxHearingDistance) return 0f

        val attenuation = 1.0f - (dist / maxHearingDistance)
        return (volume * attenuation).coerceIn(0f, 1f)
    }
}
