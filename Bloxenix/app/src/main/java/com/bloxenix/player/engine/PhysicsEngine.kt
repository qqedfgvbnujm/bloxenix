package com.bloxenix.player.engine

import com.bloxenix.player.data.model.Vec3
import com.bloxenix.player.data.model.WorldObject

object PhysicsEngine {

    private val velocities = HashMap<String, Vec3>()
    private val defaultGravity = -12.0f
    private val restitution = 0.4f

    fun update(deltaSeconds: Float, objects: List<WorldObject>, playerPos: Vec3) {
        val dt = deltaSeconds.coerceIn(0.001f, 0.05f)

        for (obj in objects) {
            if (obj.anchored) {
                velocities.remove(obj.id)
                continue
            }

            val vel = velocities.getOrPut(obj.id) { Vec3(0f, 0f, 0f) }

            // Surface Material Physics (Ice, Water, Neon)
            val isWater = obj.material.equals("Water", ignoreCase = true)
            val isIce = obj.material.equals("Ice", ignoreCase = true)
            
            val gravity = if (isWater) -2.0f else defaultGravity
            val damping = if (isIce) 0.995f else if (isWater) 0.85f else 0.96f

            // Apply gravity
            vel.y += gravity * dt

            // Apply damping
            vel.x *= damping
            vel.z *= damping

            // Update position
            obj.position.x += vel.x * dt
            obj.position.y += vel.y * dt
            obj.position.z += vel.z * dt

            // Ground plane collision
            val halfHeight = obj.scale.y * 0.5f
            val minGroundY = halfHeight
            if (obj.position.y < minGroundY) {
                obj.position.y = minGroundY
                if (vel.y < -1f) {
                    vel.y = -vel.y * restitution
                } else {
                    vel.y = 0f
                }
            }

            // Player Push Interaction
            val dx = obj.position.x - playerPos.x
            val dz = obj.position.z - playerPos.z
            val distSq = dx * dx + dz * dz
            val minRadius = (obj.scale.x + obj.scale.z) * 0.4f + 0.5f

            if (distSq < minRadius * minRadius && distSq > 0.0001f) {
                val dist = kotlin.math.sqrt(distSq)
                val pushX = (dx / dist) * 4.0f
                val pushZ = (dz / dist) * 4.0f
                vel.x += pushX
                vel.z += pushZ

                if (vel.x * vel.x + vel.z * vel.z > 16f) {
                    ParticleSystem.spawnSparks(Vec3(obj.position.x, obj.position.y, obj.position.z))
                }
            }
        }
    }

    fun applyImpulse(objectId: String, impulse: Vec3) {
        val vel = velocities.getOrPut(objectId) { Vec3(0f, 0f, 0f) }
        vel.x += impulse.x
        vel.y += impulse.y
        vel.z += impulse.z
    }

    fun clear() {
        velocities.clear()
    }
}
