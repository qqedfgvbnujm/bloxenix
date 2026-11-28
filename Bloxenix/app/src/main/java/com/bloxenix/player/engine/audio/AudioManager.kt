package com.bloxenix.player.engine.audio

import android.media.MediaPlayer
import com.bloxenix.player.data.model.Vec3
import com.bloxenix.player.data.model.WorldObject
import kotlin.math.sqrt

class SpatialSound(val url: String, val position: Vec3, val baseVolume: Float, val rollOff: Float) {
    var mediaPlayer: MediaPlayer? = null
    
    fun updateVolume(listenerPos: Vec3) {
        val dx = position.x - listenerPos.x
        val dy = position.y - listenerPos.y
        val dz = position.z - listenerPos.z
        val dist = sqrt(dx*dx + dy*dy + dz*dz)
        
        val volume = (baseVolume * (1f - (dist / rollOff).coerceIn(0f, 1f))).coerceIn(0f, 1f)
        mediaPlayer?.setVolume(volume, volume)
    }
}

object AudioManager {
    private val activeSounds = mutableListOf<SpatialSound>()

    fun update(listenerPos: Vec3) {
        activeSounds.forEach { it.updateVolume(listenerPos) }
    }

    fun playWorldSound(url: String, position: Vec3, volume: Float, rollOff: Float) {
        val sound = SpatialSound(url, position, volume, rollOff)
        try {
            val mp = MediaPlayer().apply {
                setDataSource(url)
                prepareAsync()
                setOnPreparedListener { 
                    it.isLooping = true
                    it.start() 
                }
            }
            sound.mediaPlayer = mp
            activeSounds.add(sound)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    fun initFromWorld(objects: List<WorldObject>) {
        stopAll()
        objects.filter { it.soundUrl != null }.forEach {
            playWorldSound(it.soundUrl!!, it.position, it.soundVolume, it.soundRollOff)
        }
    }

    fun stopAll() {
        activeSounds.forEach { 
            it.mediaPlayer?.stop()
            it.mediaPlayer?.release()
        }
        activeSounds.clear()
    }
}