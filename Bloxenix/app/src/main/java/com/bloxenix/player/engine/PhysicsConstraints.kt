package com.bloxenix.player.engine

import com.bloxenix.player.data.model.Vec3
import kotlin.math.sqrt

data class SpringConstraint(
    var bodyAId: String = "",
    var bodyBId: String = "",
    var restLength: Float = 2.0f,
    var stiffness: Float = 50.0f,
    var damping: Float = 2.0f
)

data class HingeConstraint(
    var bodyAId: String = "",
    var bodyBId: String = "",
    var anchorPos: Vec3 = Vec3(),
    var axis: Vec3 = Vec3(0f, 1f, 0f)
)

object PhysicsConstraintSolver {
    fun solveSpring(posA: Vec3, posB: Vec3, spring: SpringConstraint): Pair<Vec3, Vec3> {
        val dx = posB.x - posA.x
        val dy = posB.y - posA.y
        val dz = posB.z - posA.z
        val currentDist = sqrt(dx * dx + dy * dy + dz * dz)
        if (currentDist == 0f) return Pair(posA, posB)

        val force = (currentDist - spring.restLength) * spring.stiffness
        val nx = dx / currentDist
        val ny = dy / currentDist
        val nz = dz / currentDist

        val correctionX = nx * force * 0.005f
        val correctionY = ny * force * 0.005f
        val correctionZ = nz * force * 0.005f

        return Pair(
            Vec3(posA.x + correctionX, posA.y + correctionY, posA.z + correctionZ),
            Vec3(posB.x - correctionX, posB.y - correctionY, posB.z - correctionZ)
        )
    }
}
