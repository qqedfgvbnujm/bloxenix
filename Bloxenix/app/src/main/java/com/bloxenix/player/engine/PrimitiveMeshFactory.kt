package com.bloxenix.player.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
import kotlin.math.sqrt

class Mesh(val positions: FloatArray, val normals: FloatArray, val indices: ShortArray) {
    init {
        require(positions.isNotEmpty() && positions.size % 3 == 0) {
            "Mesh positions must contain complete XYZ vertices"
        }
        val vertexCount = positions.size / 3
        require(vertexCount <= 65536) {
            "Mesh exceeds the 16-bit index limit (65,536 vertices)"
        }
        require(normals.size == positions.size) {
            "Mesh normals must match the vertex position count"
        }
        require(indices.isNotEmpty() && indices.size % 3 == 0) {
            "Mesh indices must contain complete triangles"
        }
        require(positions.all { it.isFinite() } && normals.all { it.isFinite() }) {
            "Mesh contains non-finite vertex data"
        }
        require(indices.all { (it.toInt() and 0xFFFF) < vertexCount }) {
            "Mesh index references a vertex outside the mesh"
        }
    }
  }

object PrimitiveMeshFactory {

    private val cache = HashMap<String, Mesh>()

    fun getMesh(shape: String, modelUrl: String? = null): Mesh = cache.getOrPut(modelUrl ?: shape) {
        if (!modelUrl.isNullOrBlank()) {
            Model3DLoader.loadObj(modelUrl)
        } else if (Model3DLoader.getPresetModelNames().contains(shape)) {
            Model3DLoader.getPresetMesh(shape)
        } else {
            when (shape) {
                "Sphere" -> buildSphere()
                "Cylinder" -> buildCylinder()
                "Cone" -> buildCone()
                "Wedge" -> buildWedge()
                "Plane" -> buildPlane()
                "Pyramid4" -> buildPyramid(4)
                "Pyramid3" -> buildPyramid(3)
                "Humanoid" -> buildHumanoid()
                "PartHead" -> buildRoundedBoxPart(0f, 0f, 0f, 1f, 1f, 1f, 0.08f)
                "PartTorso" -> buildRoundedBoxPart(0f, 0f, 0f, 1f, 1f, 1f, 0.08f)
                "PartLimb" -> buildRoundedBoxPart(0f, -0.5f, 0f, 1f, 1f, 1f, 0.08f) // Pivot at top
                else -> buildCube()
            }
        }
    }

    private fun buildRoundedBoxPart(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float = 0.06f, res: Int = 4): Mesh {
        val W = sx / 2f
        val H = sy / 2f
        val D = sz / 2f

        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val indices = ArrayList<Short>()

        fun addFace(getCoord: (Float, Float) -> Triple<Float, Float, Float>) {
            val base = (positions.size / 3).toShort()
            val gridVertices = Array(res + 1) { Array(res + 1) { FloatArray(3) } }
            val gridNormals = Array(res + 1) { Array(res + 1) { FloatArray(3) } }

            for (i in 0..res) {
                val u = -1f + 2f * i / res
                for (j in 0..res) {
                    val v = -1f + 2f * j / res
                    val (rawX, rawY, rawZ) = getCoord(u, v)
                    val (pos, norm) = projectRoundedBox(rawX, rawY, rawZ, W, H, D, r, ox, oy, oz)
                    gridVertices[i][j] = pos
                    gridNormals[i][j] = norm
                }
            }

            for (i in 0..res) {
                for (j in 0..res) {
                    positions.add(gridVertices[i][j][0])
                    positions.add(gridVertices[i][j][1])
                    positions.add(gridVertices[i][j][2])
                    normals.add(gridNormals[i][j][0])
                    normals.add(gridNormals[i][j][1])
                    normals.add(gridNormals[i][j][2])
                }
            }

            for (i in 0 until res) {
                for (j in 0 until res) {
                    val r0 = (i * (res + 1) + j).toShort()
                    val r1 = ((i + 1) * (res + 1) + j).toShort()
                    val r2 = ((i + 1) * (res + 1) + (j + 1)).toShort()
                    val r3 = (i * (res + 1) + (j + 1)).toShort()

                    indices.add((base + r0).toShort())
                    indices.add((base + r1).toShort())
                    indices.add((base + r2).toShort())

                    indices.add((base + r0).toShort())
                    indices.add((base + r2).toShort())
                    indices.add((base + r3).toShort())
                }
            }
        }

        // 1. Front (+Z)
        addFace { u, v -> Triple(u * W, v * H, D) }
        // 2. Back (-Z)
        addFace { u, v -> Triple(-u * W, v * H, -D) }
        // 3. Top (+Y)
        addFace { u, v -> Triple(u * W, H, -v * D) }
        // 4. Bottom (-Y)
        addFace { u, v -> Triple(u * W, -H, v * D) }
        // 5. Right (+X)
        addFace { u, v -> Triple(W, v * H, -u * D) }
        // 6. Left (-X)
        addFace { u, v -> Triple(-W, v * H, u * D) }

        return Mesh(positions.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
    }

    private fun projectRoundedBox(px: Float, py: Float, pz: Float, W: Float, H: Float, D: Float, r: Float, ox: Float, oy: Float, oz: Float): Pair<FloatArray, FloatArray> {
        val cx = px.coerceIn(-W + r, W - r)
        val cy = py.coerceIn(-H + r, H - r)
        val cz = pz.coerceIn(-D + r, D - r)
        val dx = px - cx
        val dy = py - cy
        val dz = pz - cz
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        val rx: Float
        val ry: Float
        val rz: Float
        val nx: Float
        val ny: Float
        val nz: Float
        if (dist > 0.00001f) {
            nx = dx / dist
            ny = dy / dist
            nz = dz / dist
            rx = cx + nx * r
            ry = cy + ny * r
            rz = cz + nz * r
        } else {
            nx = if (px > 0) 1f else if (px < 0) -1f else 0f
            ny = if (py > 0) 1f else if (py < 0) -1f else 0f
            nz = if (pz > 0) 1f else if (pz < 0) -1f else 0f
            rx = px
            ry = py
            rz = pz
        }
        return floatArrayOf(rx + ox, ry + oy, rz + oz) to floatArrayOf(nx, ny, nz)
    }

    private fun buildBoxPart(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float): Mesh {
        val p = floatArrayOf(
            -0.5f*sx+ox,-0.5f*sy+oy, 0.5f*sz+oz,  0.5f*sx+ox,-0.5f*sy+oy, 0.5f*sz+oz,  0.5f*sx+ox, 0.5f*sy+oy, 0.5f*sz+oz, -0.5f*sx+ox, 0.5f*sy+oy, 0.5f*sz+oz,
            -0.5f*sx+ox,-0.5f*sy+oy,-0.5f*sz+oz, -0.5f*sx+ox, 0.5f*sy+oy,-0.5f*sz+oz,  0.5f*sx+ox, 0.5f*sy+oy,-0.5f*sz+oz,  0.5f*sx+ox,-0.5f*sy+oy,-0.5f*sz+oz,
            -0.5f*sx+ox, 0.5f*sy+oy,-0.5f*sz+oz, -0.5f*sx+ox, 0.5f*sy+oy, 0.5f*sz+oz,  0.5f*sx+ox, 0.5f*sy+oy, 0.5f*sz+oz,  0.5f*sx+ox, 0.5f*sy+oy,-0.5f*sz+oz,
            -0.5f*sx+ox,-0.5f*sy+oy,-0.5f*sz+oz,  0.5f*sx+ox,-0.5f*sy+oy,-0.5f*sz+oz,  0.5f*sx+ox,-0.5f*sy+oy, 0.5f*sz+oz, -0.5f*sx+ox,-0.5f*sy+oy, 0.5f*sz+oz,
            0.5f*sx+ox,-0.5f*sy+oy,-0.5f*sz+oz,  0.5f*sx+ox, 0.5f*sy+oy,-0.5f*sz+oz,  0.5f*sx+ox, 0.5f*sy+oy, 0.5f*sz+oz,  0.5f*sx+ox,-0.5f*sy+oy, 0.5f*sz+oz,
            -0.5f*sx+ox,-0.5f*sy+oy,-0.5f*sz+oz, -0.5f*sx+ox,-0.5f*sy+oy, 0.5f*sz+oz, -0.5f*sx+ox, 0.5f*sy+oy, 0.5f*sz+oz, -0.5f*sx+ox, 0.5f*sy+oy,-0.5f*sz+oz
        )
        val n = floatArrayOf(
            0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f,
            0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f,
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
            0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f,
            1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f,
            -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f
        )
        val idx = ShortArray(36)
        for (face in 0 until 6) {
            val base = face * 4
            val o = face * 6
            idx[o] = base.toShort(); idx[o+1] = (base+1).toShort(); idx[o+2] = (base+2).toShort()
            idx[o+3] = base.toShort(); idx[o+4] = (base+2).toShort(); idx[o+5] = (base+3).toShort()
        }
        return Mesh(p, n, idx)
    }

    private fun buildHumanoid(): Mesh {
        val allPos = mutableListOf<Float>()
        val allNorm = mutableListOf<Float>()
        val allIdx = mutableListOf<Short>()

        fun addBox(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
            val base = (allPos.size / 3).toShort()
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
            for (i in 0 until p.size step 3) {
                allPos.add(p[i] * sx + x)
                allPos.add(p[i+1] * sy + y)
                allPos.add(p[i+2] * sz + z)
                allNorm.add(n[i]); allNorm.add(n[i+1]); allNorm.add(n[i+2])
            }
            for (face in 0 until 6) {
                val f = face * 4
                allIdx.add((base + f).toShort())
                allIdx.add((base + f + 1).toShort())
                allIdx.add((base + f + 2).toShort())
                allIdx.add((base + f).toShort())
                allIdx.add((base + f + 2).toShort())
                allIdx.add((base + f + 3).toShort())
            }
        }

        addBox(0f, 0f, 0f, 1f, 1.2f, 0.5f) // Torso
        addBox(0f, 0.85f, 0f, 0.5f, 0.5f, 0.5f) // Head
        addBox(-0.75f, 0f, 0f, 0.4f, 1.2f, 0.4f) // Left Arm
        addBox(0.75f, 0f, 0f, 0.4f, 1.2f, 0.4f) // Right Arm
        addBox(-0.25f, -1.2f, 0f, 0.45f, 1.2f, 0.45f) // Left Leg
        addBox(0.25f, -1.2f, 0f, 0.45f, 1.2f, 0.45f) // Right Leg

        return Mesh(allPos.toFloatArray(), allNorm.toFloatArray(), allIdx.toShortArray())
    }

    private fun buildCube(): Mesh {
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
        val idx = ShortArray(36)
        for (face in 0 until 6) {
            val base = face * 4
            val o = face * 6
            idx[o] = base.toShort(); idx[o+1] = (base+1).toShort(); idx[o+2] = (base+2).toShort()
            idx[o+3] = base.toShort(); idx[o+4] = (base+2).toShort(); idx[o+5] = (base+3).toShort()
        }
        return Mesh(p, n, idx)
    }

    private fun buildSphere(latBands: Int = 16, lonBands: Int = 16): Mesh {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        for (lat in 0..latBands) {
            val theta = lat * PI / latBands
            val sinTheta = sin(theta); val cosTheta = cos(theta)
            for (lon in 0..lonBands) {
                val phi = lon * 2 * PI / lonBands
                val sinPhi = sin(phi); val cosPhi = cos(phi)
                val x = (cosPhi * sinTheta).toFloat()
                val y = cosTheta.toFloat()
                val z = (sinPhi * sinTheta).toFloat()
                positions.add(x * 0.5f); positions.add(y * 0.5f); positions.add(z * 0.5f)
                normals.add(x); normals.add(y); normals.add(z)
            }
        }
        val indices = ArrayList<Short>()
        for (lat in 0 until latBands) {
            for (lon in 0 until lonBands) {
                val first = (lat * (lonBands + 1) + lon)
                val second = first + lonBands + 1
                // Counter-clockwise from outside: outward winding for GL_BACK culling.
                indices.add(first.toShort()); indices.add((first + 1).toShort()); indices.add(second.toShort())
                indices.add(second.toShort()); indices.add((first + 1).toShort()); indices.add((second + 1).toShort())
            }
        }
        return Mesh(positions.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
    }

    private fun buildCylinder(segments: Int = 20): Mesh {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val indices = ArrayList<Short>()

        for (i in 0..segments) {
            val angle = 2 * PI * i / segments
            val x = cos(angle).toFloat(); val z = sin(angle).toFloat()
            positions.add(x * 0.5f); positions.add(0.5f); positions.add(z * 0.5f)
            normals.add(x); normals.add(0f); normals.add(z)
            positions.add(x * 0.5f); positions.add(-0.5f); positions.add(z * 0.5f)
            normals.add(x); normals.add(0f); normals.add(z)
        }
        for (i in 0 until segments) {
            val top1 = (i * 2).toShort(); val bot1 = (i * 2 + 1).toShort()
            val top2 = (i * 2 + 2).toShort(); val bot2 = (i * 2 + 3).toShort()
            indices.add(top1); indices.add(top2); indices.add(bot1)
            indices.add(bot1); indices.add(top2); indices.add(bot2)
        }

        val topCenterIdx = (positions.size / 3).toShort()
        positions.add(0f); positions.add(0.5f); positions.add(0f)
        normals.add(0f); normals.add(1f); normals.add(0f)
        val bottomCenterIdx = (positions.size / 3).toShort()
        positions.add(0f); positions.add(-0.5f); positions.add(0f)
        normals.add(0f); normals.add(-1f); normals.add(0f)

        for (i in 0 until segments) {
            val angle1 = 2 * PI * i / segments
            val angle2 = 2 * PI * (i + 1) / segments
            val x1 = cos(angle1).toFloat(); val z1 = sin(angle1).toFloat()
            val x2 = cos(angle2).toFloat(); val z2 = sin(angle2).toFloat()

            val t1 = (positions.size / 3).toShort()
            positions.add(x1 * 0.5f); positions.add(0.5f); positions.add(z1 * 0.5f)
            normals.add(0f); normals.add(1f); normals.add(0f)
            val t2 = (positions.size / 3).toShort()
            positions.add(x2 * 0.5f); positions.add(0.5f); positions.add(z2 * 0.5f)
            normals.add(0f); normals.add(1f); normals.add(0f)
            indices.add(topCenterIdx); indices.add(t2); indices.add(t1)

            val b1 = (positions.size / 3).toShort()
            positions.add(x1 * 0.5f); positions.add(-0.5f); positions.add(z1 * 0.5f)
            normals.add(0f); normals.add(-1f); normals.add(0f)
            val b2 = (positions.size / 3).toShort()
            positions.add(x2 * 0.5f); positions.add(-0.5f); positions.add(z2 * 0.5f)
            normals.add(0f); normals.add(-1f); normals.add(0f)
            indices.add(bottomCenterIdx); indices.add(b1); indices.add(b2)
        }

        return Mesh(positions.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
    }

    private fun buildCone(segments: Int = 20): Mesh {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val indices = ArrayList<Short>()

        val apexIdx = 0.toShort()
        positions.add(0f); positions.add(0.5f); positions.add(0f)
        normals.add(0f); normals.add(1f); normals.add(0f)

        for (i in 0..segments) {
            val angle = 2 * PI * i / segments
            val x = cos(angle).toFloat(); val z = sin(angle).toFloat()
            positions.add(x * 0.5f); positions.add(-0.5f); positions.add(z * 0.5f)
            normals.add(x); normals.add(0.5f); normals.add(z)
        }
        for (i in 0 until segments) {
            indices.add(apexIdx); indices.add((i + 2).toShort()); indices.add((i + 1).toShort())
        }

        val bottomCenterIdx = (positions.size / 3).toShort()
        positions.add(0f); positions.add(-0.5f); positions.add(0f)
        normals.add(0f); normals.add(-1f); normals.add(0f)
        for (i in 0 until segments) {
            val angle1 = 2 * PI * i / segments
            val angle2 = 2 * PI * (i + 1) / segments
            val x1 = cos(angle1).toFloat(); val z1 = sin(angle1).toFloat()
            val x2 = cos(angle2).toFloat(); val z2 = sin(angle2).toFloat()
            val b1 = (positions.size / 3).toShort()
            positions.add(x1 * 0.5f); positions.add(-0.5f); positions.add(z1 * 0.5f)
            normals.add(0f); normals.add(-1f); normals.add(0f)
            val b2 = (positions.size / 3).toShort()
            positions.add(x2 * 0.5f); positions.add(-0.5f); positions.add(z2 * 0.5f)
            normals.add(0f); normals.add(-1f); normals.add(0f)
            indices.add(bottomCenterIdx); indices.add(b1); indices.add(b2)
        }

        return Mesh(positions.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
    }

    private fun buildWedge(): Mesh {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val indices = ArrayList<Short>()

        fun addFace(vertices: List<FloatArray>, nx: Float, ny: Float, nz: Float) {
            val base = (positions.size / 3).toShort()
            vertices.forEach { vertex ->
                positions.add(vertex[0]); positions.add(vertex[1]); positions.add(vertex[2])
                normals.add(nx); normals.add(ny); normals.add(nz)
            }
            for (i in 1 until vertices.size - 1) {
                indices.add(base)
                indices.add((base.toInt() + i).toShort())
                indices.add((base.toInt() + i + 1).toShort())
            }
        }

        // Bottom (-Y), front (+Z), triangular sides (-X/+X), and sloped top.
        addFace(listOf(
            floatArrayOf(-0.5f,-0.5f, 0.5f), floatArrayOf(-0.5f,-0.5f,-0.5f),
            floatArrayOf( 0.5f,-0.5f,-0.5f), floatArrayOf( 0.5f,-0.5f, 0.5f)
        ), 0f, -1f, 0f)
        addFace(listOf(
            floatArrayOf(-0.5f,-0.5f,0.5f), floatArrayOf(0.5f,-0.5f,0.5f),
            floatArrayOf(0.5f,0.5f,0.5f), floatArrayOf(-0.5f,0.5f,0.5f)
        ), 0f, 0f, 1f)
        addFace(listOf(
            floatArrayOf(-0.5f,-0.5f,0.5f), floatArrayOf(-0.5f,0.5f,0.5f),
            floatArrayOf(-0.5f,-0.5f,-0.5f)
        ), -1f, 0f, 0f)
        addFace(listOf(
            floatArrayOf(0.5f,-0.5f,0.5f), floatArrayOf(0.5f,-0.5f,-0.5f),
            floatArrayOf(0.5f,0.5f,0.5f)
        ), 1f, 0f, 0f)
        val slope = (1f / sqrt(2f))
        addFace(listOf(
            floatArrayOf(-0.5f,0.5f,0.5f), floatArrayOf(0.5f,0.5f,0.5f),
            floatArrayOf(0.5f,-0.5f,-0.5f), floatArrayOf(-0.5f,-0.5f,-0.5f)
        ), 0f, slope, -slope)

        return Mesh(positions.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
    }

    private fun buildPlane(): Mesh {
        val p = floatArrayOf(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f)
        val n = floatArrayOf(0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f)
        val idx = shortArrayOf(0,1,2, 0,2,3)
        return Mesh(p, n, idx)
    }

    private fun buildPyramid(baseSides: Int): Mesh {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val indices = ArrayList<Short>()

        val apex = floatArrayOf(0f, 0.5f, 0f)
        for (i in 0 until baseSides) {
            val angle1 = 2 * PI * i / baseSides
            val angle2 = 2 * PI * (i + 1) / baseSides
            val x1 = (cos(angle1) * 0.5).toFloat(); val z1 = (sin(angle1) * 0.5).toFloat()
            val x2 = (cos(angle2) * 0.5).toFloat(); val z2 = (sin(angle2) * 0.5).toFloat()

            val base = (positions.size / 3).toShort()
            positions.add(apex[0]); positions.add(apex[1]); positions.add(apex[2])
            positions.add(x1); positions.add(-0.5f); positions.add(z1)
            positions.add(x2); positions.add(-0.5f); positions.add(z2)
            val e1x = x2 - apex[0]; val e1y = -0.5f - apex[1]; val e1z = z2 - apex[2]
            val e2x = x1 - apex[0]; val e2y = -0.5f - apex[1]; val e2z = z1 - apex[2]
            val nx = e1y * e2z - e1z * e2y
            val ny = e1z * e2x - e1x * e2z
            val nz = e1x * e2y - e1y * e2x
            val length = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.000001f)
            repeat(3) { normals.add(nx / length); normals.add(ny / length); normals.add(nz / length) }
            indices.add(base); indices.add((base + 2).toShort()); indices.add((base + 1).toShort())
        }

        val bottomCenterIdx = (positions.size / 3).toShort()
        positions.add(0f); positions.add(-0.5f); positions.add(0f)
        normals.add(0f); normals.add(-1f); normals.add(0f)
        for (i in 0 until baseSides) {
            val angle1 = 2 * PI * i / baseSides
            val angle2 = 2 * PI * (i + 1) / baseSides
            val x1 = (cos(angle1) * 0.5).toFloat(); val z1 = (sin(angle1) * 0.5).toFloat()
            val x2 = (cos(angle2) * 0.5).toFloat(); val z2 = (sin(angle2) * 0.5).toFloat()
            val b1 = (positions.size / 3).toShort()
            positions.add(x1); positions.add(-0.5f); positions.add(z1)
            normals.add(0f); normals.add(-1f); normals.add(0f)
            val b2 = (positions.size / 3).toShort()
            positions.add(x2); positions.add(-0.5f); positions.add(z2)
            normals.add(0f); normals.add(-1f); normals.add(0f)
            indices.add(bottomCenterIdx); indices.add(b1); indices.add(b2)
        }

        return Mesh(positions.toFloatArray(), normals.toFloatArray(), indices.toShortArray())
    }
}
