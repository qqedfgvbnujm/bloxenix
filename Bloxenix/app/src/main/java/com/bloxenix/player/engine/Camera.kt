package com.bloxenix.player.engine

import android.opengl.Matrix
import com.bloxenix.player.data.model.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min

class Camera {

    var target = Vec3(0f, 2f, 0f)
    var yaw = 0f
    var pitch = 20f
    var distance = 8f
    var isFirstPerson = false

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)

    fun rotate(deltaYaw: Float, deltaPitch: Float) {
        yaw = (yaw + deltaYaw) % 360f
        pitch = max(-80f, min(80f, pitch + deltaPitch))
    }

    fun zoom(deltaDistance: Float) {
        distance = max(if (isFirstPerson) 0.1f else 2f, min(30f, distance + deltaDistance))
        if (distance <= 0.5f) isFirstPerson = true else if (distance > 1f) isFirstPerson = false
    }

    fun eyePosition(): FloatArray {
        val yawRad = Math.toRadians(yaw.toDouble())
        val pitchRad = Math.toRadians(pitch.toDouble())
        val x = target.x + (distance * cos(pitchRad) * sin(yawRad)).toFloat()
        val y = target.y + (distance * sin(pitchRad)).toFloat()
        val z = target.z + (distance * cos(pitchRad) * cos(yawRad)).toFloat()
        return floatArrayOf(x, y, z)
    }

    fun getViewMatrix(): FloatArray {
        val eye = eyePosition()
        Matrix.setLookAtM(
            viewMatrix, 0,
            eye[0], eye[1], eye[2],
            target.x, target.y, target.z,
            0f, 1f, 0f
        )
        return viewMatrix
    }

    fun getProjectionMatrix(aspectRatio: Float): FloatArray {
        Matrix.perspectiveM(projMatrix, 0, 60f, aspectRatio, 0.1f, 500f)
        return projMatrix
    }
}