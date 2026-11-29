
package com.bloxenix.player.engine

import android.opengl.GLES30

object ShaderUtils {

    const val MAX_LIGHTS = 4

    const val VERTEX_SHADER = """#version 300 es
uniform mat4 uMVPMatrix;
uniform mat4 uModelMatrix;

in vec3 aPosition;
in vec3 aNormal;

out vec3 vNormal;
out vec3 vWorldPos;

void main() {
    vNormal = transpose(inverse(mat3(uModelMatrix))) * aNormal;

    vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
    vWorldPos = worldPos.xyz;

    gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
}
"""

    const val FRAGMENT_SHADER = """#version 300 es
precision mediump float;

in vec3 vNormal;
in vec3 vWorldPos;

uniform vec3 uColor;
uniform vec3 uLightDir;
uniform float uEmissive;

uniform int uNumLights;
uniform vec3 uLightPositions[$MAX_LIGHTS];
uniform vec3 uLightColors[$MAX_LIGHTS];
uniform float uLightRanges[$MAX_LIGHTS];
uniform float uLightIntensities[$MAX_LIGHTS];

out vec4 fragColor;

void main() {
    vec3 normal = normalize(vNormal);

    float sunDiffuse = max(
        dot(normal, normalize(-uLightDir)),
        0.0
    );

    float ambient = 0.25;
    vec3 finalLighting = uColor * (ambient + sunDiffuse * 0.4);

    for (int i = 0; i < uNumLights; i++) {
        vec3 lightVec = uLightPositions[i] - vWorldPos;
        float dist = length(lightVec);

        if (dist < uLightRanges[i] && uLightRanges[i] > 0.0) {
            vec3 lightDir = normalize(lightVec);

            float diffuse = max(dot(normal, lightDir), 0.0);
            float attenuation = 1.0 - (dist / uLightRanges[i]);

            finalLighting +=
                uLightColors[i] *
                uColor *
                diffuse *
                attenuation *
                uLightIntensities[i];
        }
    }

    vec3 finalColor = mix(finalLighting, uColor, uEmissive);

    fragColor = vec4(finalColor, 1.0);
}
"""

    fun buildProgram(): Int {
        val vertexShader = compile(
            GLES30.GL_VERTEX_SHADER,
            VERTEX_SHADER
        )

        val fragmentShader = try {
            compile(
                GLES30.GL_FRAGMENT_SHADER,
                FRAGMENT_SHADER
            )
        } catch (e: Exception) {
            GLES30.glDeleteShader(vertexShader)
            throw e
        }

        val program = GLES30.glCreateProgram()

        if (program == 0) {
            GLES30.glDeleteShader(vertexShader)
            GLES30.glDeleteShader(fragmentShader)
            throw RuntimeException("Failed to create OpenGL program")
        }

        GLES30.glAttachShader(program, vertexShader)
        GLES30.glAttachShader(program, fragmentShader)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(
            program,
            GLES30.GL_LINK_STATUS,
            linkStatus,
            0
        )

        GLES30.glDeleteShader(vertexShader)
        GLES30.glDeleteShader(fragmentShader)

        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            GLES30.glDeleteProgram(program)

            throw RuntimeException("Program link failed: $log")
        }

        return program
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)

        if (shader == 0) {
            throw RuntimeException("Failed to create shader: type=$type")
        }

        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)

        val compileStatus = IntArray(1)
        GLES30.glGetShaderiv(
            shader,
            GLES30.GL_COMPILE_STATUS,
            compileStatus,
            0
        )

        if (compileStatus[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)

            throw RuntimeException("Shader compile failed: $log")
        }

        return shader
    }

    fun colorFromHex(hex: String): FloatArray {
        val clean = hex.trim().removePrefix("#")

        return try {
            when (clean.length) {
                6 -> {
                    val r = clean.substring(0, 2).toInt(16) / 255f
                    val g = clean.substring(2, 4).toInt(16) / 255f
                    val b = clean.substring(4, 6).toInt(16) / 255f
                    floatArrayOf(r, g, b)
                }
                8 -> {
                    val r = clean.substring(2, 4).toInt(16) / 255f
                    val g = clean.substring(4, 6).toInt(16) / 255f
                    val b = clean.substring(6, 8).toInt(16) / 255f
                    floatArrayOf(r, g, b)
                }
                3 -> {
                    val r = (clean.substring(0, 1) + clean.substring(0, 1)).toInt(16) / 255f
                    val g = (clean.substring(1, 2) + clean.substring(1, 2)).toInt(16) / 255f
                    val b = (clean.substring(2, 3) + clean.substring(2, 3)).toInt(16) / 255f
                    floatArrayOf(r, g, b)
                }
                else -> floatArrayOf(1f, 1f, 1f)
            }
        } catch (_: Throwable) {
            floatArrayOf(1f, 1f, 1f)
        }
    }
}