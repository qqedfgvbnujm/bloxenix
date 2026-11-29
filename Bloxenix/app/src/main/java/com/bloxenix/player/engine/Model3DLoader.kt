package com.bloxenix.player.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Model3DLoader {

    private val meshCache = HashMap<String, Mesh>()

    /**
     * Parses a Wavefront .obj text string into a GL Mesh.
     */
    fun loadObj(objText: String): Mesh {
        val rawPositions = ArrayList<FloatArray>()
        val rawNormals = ArrayList<FloatArray>()

        val outPositions = ArrayList<Float>()
        val outNormals = ArrayList<Float>()
        val outIndices = ArrayList<Short>()

        val vertexIndexMap = HashMap<String, Short>()

        for (line in objText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("v ")) {
                val parts = trimmed.split("\\s+".toRegex())
                if (parts.size >= 4) {
                    rawPositions.add(floatArrayOf(parts[1].toFloat(), parts[2].toFloat(), parts[3].toFloat()))
                }
            } else if (trimmed.startsWith("vn ")) {
                val parts = trimmed.split("\\s+".toRegex())
                if (parts.size >= 4) {
                    rawNormals.add(floatArrayOf(parts[1].toFloat(), parts[2].toFloat(), parts[3].toFloat()))
                }
            } else if (trimmed.startsWith("f ")) {
                val parts = trimmed.split("\\s+".toRegex()).drop(1)
                if (parts.size >= 3) {
                    for (i in 1 until parts.size - 1) {
                        val v1 = parseFaceVertex(parts[0], rawPositions, rawNormals, outPositions, outNormals, vertexIndexMap)
                        val v2 = parseFaceVertex(parts[i], rawPositions, rawNormals, outPositions, outNormals, vertexIndexMap)
                        val v3 = parseFaceVertex(parts[i + 1], rawPositions, rawNormals, outPositions, outNormals, vertexIndexMap)

                        outIndices.add(v1)
                        outIndices.add(v2)
                        outIndices.add(v3)
                    }
                }
            }
        }

        return Mesh(outPositions.toFloatArray(), outNormals.toFloatArray(), outIndices.toShortArray())
    }

    private fun parseFaceVertex(
        part: String,
        rawPositions: List<FloatArray>,
        rawNormals: List<FloatArray>,
        outPositions: MutableList<Float>,
        outNormals: MutableList<Float>,
        indexMap: MutableMap<String, Short>
    ): Short {
        indexMap[part]?.let { return it }

        val sub = part.split("/")
        val pIdx = sub[0].toIntOrNull()?.let { if (it > 0) it - 1 else rawPositions.size + it } ?: 0
        val nIdx = if (sub.size >= 3) sub[2].toIntOrNull()?.let { if (it > 0) it - 1 else rawNormals.size + it } else null

        val p = if (pIdx in rawPositions.indices) rawPositions[pIdx] else floatArrayOf(0f, 0f, 0f)
        val n = if (nIdx != null && nIdx in rawNormals.indices) rawNormals[nIdx] else floatArrayOf(0f, 1f, 0f)

        val vertexCount = outPositions.size / 3
        require(vertexCount < 65536) {
            "OBJ model exceeds the 16-bit index limit (65,536 vertices)"
        }
        val newIndex = vertexCount.toShort()
        outPositions.add(p[0]); outPositions.add(p[1]); outPositions.add(p[2])
        outNormals.add(n[0]); outNormals.add(n[1]); outNormals.add(n[2])

        indexMap[part] = newIndex
        return newIndex
    }

    fun getPresetModelNames(): List<String> = listOf(
        "Tree", "House", "Car", "Chair", "Chest", "Sword", "Robot"
    )

    fun getPresetMesh(name: String): Mesh = meshCache.getOrPut(name) {
        when (name) {
            "Tree" -> buildTreeMesh()
            "House" -> buildHouseMesh()
            "Car" -> buildCarMesh()
            "Chair" -> buildChairMesh()
            "Chest" -> buildChestMesh()
            "Sword" -> buildSwordMesh()
            "Robot" -> buildRobotMesh()
            else -> PrimitiveMeshFactory.getMesh("Cube")
        }
    }

    private fun buildCompoundMesh(builder: MeshBuilder.() -> Unit): Mesh {
        val mb = MeshBuilder()
        mb.builder()
        return mb.toMesh()
    }

    private fun buildTreeMesh(): Mesh = buildCompoundMesh {
        // Trunk (Cylinder/Box)
        addBox(0f, 0f, 0f, 0.5f, 2.5f, 0.5f)
        // Foliage Layers (Spheres/Cones)
        addCone(0f, 1.5f, 0f, 2.0f, 1.5f)
        addCone(0f, 2.2f, 0f, 1.5f, 1.2f)
        addCone(0f, 2.8f, 0f, 1.0f, 1.0f)
    }

    private fun buildHouseMesh(): Mesh = buildCompoundMesh {
        // Main House Body
        addBox(0f, 0f, 0f, 3.0f, 2.0f, 3.0f)
        // Roof
        addPyramid(0f, 1.5f, 0f, 3.4f, 1.5f, 3.4f)
        // Door
        addBox(0f, -0.4f, 1.52f, 0.8f, 1.2f, 0.1f)
    }

    private fun buildCarMesh(): Mesh = buildCompoundMesh {
        // Body base
        addBox(0f, 0f, 0f, 2.2f, 0.7f, 3.8f)
        // Cabin
        addBox(0f, 0.6f, -0.2f, 1.8f, 0.7f, 2.0f)
        // Wheels
        addCylinder(-1.1f, -0.3f, 1.1f, 0.6f, 0.3f)
        addCylinder(1.1f, -0.3f, 1.1f, 0.6f, 0.3f)
        addCylinder(-1.1f, -0.3f, -1.1f, 0.6f, 0.3f)
        addCylinder(1.1f, -0.3f, -1.1f, 0.6f, 0.3f)
    }

    private fun buildChairMesh(): Mesh = buildCompoundMesh {
        // Seat
        addBox(0f, 0f, 0f, 1.2f, 0.15f, 1.2f)
        // Backrest
        addBox(0f, 0.65f, -0.5f, 1.2f, 1.1f, 0.15f)
        // Legs
        addBox(-0.5f, -0.5f, 0.5f, 0.15f, 0.9f, 0.15f)
        addBox(0.5f, -0.5f, 0.5f, 0.15f, 0.9f, 0.15f)
        addBox(-0.5f, -0.5f, -0.5f, 0.15f, 0.9f, 0.15f)
        addBox(0.5f, -0.5f, -0.5f, 0.15f, 0.9f, 0.15f)
    }

    private fun buildChestMesh(): Mesh = buildCompoundMesh {
        // Lower Box
        addBox(0f, -0.2f, 0f, 1.4f, 0.8f, 1.0f)
        // Lid
        addBox(0f, 0.3f, 0f, 1.44f, 0.35f, 1.04f)
        // Lock
        addBox(0f, 0.05f, 0.53f, 0.25f, 0.3f, 0.1f)
    }

    private fun buildSwordMesh(): Mesh = buildCompoundMesh {
        // Blade
        addBox(0f, 1.0f, 0f, 0.15f, 2.2f, 0.05f)
        // Crossguard
        addBox(0f, -0.1f, 0f, 0.8f, 0.12f, 0.2f)
        // Handle
        addCylinder(0f, -0.5f, 0f, 0.12f, 0.7f)
        // Pommel
        addSphere(0f, -0.9f, 0f, 0.25f)
    }

    private fun buildRobotMesh(): Mesh = buildCompoundMesh {
        // Torso
        addBox(0f, 0.5f, 0f, 1.2f, 1.4f, 0.8f)
        // Head
        addBox(0f, 1.6f, 0f, 0.7f, 0.6f, 0.6f)
        // Eyes
        addBox(-0.18f, 1.65f, 0.32f, 0.15f, 0.15f, 0.08f)
        addBox(0.18f, 1.65f, 0.32f, 0.15f, 0.15f, 0.08f)
        // Arms
        addBox(-0.85f, 0.5f, 0f, 0.35f, 1.2f, 0.35f)
        addBox(0.85f, 0.5f, 0f, 0.35f, 1.2f, 0.35f)
        // Legs
        addBox(-0.35f, -0.6f, 0f, 0.4f, 1.2f, 0.4f)
        addBox(0.35f, -0.6f, 0f, 0.4f, 1.2f, 0.4f)
    }

    private class MeshBuilder {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val indices = ArrayList<Short>()

        fun addBox(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
            val base = (positions.size / 3).toShort()
            val p = floatArrayOf(
                -0.5f,-0.5f, 0.5f,  0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
                -0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,  0.5f, 0.5f,-0.5f,  0.5f,-0.5f,-0.5f,
                -0.5f, 0.5f,-0.5f, -0.5f, 0.5f, 0.5f,  0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f,
                -0.5f,-0.5f,-0.5f,  0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f,
                0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,  0.5f, 0.5f, 0.5f,  0.5f,-0.5f, 0.5f,
                -0.5f,-0.5f,-0.5f, -0.5f,-0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f,-0.5f
            )
            val n = floatArrayOf(
                0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f,
                0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f,
                0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
                0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f,
                1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f,
                -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f
            )
            for (i in p.indices step 3) {
                positions.add(p[i] * sx + x)
                positions.add(p[i + 1] * sy + y)
                positions.add(p[i + 2] * sz + z)
                normals.add(n[i]); normals.add(n[i + 1]); normals.add(n[i + 2])
            }
            for (face in 0 until 6) {
                val f = face * 4
                indices.add((base + f).toShort())
                indices.add((base + f + 1).toShort())
                indices.add((base + f + 2).toShort())
                indices.add((base + f).toShort())
                indices.add((base + f + 2).toShort())
                indices.add((base + f + 3).toShort())
            }
        }

        fun addCone(x: Float, y: Float, z: Float, radius: Float, height: Float, segments: Int = 12) {
            val apexIdx = (positions.size / 3).toShort()
            positions.add(x); positions.add(y + height * 0.5f); positions.add(z)
            normals.add(0f); normals.add(1f); normals.add(0f)

            for (i in 0..segments) {
                val angle = 2 * PI * i / segments
                val cx = (cos(angle) * radius * 0.5).toFloat()
                val cz = (sin(angle) * radius * 0.5).toFloat()
                positions.add(x + cx); positions.add(y - height * 0.5f); positions.add(z + cz)
                normals.add(cx); normals.add(0.5f); normals.add(cz)
            }
            for (i in 0 until segments) {
                indices.add(apexIdx)
                indices.add((apexIdx + i + 1).toShort())
                indices.add((apexIdx + i + 2).toShort())
            }
        }

        fun addCylinder(x: Float, y: Float, z: Float, radius: Float, height: Float, segments: Int = 12) {
            val base = (positions.size / 3).toShort()
            for (i in 0..segments) {
                val angle = 2 * PI * i / segments
                val cx = (cos(angle) * radius * 0.5).toFloat()
                val cz = (sin(angle) * radius * 0.5).toFloat()
                positions.add(x + cx); positions.add(y + height * 0.5f); positions.add(z + cz)
                normals.add(cx); normals.add(0f); normals.add(cz)
                positions.add(x + cx); positions.add(y - height * 0.5f); positions.add(z + cz)
                normals.add(cx); normals.add(0f); normals.add(cz)
            }
            for (i in 0 until segments) {
                val top1 = (base + i * 2).toShort(); val bot1 = (base + i * 2 + 1).toShort()
                val top2 = (base + i * 2 + 2).toShort(); val bot2 = (base + i * 2 + 3).toShort()
                indices.add(top1); indices.add(bot1); indices.add(top2)
                indices.add(bot1); indices.add(bot2); indices.add(top2)
            }
        }

        fun addSphere(x: Float, y: Float, z: Float, radius: Float, latBands: Int = 8, lonBands: Int = 8) {
            val base = (positions.size / 3).toShort()
            for (lat in 0..latBands) {
                val theta = lat * PI / latBands
                val sinTheta = sin(theta); val cosTheta = cos(theta)
                for (lon in 0..lonBands) {
                    val phi = lon * 2 * PI / lonBands
                    val sinPhi = sin(phi); val cosPhi = cos(phi)
                    val px = (cosPhi * sinTheta).toFloat()
                    val py = cosTheta.toFloat()
                    val pz = (sinPhi * sinTheta).toFloat()
                    positions.add(x + px * radius * 0.5f); positions.add(y + py * radius * 0.5f); positions.add(z + pz * radius * 0.5f)
                    normals.add(px); normals.add(py); normals.add(pz)
                }
            }
            for (lat in 0 until latBands) {
                for (lon in 0 until lonBands) {
                    val first = (base + lat * (lonBands + 1) + lon).toShort()
                    val second = (first + lonBands + 1).toShort()
                    indices.add(first); indices.add(second); indices.add((first + 1).toShort())
                    indices.add(second); indices.add((second + 1).toShort()); indices.add((first + 1).toShort())
                }
            }
        }

        fun addPyramid(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
            val base = (positions.size / 3).toShort()
            positions.add(x); positions.add(y + sy * 0.5f); positions.add(z)
            normals.add(0f); normals.add(1f); normals.add(0f)

            val p1 = floatArrayOf(x - sx * 0.5f, y - sy * 0.5f, z + sz * 0.5f)
            val p2 = floatArrayOf(x + sx * 0.5f, y - sy * 0.5f, z + sz * 0.5f)
            val p3 = floatArrayOf(x + sx * 0.5f, y - sy * 0.5f, z - sz * 0.5f)
            val p4 = floatArrayOf(x - sx * 0.5f, y - sy * 0.5f, z - sz * 0.5f)

            val pts = listOf(p1, p2, p3, p4, p1)
            for (p in pts) {
                positions.add(p[0]); positions.add(p[1]); positions.add(p[2])
                normals.add(0f); normals.add(0.5f); normals.add(0.5f)
            }
            for (i in 0 until 4) {
                indices.add(base)
                indices.add((base + i + 1).toShort())
                indices.add((base + i + 2).toShort())
            }
        }

        fun toMesh(): Mesh = Mesh(positions.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
    }
}