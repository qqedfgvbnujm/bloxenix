package com.bloxenix.player.engine.editor

import android.opengl.GLU
import android.opengl.Matrix
import com.bloxenix.player.data.model.WorldObject
import com.bloxenix.player.engine.Camera

data class Ray(val origin: FloatArray, val direction: FloatArray)

object RaycastUtils {

    fun screenPointToRay(
        screenX: Float, screenY: Float,
        viewportWidth: Int, viewportHeight: Int,
        camera: Camera
    ): Ray {
        val viewMatrix = camera.getViewMatrix()
        val projMatrix = camera.getProjectionMatrix(viewportWidth.toFloat() / viewportHeight.toFloat().coerceAtLeast(1f))

        val viewport = intArrayOf(0, 0, viewportWidth, viewportHeight)
        val nearPoint = FloatArray(4)
        val farPoint = FloatArray(4)

        val glY = viewportHeight - screenY

        GLU.gluUnProject(screenX, glY, 0f, viewMatrix, 0, projMatrix, 0, viewport, 0, nearPoint, 0)
        GLU.gluUnProject(screenX, glY, 1f, viewMatrix, 0, projMatrix, 0, viewport, 0, farPoint, 0)

        val origin = floatArrayOf(nearPoint[0] / nearPoint[3], nearPoint[1] / nearPoint[3], nearPoint[2] / nearPoint[3])
        val far = floatArrayOf(farPoint[0] / farPoint[3], farPoint[1] / farPoint[3], farPoint[2] / farPoint[3])

        val direction = floatArrayOf(far[0] - origin[0], far[1] - origin[1], far[2] - origin[2])
        val length = Math.sqrt((direction[0] * direction[0] + direction[1] * direction[1] + direction[2] * direction[2]).toDouble()).toFloat()
        direction[0] /= length; direction[1] /= length; direction[2] /= length

        return Ray(origin, direction)
    }

    fun rayIntersectsObject(ray: Ray, obj: WorldObject): Float? {
        val halfX = obj.scale.x / 2f
        val halfY = obj.scale.y / 2f
        val halfZ = obj.scale.z / 2f

        val minBound = floatArrayOf(obj.position.x - halfX, obj.position.y - halfY, obj.position.z - halfZ)
        val maxBound = floatArrayOf(obj.position.x + halfX, obj.position.y + halfY, obj.position.z + halfZ)

        var tMin = Float.NEGATIVE_INFINITY
        var tMax = Float.POSITIVE_INFINITY

        for (axis in 0..2) {
            val dir = ray.direction[axis]
            val origin = ray.origin[axis]

            if (Math.abs(dir) < 1e-6f) {
                if (origin < minBound[axis] || origin > maxBound[axis]) return null
            } else {
                var t1 = (minBound[axis] - origin) / dir
                var t2 = (maxBound[axis] - origin) / dir
                if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
                tMin = maxOf(tMin, t1)
                tMax = minOf(tMax, t2)
                if (tMin > tMax) return null
            }
        }

        return if (tMax >= 0f) maxOf(tMin, 0f) else null
    }

    fun findClosestHit(ray: Ray, objects: List<WorldObject>): WorldObject? {
        var closest: WorldObject? = null
        var closestDistance = Float.MAX_VALUE

        for (obj in objects) {
            val distance = rayIntersectsObject(ray, obj)
            if (distance != null && distance < closestDistance) {
                closestDistance = distance
                closest = obj
            }
        }
        return closest
    }
}