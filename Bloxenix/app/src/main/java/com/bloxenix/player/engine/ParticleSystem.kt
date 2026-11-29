package com.bloxenix.player.engine

import android.opengl.GLES30
import com.bloxenix.player.data.model.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

enum class ParticleType { FIRE, SMOKE, SPARKS, EXPLOSION, RAIN }

data class Particle(
    val position: Vec3,
    val velocity: Vec3,
    val color: FloatArray,
    var size: Float,
    var life: Float,
    val maxLife: Float,
    val gravity: Float = -2.0f
)

object ParticleSystem {

    private val particles = ArrayList<Particle>()
    private val maxParticles = 300

    private var quadVbo = 0
    private var quadIbo = 0
    private var isInitialized = false

    /** Resets context-owned GPU handles after GLSurfaceView recreates its EGL context. */
    fun onGlContextCreated() {
        quadVbo = 0
        quadIbo = 0
        isInitialized = false
    }

    private fun initBuffers() {
        if (isInitialized) return
        val positions = floatArrayOf(
            -0.1f, -0.1f, 0f,
             0.1f, -0.1f, 0f,
             0.1f,  0.1f, 0f,
            -0.1f,  0.1f, 0f
        )
        val indices = shortArrayOf(0, 1, 2, 0, 2, 3)

        val vBuf: FloatBuffer = ByteBuffer.allocateDirect(positions.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().put(positions).apply { position(0) }
        val iBuf: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().put(indices).apply { position(0) }

        val handles = IntArray(2)
        GLES30.glGenBuffers(2, handles, 0)
        quadVbo = handles[0]
        quadIbo = handles[1]

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, positions.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadIbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES30.GL_STATIC_DRAW)

        isInitialized = true
    }

    fun spawnExplosion(pos: Vec3, count: Int = 30) {
        val rand = java.util.Random()
        for (i in 0 until count) {
            if (particles.size >= maxParticles) break
            val vx = (rand.nextFloat() - 0.5f) * 6f
            val vy = rand.nextFloat() * 7f + 1f
            val vz = (rand.nextFloat() - 0.5f) * 6f
            val color = if (i % 2 == 0) floatArrayOf(1f, 0.4f, 0.1f) else floatArrayOf(1f, 0.9f, 0.2f)
            particles.add(Particle(Vec3(pos.x, pos.y, pos.z), Vec3(vx, vy, vz), color, 0.25f, 1.2f, 1.2f, -8f))
        }
    }

    fun spawnFire(pos: Vec3, count: Int = 10) {
        val rand = java.util.Random()
        for (i in 0 until count) {
            if (particles.size >= maxParticles) break
            val vx = (rand.nextFloat() - 0.5f) * 1f
            val vy = rand.nextFloat() * 2f + 1f
            val vz = (rand.nextFloat() - 0.5f) * 1f
            val color = floatArrayOf(1f, 0.5f + rand.nextFloat() * 0.4f, 0.1f)
            particles.add(Particle(Vec3(pos.x + (rand.nextFloat() - 0.5f) * 0.5f, pos.y, pos.z + (rand.nextFloat() - 0.5f) * 0.5f), Vec3(vx, vy, vz), color, 0.2f, 0.8f, 0.8f, 1f))
        }
    }

    fun spawnSparks(pos: Vec3, count: Int = 15) {
        val rand = java.util.Random()
        for (i in 0 until count) {
            if (particles.size >= maxParticles) break
            val vx = (rand.nextFloat() - 0.5f) * 4f
            val vy = rand.nextFloat() * 4f
            val vz = (rand.nextFloat() - 0.5f) * 4f
            particles.add(Particle(Vec3(pos.x, pos.y, pos.z), Vec3(vx, vy, vz), floatArrayOf(1f, 0.9f, 0.3f), 0.12f, 0.6f, 0.6f, -9.8f))
        }
    }

    fun update(deltaSeconds: Float) {
        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.life -= deltaSeconds
            if (p.life <= 0f) {
                iterator.remove()
                continue
            }
            p.velocity.y += p.gravity * deltaSeconds
            p.position.x += p.velocity.x * deltaSeconds
            p.position.y += p.velocity.y * deltaSeconds
            p.position.z += p.velocity.z * deltaSeconds
        }
    }

    fun render(vpMatrix: FloatArray, aPosLoc: Int, uColorLoc: Int, uMVPMatrixLoc: Int, uEmissiveLoc: Int) {
        if (particles.isEmpty()) return
        initBuffers()

        GLES30.glUniform1f(uEmissiveLoc, 1.0f)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glEnableVertexAttribArray(aPosLoc)
        GLES30.glVertexAttribPointer(aPosLoc, 3, GLES30.GL_FLOAT, false, 0, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadIbo)

        val modelMatrix = FloatArray(16)
        val mvpMatrix = FloatArray(16)

        for (p in particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val c = p.color

            android.opengl.Matrix.setIdentityM(modelMatrix, 0)
            android.opengl.Matrix.translateM(modelMatrix, 0, p.position.x, p.position.y, p.position.z)
            android.opengl.Matrix.scaleM(modelMatrix, 0, p.size * alpha, p.size * alpha, p.size * alpha)
            android.opengl.Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES30.glUniformMatrix4fv(uMVPMatrixLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform3f(uColorLoc, c[0] * alpha, c[1] * alpha, c[2] * alpha)

            GLES30.glDrawElements(GLES30.GL_TRIANGLES, 6, GLES30.GL_UNSIGNED_SHORT, 0)
        }
    }

    fun clear() {
        particles.clear()
    }
}