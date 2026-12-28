package com.example.engine

import android.opengl.GLES20
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Static 3D prop unit meshes for procedural hardware instancing (GLES 3.0 glDrawArraysInstanced):
 *  - PINE_TREE: tapered trunk + 3 tiered hexagonal needle cones
 *  - BOULDER: faceted rocky polyhedron
 *  - URBAN_BUILDING: tower + roof lip (windows driven by procedural urban PBR albedo)
 *  - STAKE: tapered marker pole + emissive reflector cap
 *  - GRASS_TUFT: crossed angled 3D grass blades lining trail edges with subtle wind sway
 *
 * Per-vertex layout (9 floats): pos(3), normal(3), uv(2), partMask(1)
 * Per-instance layout (8 floats): posX, posY, posZ, scaleXZ, yawRad, scaleY, tint, flag
 */
class PropMeshLibrary {

    class UnitMesh(val vboId: Int, val vertexCount: Int) {
        fun release() {
            if (vboId != 0) GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
        }
    }

    var treeMesh: UnitMesh? = null; private set
    var boulderMesh: UnitMesh? = null; private set
    var buildingMesh: UnitMesh? = null; private set
    var stakeMesh: UnitMesh? = null; private set
    var grassMesh: UnitMesh? = null; private set

    private var instanceVbo = 0
    private val maxInstances = 1024
    val instanceStrideFloats = 8
    private val instanceArray = FloatArray(maxInstances * instanceStrideFloats)
    private val instanceBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(instanceArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var instanceCount = 0

    fun initialize() {
        release()
        treeMesh = upload(buildPineTree())
        boulderMesh = upload(buildBoulder())
        buildingMesh = upload(buildBuilding())
        stakeMesh = upload(buildStake())
        grassMesh = upload(buildGrassTuft())

        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        instanceVbo = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, instanceVbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, instanceArray.size * 4, null, GLES20.GL_DYNAMIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun release() {
        treeMesh?.release(); treeMesh = null
        boulderMesh?.release(); boulderMesh = null
        buildingMesh?.release(); buildingMesh = null
        stakeMesh?.release(); stakeMesh = null
        grassMesh?.release(); grassMesh = null
        if (instanceVbo != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(instanceVbo), 0)
            instanceVbo = 0
        }
    }

    fun beginBatch() {
        instanceCount = 0
    }

    fun pushInstance(
        x: Float, y: Float, z: Float,
        scaleXZ: Float, yawRad: Float, scaleY: Float,
        tint: Float, flag: Float = 0f
    ) {
        if (instanceCount >= maxInstances) return
        val o = instanceCount * instanceStrideFloats
        instanceArray[o] = x
        instanceArray[o + 1] = y
        instanceArray[o + 2] = z
        instanceArray[o + 3] = scaleXZ
        instanceArray[o + 4] = yawRad
        instanceArray[o + 5] = scaleY
        instanceArray[o + 6] = tint
        instanceArray[o + 7] = flag
        instanceCount++
    }

    fun drawInstancedEs3(mesh: UnitMesh?) {
        if (mesh == null || instanceCount == 0 || instanceVbo == 0) return

        // Upload active instance buffer slice
        instanceBuffer.position(0)
        instanceBuffer.put(instanceArray, 0, instanceCount * instanceStrideFloats)
        instanceBuffer.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, instanceCount * instanceStrideFloats * 4, instanceBuffer)

        // Vertex attributes (locations 0..3)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, mesh.vboId)
        val vStride = 9 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, vStride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, vStride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, vStride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, vStride, 8 * 4)

        // Instance attributes (locations 4..5)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo)
        val iStride = instanceStrideFloats * 4
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, iStride, 0)
        GLES30.glVertexAttribDivisor(4, 1)

        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 4, GLES30.GL_FLOAT, false, iStride, 4 * 4)
        GLES30.glVertexAttribDivisor(5, 1)

        GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLES, 0, mesh.vertexCount, instanceCount)

        GLES30.glVertexAttribDivisor(4, 0)
        GLES30.glVertexAttribDivisor(5, 0)
        for (loc in 0..5) GLES30.glDisableVertexAttribArray(loc)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun buildPineTree(): FloatArray {
        val mb = PBuf()
        // Tapered bark trunk (part 0)
        mb.addCone(0f, 0f, 0.14f, 0.08f, 0.44f, 6, partMask = 0f)
        // 3 lush layered needle whorls (part 1)
        mb.addCone(0f, 0.24f, 0.62f, 0.08f, 0.42f, 7, partMask = 1f)
        mb.addCone(0f, 0.48f, 0.46f, 0.05f, 0.36f, 7, partMask = 1f)
        mb.addCone(0f, 0.70f, 0.31f, 0.01f, 0.32f, 7, partMask = 1f)
        return mb.toArray()
    }

    private fun buildBoulder(): FloatArray {
        val mb = PBuf()
        // Sculpted low-poly faceted rock mound
        val sides = 7
        val rMid = 0.56f
        val rTop = 0.32f
        val hMid = 0.46f
        val hTop = 0.88f
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
            val j0 = 0.85f + 0.24f * sin(i * 2.1f)
            val j1 = 0.85f + 0.24f * sin((i + 1) * 2.1f)
            val p00 = floatArrayOf(cos(a0) * rMid * j0, 0f, sin(a0) * rMid * j0)
            val p10 = floatArrayOf(cos(a1) * rMid * j1, 0f, sin(a1) * rMid * j1)
            val p11 = floatArrayOf(cos(a1) * rTop * j1, hMid, sin(a1) * rTop * j1)
            val p01 = floatArrayOf(cos(a0) * rTop * j0, hMid, sin(a0) * rTop * j0)
            mb.addFlatQuad(p00, p10, p11, p01, 0f)
            val top = floatArrayOf(0.04f, hTop, -0.02f)
            mb.addFlatTri(p01, p11, top, 0f)
        }
        return mb.toArray()
    }

    private fun buildBuilding(): FloatArray {
        val mb = PBuf()
        // Main architectural block (part 0 = stucco + lit windows)
        mb.addBox(0f, 0f, 0f, 1.0f, 0.96f, 1.0f, partMask = 0f, uvScale = 1f)
        // Stepped parapet / roof cap (part 1)
        mb.addBox(0f, 0.96f, 0f, 1.06f, 0.06f, 1.06f, partMask = 1f, uvScale = 1f)
        return mb.toArray()
    }

    private fun buildStake(): FloatArray {
        val mb = PBuf()
        // Pole body (part 0)
        mb.addBox(0f, 0f, 0f, 1.0f, 0.78f, 1.0f, partMask = 0f, uvScale = 1f)
        // High-vis reflector top cap (part 1 -> emissive when flag >= 2)
        mb.addBox(0f, 0.78f, 0f, 1.18f, 0.24f, 1.18f, partMask = 1f, uvScale = 1f)
        return mb.toArray()
    }

    private fun buildGrassTuft(): FloatArray {
        val mb = PBuf()
        // 3 crossed tapered blades with gentle outward lean
        for (i in 0 until 3) {
            val a = i * (PI.toFloat() / 3f)
            val dx = cos(a) * 0.38f
            val dz = sin(a) * 0.38f
            val nx = -sin(a)
            val nz = cos(a)
            mb.addTriRaw(
                -dx, 0f, -dz, nx, 0.45f, nz, 0f, 0f, 1f,
                 dx, 0f,  dz, nx, 0.45f, nz, 1f, 0f, 1f,
                dx * 0.22f, 1.0f, dz * 0.22f, nx, 0.65f, nz, 0.5f, 1f, 1f
            )
            mb.addTriRaw(
                 dx, 0f,  dz, -nx, 0.45f, -nz, 0f, 0f, 1f,
                -dx, 0f, -dz, -nx, 0.45f, -nz, 1f, 0f, 1f,
                -dx * 0.18f, 0.92f, -dz * 0.18f, -nx, 0.65f, -nz, 0.5f, 1f, 1f
            )
        }
        return mb.toArray()
    }

    private fun upload(data: FloatArray): UnitMesh {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        val buf = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data).position(0)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return UnitMesh(ids[0], data.size / 9)
    }

    private class PBuf {
        private var data = FloatArray(9 * 128)
        private var count = 0

        private fun ensure(extra: Int) {
            if (count + extra > data.size) {
                var cap = data.size * 2
                while (cap < count + extra) cap *= 2
                data = data.copyOf(cap)
            }
        }

        fun addTriRaw(
            x0: Float, y0: Float, z0: Float, nx0: Float, ny0: Float, nz0: Float, u0: Float, v0: Float, pm0: Float,
            x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float, u1: Float, v1: Float, pm1: Float,
            x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float, u2: Float, v2: Float, pm2: Float
        ) {
            ensure(27)
            data[count++] = x0; data[count++] = y0; data[count++] = z0; data[count++] = nx0; data[count++] = ny0; data[count++] = nz0; data[count++] = u0; data[count++] = v0; data[count++] = pm0
            data[count++] = x1; data[count++] = y1; data[count++] = z1; data[count++] = nx1; data[count++] = ny1; data[count++] = nz1; data[count++] = u1; data[count++] = v1; data[count++] = pm1
            data[count++] = x2; data[count++] = y2; data[count++] = z2; data[count++] = nx2; data[count++] = ny2; data[count++] = nz2; data[count++] = u2; data[count++] = v2; data[count++] = pm2
        }

        fun addFlatTri(a: FloatArray, b: FloatArray, c: FloatArray, partMask: Float) {
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= l; ny /= l; nz /= l
            addTriRaw(
                a[0], a[1], a[2], nx, ny, nz, 0f, 0f, partMask,
                b[0], b[1], b[2], nx, ny, nz, 1f, 0f, partMask,
                c[0], c[1], c[2], nx, ny, nz, 0.5f, 1f, partMask
            )
        }

        fun addFlatQuad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, partMask: Float) {
            addFlatTri(a, b, c, partMask)
            addFlatTri(a, c, d, partMask)
        }

        fun addCone(cx: Float, by: Float, rBot: Float, rTop: Float, h: Float, sides: Int, partMask: Float) {
            val ty = by + h
            for (i in 0 until sides) {
                val a0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val a1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val p00 = floatArrayOf(cx + cos(a0) * rBot, by, sin(a0) * rBot)
                val p10 = floatArrayOf(cx + cos(a1) * rBot, by, sin(a1) * rBot)
                val p11 = floatArrayOf(cx + cos(a1) * rTop, ty, sin(a1) * rTop)
                val p01 = floatArrayOf(cx + cos(a0) * rTop, ty, sin(a0) * rTop)
                addFlatQuad(p00, p10, p11, p01, partMask)
            }
        }

        fun addBox(cx: Float, by: Float, cz: Float, sx: Float, sy: Float, sz: Float, partMask: Float, uvScale: Float) {
            val hx = sx * 0.5f; val hz = sz * 0.5f; val ty = by + sy
            val u = uvScale
            // Front
            addTriRaw(cx - hx, by, cz - hz, 0f, 0f, -1f, 0f, 0f, partMask, cx + hx, by, cz - hz, 0f, 0f, -1f, u, 0f, partMask, cx + hx, ty, cz - hz, 0f, 0f, -1f, u, u, partMask)
            addTriRaw(cx - hx, by, cz - hz, 0f, 0f, -1f, 0f, 0f, partMask, cx + hx, ty, cz - hz, 0f, 0f, -1f, u, u, partMask, cx - hx, ty, cz - hz, 0f, 0f, -1f, 0f, u, partMask)
            // Back
            addTriRaw(cx + hx, by, cz + hz, 0f, 0f, 1f, 0f, 0f, partMask, cx - hx, by, cz + hz, 0f, 0f, 1f, u, 0f, partMask, cx - hx, ty, cz + hz, 0f, 0f, 1f, u, u, partMask)
            addTriRaw(cx + hx, by, cz + hz, 0f, 0f, 1f, 0f, 0f, partMask, cx - hx, ty, cz + hz, 0f, 0f, 1f, u, u, partMask, cx + hx, ty, cz + hz, 0f, 0f, 1f, 0f, u, partMask)
            // Left
            addTriRaw(cx - hx, by, cz + hz, -1f, 0f, 0f, 0f, 0f, partMask, cx - hx, by, cz - hz, -1f, 0f, 0f, u, 0f, partMask, cx - hx, ty, cz - hz, -1f, 0f, 0f, u, u, partMask)
            addTriRaw(cx - hx, by, cz + hz, -1f, 0f, 0f, 0f, 0f, partMask, cx - hx, ty, cz - hz, -1f, 0f, 0f, u, u, partMask, cx - hx, ty, cz + hz, -1f, 0f, 0f, 0f, u, partMask)
            // Right
            addTriRaw(cx + hx, by, cz - hz, 1f, 0f, 0f, 0f, 0f, partMask, cx + hx, by, cz + hz, 1f, 0f, 0f, u, 0f, partMask, cx + hx, ty, cz + hz, 1f, 0f, 0f, u, u, partMask)
            addTriRaw(cx + hx, by, cz - hz, 1f, 0f, 0f, 0f, 0f, partMask, cx + hx, ty, cz + hz, 1f, 0f, 0f, u, u, partMask, cx + hx, ty, cz - hz, 1f, 0f, 0f, 0f, u, partMask)
            // Top
            addTriRaw(cx - hx, ty, cz - hz, 0f, 1f, 0f, 0f, 0f, 1f, cx + hx, ty, cz - hz, 0f, 1f, 0f, u, 0f, 1f, cx + hx, ty, cz + hz, 0f, 1f, 0f, u, u, 1f)
            addTriRaw(cx - hx, ty, cz - hz, 0f, 1f, 0f, 0f, 0f, 1f, cx + hx, ty, cz + hz, 0f, 1f, 0f, u, u, 1f, cx - hx, ty, cz + hz, 0f, 1f, 0f, 0f, u, 1f)
        }

        fun toArray(): FloatArray = data.copyOf(count)
    }
}
