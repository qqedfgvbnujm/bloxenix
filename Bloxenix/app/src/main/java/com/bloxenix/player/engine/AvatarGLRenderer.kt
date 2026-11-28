package com.bloxenix.player.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.View
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class AvatarGLRenderer : GLSurfaceView.Renderer {

    private var program = 0
    private var aPositionLoc = 0
    private var aNormalLoc = 0
    private var uMVPMatrixLoc = 0
    private var uModelMatrixLoc = 0
    private var uColorLoc = 0
    private var uLightDirLoc = 0
    private var uEmissiveLoc = 0

    private val meshBufferCache = HashMap<String, MeshBuffers>()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    var avatarYaw = 0f
    var avatarPitch = 0f
    var avatarColorHex: String = "#1E88E5"
    var skinColorHex: String = "#FFCC80"
    var headColorHex = "#FFCC80"
    var torsoColorHex = "#1E88E5"
    var leftArmColorHex = "#FFCC80"
    var rightArmColorHex = "#FFCC80"
    var leftLegColorHex = "#1E88E5"
    var rightLegColorHex = "#1E88E5"
    var hairColorHex = "#3E2723"
    var equippedAccessoryModelName: String? = null
    var equippedAccessoryType: String = "Hat"
    var autoRotate: Boolean = true

    fun attachTouchRotation(view: View) {
        var previousX = 0f
        var previousY = 0f
        view.setOnTouchListener { v, event ->
            v.performClick()
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    previousX = event.x
                    previousY = event.y
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - previousX
                    val dy = event.y - previousY

                    autoRotate = false
                    avatarYaw += dx * 0.5f
                    avatarPitch = (avatarPitch + dy * 0.5f).coerceIn(-80f, 80f)

                    previousX = event.x
                    previousY = event.y
                    (view as? GLSurfaceView)?.requestRender()
                }
            }
            true
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            GLES30.glClearColor(0.12f, 0.12f, 0.15f, 1f)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glEnable(GLES30.GL_CULL_FACE)

            program = ShaderUtils.buildProgram()
            aPositionLoc = GLES30.glGetAttribLocation(program, "aPosition")
            aNormalLoc = GLES30.glGetAttribLocation(program, "aNormal")
            uMVPMatrixLoc = GLES30.glGetUniformLocation(program, "uMVPMatrix")
            uModelMatrixLoc = GLES30.glGetUniformLocation(program, "uModelMatrix")
            uColorLoc = GLES30.glGetUniformLocation(program, "uColor")
            uLightDirLoc = GLES30.glGetUniformLocation(program, "uLightDir")
            uEmissiveLoc = GLES30.glGetUniformLocation(program, "uEmissive")
        } catch (e: Exception) {
            android.util.Log.e("AvatarGLRenderer", "GL Init failed", e)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.toFloat().coerceAtLeast(1f)
        Matrix.perspectiveM(projMatrix, 0, 45f, aspect, 0.1f, 100f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(program)

        if (autoRotate) {
            avatarYaw = (avatarYaw + 0.3f) % 360f
        }

        // Camera focused directly at center of 3D character
        Matrix.setLookAtM(viewMatrix, 0, 0f, -0.3f, 5.0f, 0f, -0.3f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES30.glUniform3f(uLightDirLoc, -0.5f, -1f, -0.3f)

        drawHumanoidCharacter()
    }

    private fun drawHumanoidCharacter() {
        val headColor = ShaderUtils.colorFromHex(headColorHex)
        val torsoColor = ShaderUtils.colorFromHex(torsoColorHex)
        val leftArmColor = ShaderUtils.colorFromHex(leftArmColorHex)
        val rightArmColor = ShaderUtils.colorFromHex(rightArmColorHex)
        val leftLegColor = ShaderUtils.colorFromHex(leftLegColorHex)
        val rightLegColor = ShaderUtils.colorFromHex(rightLegColorHex)
        val hairColor = ShaderUtils.colorFromHex(hairColorHex)
        val faceColor = ShaderUtils.colorFromHex("#1A1A1A")

        val timeSec = System.currentTimeMillis() * 0.003f
        val bob = kotlin.math.sin(timeSec.toDouble()).toFloat() * 0.03f
        val leftArmSwing = kotlin.math.sin(timeSec.toDouble()).toFloat() * 6f
        val rightArmSwing = -leftArmSwing

        // 1. Torso - Height 1.2f (Top +0.6f, Bottom -0.6f)
        drawPart(0f, 0f + bob, 0f, avatarYaw, avatarPitch, 0f, 1f, 1.2f, 0.5f, torsoColor, "PartTorso")

        // 2. Head - Height 0.6f (Bottom +0.6f, Top +1.2f)
        drawPart(0f, 0.90f + bob, 0f, avatarYaw, avatarPitch, 0f, 0.6f, 0.6f, 0.6f, headColor, "PartHead")

        // 2a. Hair (Top of head)
        drawPart(0f, 1.21f + bob, -0.02f, avatarYaw, avatarPitch, 0f, 0.62f, 0.1f, 0.62f, hairColor, "PartHead")

        // 2b. Facial details (Eyes & Mouth)
        drawPart(-0.13f, 0.95f + bob, 0.301f, avatarYaw, avatarPitch, 0f, 0.08f, 0.1f, 0.02f, faceColor, "PartHead")
        drawPart(0.13f, 0.95f + bob, 0.301f, avatarYaw, avatarPitch, 0f, 0.08f, 0.1f, 0.02f, faceColor, "PartHead")
        drawPart(0f, 0.80f + bob, 0.301f, avatarYaw, avatarPitch, 0f, 0.18f, 0.05f, 0.02f, faceColor, "PartHead")

        // 3. Left & Right Arms
        drawPart(-0.70f, 0.5f + bob, 0f, avatarYaw, avatarPitch, leftArmSwing, 0.4f, 1.2f, 0.4f, leftArmColor, "PartLimb")
        drawPart(0.70f, 0.5f + bob, 0f, avatarYaw, avatarPitch, rightArmSwing, 0.4f, 1.2f, 0.4f, rightArmColor, "PartLimb")

        // 4. Left & Right Legs
        drawPart(-0.25f, -0.60f + (bob * 0.5f), 0f, avatarYaw, avatarPitch, 0f, 0.42f, 1.2f, 0.42f, leftLegColor, "PartLimb")
        drawPart(0.25f, -0.60f + (bob * 0.5f), 0f, avatarYaw, avatarPitch, 0f, 0.42f, 1.2f, 0.42f, rightLegColor, "PartLimb")

        // 5. Equipped 3D Accessory
        equippedAccessoryModelName?.let { modelName ->
            if (modelName.isNotBlank()) {
                val accColor = ShaderUtils.colorFromHex("#FFD54F")
                when (equippedAccessoryType) {
                    "Hat" -> drawPart(0f, 1.25f + bob, 0f, avatarYaw, avatarPitch, 0f, 0.8f, 0.8f, 0.8f, accColor, modelName)
                    "Sword" -> drawPart(0.9f, 0.1f + bob, 0f, avatarYaw, avatarPitch, 30f, 0.6f, 0.6f, 0.6f, accColor, modelName)
                    "Shield" -> drawPart(-0.9f, 0.1f + bob, 0.3f, avatarYaw, avatarPitch, 0f, 0.8f, 0.8f, 0.2f, accColor, modelName)
                    else -> drawPart(0f, 1.25f + bob, 0f, avatarYaw, avatarPitch, 0f, 0.8f, 0.8f, 0.8f, accColor, modelName)
                }
            }
        }
    }

    private fun drawPart(
        px: Float, py: Float, pz: Float,
        yaw: Float, globalPitch: Float, localPitch: Float,
        sx: Float, sy: Float, sz: Float,
        color: FloatArray,
        shapeName: String
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, globalPitch, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, px, py, pz)
        Matrix.rotateM(modelMatrix, 0, localPitch, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(uMVPMatrixLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelMatrixLoc, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(uColorLoc, color[0], color[1], color[2])
        GLES30.glUniform1f(uEmissiveLoc, 0f)

        val buffers = getOrCreateBuffers(shapeName)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers.vbo)
        GLES30.glEnableVertexAttribArray(aPositionLoc)
        GLES30.glVertexAttribPointer(aPositionLoc, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers.nbo)
        GLES30.glEnableVertexAttribArray(aNormalLoc)
        GLES30.glVertexAttribPointer(aNormalLoc, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffers.ibo)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, buffers.indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    private fun getOrCreateBuffers(shape: String): MeshBuffers {
        return meshBufferCache.getOrPut(shape) {
            val mesh = PrimitiveMeshFactory.getMesh(shape)
            val vertexBuffer = java.nio.ByteBuffer.allocateDirect(mesh.positions.size * 4)
                .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().put(mesh.positions).apply { position(0) }
            val normalBuffer = java.nio.ByteBuffer.allocateDirect(mesh.normals.size * 4)
                .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().put(mesh.normals).apply { position(0) }
            val indexBuffer = java.nio.ByteBuffer.allocateDirect(mesh.indices.size * 2)
                .order(java.nio.ByteOrder.nativeOrder()).asShortBuffer().put(mesh.indices).apply { position(0) }

            val handles = IntArray(3)
            GLES30.glGenBuffers(3, handles, 0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, handles[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.positions.size * 4, vertexBuffer, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, handles[1])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.normals.size * 4, normalBuffer, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, handles[2])
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.indices.size * 2, indexBuffer, GLES30.GL_STATIC_DRAW)

            MeshBuffers(handles[0], handles[1], handles[2], mesh.indices.size)
        }
    }
}
