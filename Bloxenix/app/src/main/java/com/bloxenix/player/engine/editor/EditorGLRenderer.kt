package com.bloxenix.player.engine.editor

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.bloxenix.player.data.model.WorldObject
import com.bloxenix.player.engine.Camera
import com.bloxenix.player.engine.ParticleSystem
import com.bloxenix.player.engine.PrimitiveMeshFactory
import com.bloxenix.player.engine.ShaderUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class EditorGLRenderer(val editorState: EditorState, val camera: Camera) : GLSurfaceView.Renderer {

    private var program = 0
    private var aPositionLoc = 0
    private var aNormalLoc = 0
    private var uMVPMatrixLoc = 0
    private var uModelMatrixLoc = 0
    private var uColorLoc = 0
    private var uLightDirLoc = 0
    private var uEmissiveLoc = 0
    
    private var uNumLightsLoc = 0
    private var uLightPositionsLoc = 0
    private var uLightColorsLoc = 0
    private var uLightRangesLoc = 0
    private var uLightIntensitiesLoc = 0

    private val meshBufferCache = HashMap<String, com.bloxenix.player.engine.MeshBuffers>()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private var aspectRatio = 1f
    private var initializationFailed = false
    private var hasLoggedFirstFrame = false

    private fun logGlErrors(stage: String) {
        var error = GLES30.glGetError()
        var count = 0
        while (error != GLES30.GL_NO_ERROR && count < 16) {
            android.util.Log.e("EditorGLRenderer", "OpenGL error at $stage: 0x${error.toString(16)}")
            error = GLES30.glGetError()
            count++
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // EGL may recreate the context after pause/resume; old VBO handles are no longer valid.
        meshBufferCache.clear()
        ParticleSystem.onGlContextCreated()
        program = 0
        initializationFailed = false
        hasLoggedFirstFrame = false
        try {
            GLES30.glClearColor(0.15f, 0.15f, 0.17f, 1f)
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
            
            uNumLightsLoc = GLES30.glGetUniformLocation(program, "uNumLights")
            uLightPositionsLoc = GLES30.glGetUniformLocation(program, "uLightPositions")
            uLightColorsLoc = GLES30.glGetUniformLocation(program, "uLightColors")
            uLightRangesLoc = GLES30.glGetUniformLocation(program, "uLightRanges")
            uLightIntensitiesLoc = GLES30.glGetUniformLocation(program, "uLightIntensities")

            val bindings = listOf(
                "aPosition" to aPositionLoc, "aNormal" to aNormalLoc,
                "uMVPMatrix" to uMVPMatrixLoc, "uModelMatrix" to uModelMatrixLoc,
                "uColor" to uColorLoc, "uLightDir" to uLightDirLoc, "uEmissive" to uEmissiveLoc,
                "uNumLights" to uNumLightsLoc, "uLightPositions" to uLightPositionsLoc,
                "uLightColors" to uLightColorsLoc, "uLightRanges" to uLightRangesLoc,
                "uLightIntensities" to uLightIntensitiesLoc
            )
            val missing = bindings.filter { it.second < 0 }.map { it.first }
            check(missing.isEmpty()) { "Shader program is missing bindings: ${missing.joinToString()}" }
            android.util.Log.i("EditorGLRenderer", "OpenGL context: version=${GLES30.glGetString(GLES30.GL_VERSION)}, renderer=${GLES30.glGetString(GLES30.GL_RENDERER)}")
            logGlErrors("surface-created")
        } catch (e: Exception) {
            initializationFailed = true
            program = 0
            android.util.Log.e("EditorGLRenderer", "GL Initialization failed", e)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.toFloat().coerceAtLeast(1f)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (initializationFailed || program == 0) {
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            return
        }

        ParticleSystem.update(0.016f)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(program)

        System.arraycopy(camera.getProjectionMatrix(aspectRatio), 0, projMatrix, 0, 16)
        System.arraycopy(camera.getViewMatrix(), 0, viewMatrix, 0, 16)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES30.glUniform3f(uLightDirLoc, -0.5f, -1f, -0.3f)
        
        setupPointLights()

        for (obj in editorState.worldData.objects) {
            val isSelected = editorState.selectedObjectIds.contains(obj.id)
            try {
                drawObject(obj, isSelected)
            } catch (e: Exception) {
                android.util.Log.e("EditorGLRenderer", "Skipping invalid mesh for object ${obj.id}", e)
            }
        }

        ParticleSystem.render(vpMatrix, aPositionLoc, uColorLoc, uMVPMatrixLoc, uEmissiveLoc)

        if (!hasLoggedFirstFrame) {
            android.util.Log.i("EditorGLRenderer", "First frame rendered: objects=${editorState.worldData.objects.size}, selected=${editorState.selectedObjectIds.size}")
            hasLoggedFirstFrame = true
        }
        logGlErrors("frame")
    }

    private fun setupPointLights() {
        val lightObjects = editorState.worldData.objects.filter { it.lightColorHex != null }.take(ShaderUtils.MAX_LIGHTS)
        GLES30.glUniform1i(uNumLightsLoc, lightObjects.size)
        
        val positions = FloatArray(lightObjects.size * 3)
        val colors = FloatArray(lightObjects.size * 3)
        val ranges = FloatArray(lightObjects.size)
        val intensities = FloatArray(lightObjects.size)

        lightObjects.forEachIndexed { i, obj ->
            positions[i * 3 + 0] = obj.position.x
            positions[i * 3 + 1] = obj.position.y
            positions[i * 3 + 2] = obj.position.z
            val color = ShaderUtils.colorFromHex(obj.lightColorHex!!)
            colors[i * 3 + 0] = color[0]; colors[i * 3 + 1] = color[1]; colors[i * 3 + 2] = color[2]
            ranges[i] = obj.lightRange
            intensities[i] = obj.lightIntensity
        }

        if (lightObjects.isNotEmpty()) {
            GLES30.glUniform3fv(uLightPositionsLoc, lightObjects.size, positions, 0)
            GLES30.glUniform3fv(uLightColorsLoc, lightObjects.size, colors, 0)
            GLES30.glUniform1fv(uLightRangesLoc, lightObjects.size, ranges, 0)
            GLES30.glUniform1fv(uLightIntensitiesLoc, lightObjects.size, intensities, 0)
        }
    }

    private fun drawObject(obj: WorldObject, isSelected: Boolean) {
        val sx = obj.scale.x
        val sy = obj.scale.y
        val sz = obj.scale.z
        if (!sx.isFinite() || !sy.isFinite() || !sz.isFinite() ||
            kotlin.math.abs(sx) <= 0.000001f ||
            kotlin.math.abs(sy) <= 0.000001f ||
            kotlin.math.abs(sz) <= 0.000001f
        ) {
            android.util.Log.w("EditorGLRenderer", "Skipping object ${obj.id}: invalid or degenerate scale")
            return
        }

        // A reflection reverses triangle winding. Match the front-face rule to the model determinant.
        val mirrored = (sx < 0f) xor (sy < 0f) xor (sz < 0f)
        GLES30.glFrontFace(if (mirrored) GLES30.GL_CW else GLES30.GL_CCW)
        try {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, obj.position.x, obj.position.y, obj.position.z)
            Matrix.rotateM(modelMatrix, 0, obj.rotation.y, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, obj.rotation.x, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, obj.rotation.z, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES30.glUniformMatrix4fv(uMVPMatrixLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniformMatrix4fv(uModelMatrixLoc, 1, false, modelMatrix, 0)

            val color = if (isSelected) floatArrayOf(1f, 0.85f, 0.3f) else ShaderUtils.colorFromHex(obj.colorHex)
            GLES30.glUniform3f(uColorLoc, color[0], color[1], color[2])
            GLES30.glUniform1f(uEmissiveLoc, if (isSelected) 0.5f else if (obj.material == "Neon") 0.85f else 0f)

            val buffers = getOrCreateBuffers(obj.shape, obj.modelUrl)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers.vbo)
            GLES30.glEnableVertexAttribArray(aPositionLoc)
            GLES30.glVertexAttribPointer(aPositionLoc, 3, GLES30.GL_FLOAT, false, 0, 0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers.nbo)
            GLES30.glEnableVertexAttribArray(aNormalLoc)
            GLES30.glVertexAttribPointer(aNormalLoc, 3, GLES30.GL_FLOAT, false, 0, 0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffers.ibo)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, buffers.indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        } finally {
            GLES30.glFrontFace(GLES30.GL_CCW)
        }
    }

    private fun getOrCreateBuffers(shape: String, modelUrl: String? = null): com.bloxenix.player.engine.MeshBuffers {
        val cacheKey = modelUrl ?: shape
        return meshBufferCache.getOrPut(cacheKey) {
            val mesh = PrimitiveMeshFactory.getMesh(shape, modelUrl)
            val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(mesh.positions.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer().put(mesh.positions).apply { position(0) }
            val normalBuffer: FloatBuffer = ByteBuffer.allocateDirect(mesh.normals.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer().put(mesh.normals).apply { position(0) }
            val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(mesh.indices.size * 2)
                .order(ByteOrder.nativeOrder()).asShortBuffer().put(mesh.indices).apply { position(0) }

            val handles = IntArray(3)
            GLES30.glGenBuffers(3, handles, 0)
            try {
                check(handles.all { it != 0 }) { "OpenGL failed to allocate mesh buffers" }
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, handles[0])
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.positions.size * 4, vertexBuffer, GLES30.GL_STATIC_DRAW)
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, handles[1])
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.normals.size * 4, normalBuffer, GLES30.GL_STATIC_DRAW)
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, handles[2])
                GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.indices.size * 2, indexBuffer, GLES30.GL_STATIC_DRAW)

                val glError = GLES30.glGetError()
                check(glError == GLES30.GL_NO_ERROR) { "OpenGL mesh buffer upload failed: 0x${glError.toString(16)}" }
                com.bloxenix.player.engine.MeshBuffers(handles[0], handles[1], handles[2], mesh.indices.size)
            } catch (e: Exception) {
                GLES30.glDeleteBuffers(handles.size, handles, 0)
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
                throw e
            }
        }
    }
}