package com.bloxenix.player.engine

import com.bloxenix.player.data.model.Vec3
import com.bloxenix.player.data.model.WorldObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.cos

class PlayerController(spawn: Vec3) {

    var position = Vec3(spawn.x, spawn.y, spawn.z)
    var velocityY = 0f
    var moveSpeed = 4.5f
    var isGrounded = false

    private val gravity = -18f
    private val playerHalfHeight = 0.9f
    private val playerRadius = 0.35f

    fun update(deltaSeconds: Float, moveX: Float, moveZ: Float, cameraYawDegrees: Float, objects: List<WorldObject>) {
        if (moveX != 0f || moveZ != 0f) {
            val yawRad = Math.toRadians(cameraYawDegrees.toDouble())
            val forwardX = sin(yawRad).toFloat()
            val forwardZ = cos(yawRad).toFloat()
            val rightX = cos(yawRad).toFloat()
            val rightZ = -sin(yawRad).toFloat()

            val dx = (forwardX * moveZ + rightX * moveX) * moveSpeed * deltaSeconds
            val dz = (forwardZ * moveZ + rightZ * moveX) * moveSpeed * deltaSeconds

            val newX = position.x + dx
            val newZ = position.z + dz
            if (!collidesHorizontally(newX, position.z, objects)) position.x = newX
            if (!collidesHorizontally(position.x, newZ, objects)) position.z = newZ
        }

        val previousY = position.y
        velocityY += gravity * deltaSeconds
        val newY = previousY + velocityY * deltaSeconds

        val supportTop = if (velocityY <= 0f) {
            findGroundY(position.x, position.z, previousY, newY, objects)
        } else {
            null
        }

        if (supportTop != null) {
            position.y = supportTop + playerHalfHeight
            velocityY = 0f
            isGrounded = true
        } else {
            position.y = newY
            isGrounded = false
        }
    }

    fun jump() {
        if (isGrounded) {
            velocityY = 7.5f
            isGrounded = false
        }
    }

    private fun collidesHorizontally(x: Float, z: Float, objects: List<WorldObject>): Boolean {
        for (obj in objects) {
            if (!obj.collidable) continue
            val halfX = obj.scale.x / 2f
            val halfZ = obj.scale.z / 2f
            val halfY = obj.scale.y / 2f
            val withinY = position.y + playerHalfHeight > obj.position.y - halfY &&
                    position.y - playerHalfHeight < obj.position.y + halfY
            if (!withinY) continue

            val closestX = max(obj.position.x - halfX, min(x, obj.position.x + halfX))
            val closestZ = max(obj.position.z - halfZ, min(z, obj.position.z + halfZ))
            val distX = x - closestX
            val distZ = z - closestZ
            if (distX * distX + distZ * distZ < playerRadius * playerRadius) return true
        }
        return false
    }

    private fun findGroundY(
        x: Float,
        z: Float,
        previousCenterY: Float,
        nextCenterY: Float,
        objects: List<WorldObject>
    ): Float? {
        val previousFeetY = previousCenterY - playerHalfHeight
        val nextFeetY = nextCenterY - playerHalfHeight
        var highestSupport: Float? = null

        for (obj in objects) {
            if (!obj.collidable) continue

            val halfX = obj.scale.x / 2f
            val halfZ = obj.scale.z / 2f
            val topY = obj.position.y + obj.scale.y / 2f
            val withinBounds =
                x >= obj.position.x - halfX && x <= obj.position.x + halfX &&
                z >= obj.position.z - halfZ && z <= obj.position.z + halfZ
            val crossedTopWhileFalling =
                previousFeetY >= topY - 0.05f && nextFeetY <= topY

            if (withinBounds && crossedTopWhileFalling &&
                (highestSupport == null || topY > highestSupport!!)
            ) {
                highestSupport = topY
            }
        }
        return highestSupport
    }
}