package com.example.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates tileable, mipmapped procedural PBR texture sets on the GPU:
 *  - Albedo (RGB)
 *  - Tangent-space normal map derived via Sobel gradient from the height field
 *  - Packed ORM texture: R = Roughness, G = Metallic, B = Ambient Occlusion
 */
class ProceduralPBRTextures {

    var terrainAlbedo = 0; private set
    var terrainNormal = 0; private set
    var terrainOrm = 0; private set

    var bikeAlbedo = 0; private set
    var bikeNormal = 0; private set
    var bikeOrm = 0; private set

    var urbanAlbedo = 0; private set
    var urbanNormal = 0; private set
    var urbanOrm = 0; private set

    fun initialize(isUrban: Boolean) {
        release()
        val size = 128
        buildTerrainSet(size, isUrban)
        buildBikeDetailSet(size)
        buildUrbanWallSet(size)
    }

    fun release() {
        val ids = intArrayOf(
            terrainAlbedo, terrainNormal, terrainOrm,
            bikeAlbedo, bikeNormal, bikeOrm,
            urbanAlbedo, urbanNormal, urbanOrm
        ).filter { it != 0 }.toIntArray()
        if (ids.isNotEmpty()) {
            GLES20.glDeleteTextures(ids.size, ids, 0)
        }
        terrainAlbedo = 0; terrainNormal = 0; terrainOrm = 0
        bikeAlbedo = 0; bikeNormal = 0; bikeOrm = 0
        urbanAlbedo = 0; urbanNormal = 0; urbanOrm = 0
    }

    private fun buildTerrainSet(size: Int, isUrban: Boolean) {
        val height = FloatArray(size * size)
        val albedoBytes = ByteArray(size * size * 4)
        val ormBytes = ByteArray(size * size * 4)

        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val i = y * size + x

                val h: Float
                val rough: Float
                val ao: Float
                val tint: Float

                if (isUrban) {
                    // Cobblestone / grooved asphalt blend
                    val rows = 8f
                    val cols = 4f
                    val rowIdx = floor(v * rows).toInt()
                    val shiftedU = (u * cols + if (rowIdx % 2 == 0) 0f else 0.5f)
                    val fu = shiftedU - floor(shiftedU)
                    val fv = (v * rows) - floor(v * rows)
                    val edgeU = minOf(fu, 1f - fu)
                    val edgeV = minOf(fv, 1f - fv)
                    val mortar = smoothStep(0.02f, 0.14f, minOf(edgeU * 1.4f, edgeV))
                    val grit = tileFbm(u * 12f, v * 12f, 3, 21)
                    h = mortar * (0.68f + grit * 0.25f) + 0.08f
                    rough = (0.58f - mortar * 0.18f + grit * 0.16f).coerceIn(0.22f, 0.92f)
                    ao = (0.52f + mortar * 0.48f).coerceIn(0.3f, 1f)
                    tint = (0.76f + mortar * 0.20f + (grit - 0.5f) * 0.18f).coerceIn(0.58f, 1.0f)
                } else {
                    // Multi-octave packed dirt, gravel pebbles, and longitudinal tire ruts
                    val macro = tileFbm(u * 4f, v * 4f, 4, 17)
                    val fine = tileFbm(u * 16f, v * 16f, 3, 53)
                    val pebbles = smoothStep(0.66f, 0.88f, tileFbm(u * 20f, v * 20f, 2, 91))
                    val rut = 0.5f + 0.5f * cos(u * 2f * PI.toFloat() * 3f + macro * 1.4f)
                    h = (macro * 0.42f + fine * 0.26f + pebbles * 0.24f + rut * 0.18f).coerceIn(0f, 1f)
                    rough = (0.84f - rut * 0.22f - pebbles * 0.08f + (fine - 0.5f) * 0.18f).coerceIn(0.38f, 0.96f)
                    ao = (0.66f + h * 0.34f).coerceIn(0.45f, 1f)
                    tint = (0.74f + h * 0.28f - (1f - rut) * 0.06f).coerceIn(0.55f, 1.0f)
                }

                height[i] = h
                val o = i * 4
                albedoBytes[o] = toByte(tint)
                albedoBytes[o + 1] = toByte(tint * 0.985f)
                albedoBytes[o + 2] = toByte(tint * 0.96f)
                albedoBytes[o + 3] = 255.toByte()

                ormBytes[o] = toByte(rough)
                ormBytes[o + 1] = 0 // dielectric terrain
                ormBytes[o + 2] = toByte(ao)
                ormBytes[o + 3] = 255.toByte()
            }
        }

        val normalBytes = buildSobelNormal(height, size, strength = if (isUrban) 3.4f else 2.8f)
        terrainAlbedo = uploadTexture(size, albedoBytes)
        terrainNormal = uploadTexture(size, normalBytes)
        terrainOrm = uploadTexture(size, ormBytes)
    }

    private fun buildBikeDetailSet(size: Int) {
        // Twill carbon weave / subtle brushed CNC grain / rubber tread micro-normal
        val height = FloatArray(size * size)
        val albedoBytes = ByteArray(size * size * 4)
        val ormBytes = ByteArray(size * size * 4)

        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val i = y * size + x

                val cellX = (x / 4)
                val cellY = (y / 4)
                val diag = (cellX + cellY) and 3
                val isWarp = diag < 2
                val fx = (x % 4) / 4f
                val fy = (y % 4) / 4f
                val fiber = if (isWarp) sin(fx * PI.toFloat()) else sin(fy * PI.toFloat())
                val micro = tileFbm(u * 12f, v * 12f, 2, 113)
                val h = (fiber * 0.72f + micro * 0.28f).coerceIn(0f, 1f)
                height[i] = h

                val shade = (0.86f + fiber * 0.14f).coerceIn(0.75f, 1.0f)
                val o = i * 4
                albedoBytes[o] = toByte(shade)
                albedoBytes[o + 1] = toByte(shade)
                albedoBytes[o + 2] = toByte(shade)
                albedoBytes[o + 3] = 255.toByte()

                ormBytes[o] = toByte((0.28f + (1f - fiber) * 0.22f).coerceIn(0.14f, 0.75f))
                ormBytes[o + 1] = toByte(0.15f)
                ormBytes[o + 2] = toByte((0.80f + fiber * 0.20f).coerceIn(0.65f, 1f))
                ormBytes[o + 3] = 255.toByte()
            }
        }

        val normalBytes = buildSobelNormal(height, size, strength = 1.6f)
        bikeAlbedo = uploadTexture(size, albedoBytes)
        bikeNormal = uploadTexture(size, normalBytes)
        bikeOrm = uploadTexture(size, ormBytes)
    }

    private fun buildUrbanWallSet(size: Int) {
        // Stucco + architectural panels + emissive lit windows encoded subtly in albedo luminance
        val height = FloatArray(size * size)
        val albedoBytes = ByteArray(size * size * 4)
        val ormBytes = ByteArray(size * size * 4)

        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val i = y * size + x

                val gx = (u * 4f) - floor(u * 4f)
                val gy = (v * 6f) - floor(v * 6f)
                val col = floor(u * 4f).toInt()
                val row = floor(v * 6f).toInt()
                val isWindow = gx in 0.20f..0.80f && gy in 0.22f..0.78f && row in 1..4
                val isLit = isWindow && (((col * 17 + row * 31) % 5) == 0 || ((col * 13 + row * 7) % 7) == 0)

                val plaster = tileFbm(u * 8f, v * 8f, 3, 73)
                val h = if (isWindow) 0.15f else 0.78f + plaster * 0.18f
                height[i] = h

                val o = i * 4
                if (isWindow) {
                    if (isLit) {
                        albedoBytes[o] = 255.toByte()
                        albedoBytes[o + 1] = 224.toByte()
                        albedoBytes[o + 2] = 165.toByte()
                        ormBytes[o] = toByte(0.12f)
                        ormBytes[o + 1] = toByte(0.10f)
                        ormBytes[o + 2] = toByte(1.0f)
                        ormBytes[o + 3] = 255.toByte()
                    } else {
                        albedoBytes[o] = 72.toByte()
                        albedoBytes[o + 1] = 88.toByte()
                        albedoBytes[o + 2] = 104.toByte()
                        ormBytes[o] = toByte(0.10f)
                        ormBytes[o + 1] = toByte(0.55f)
                        ormBytes[o + 2] = toByte(0.75f)
                        ormBytes[o + 3] = 128.toByte()
                    }
                    albedoBytes[o + 3] = if (isLit) 254.toByte() else 255.toByte()
                } else {
                    val wall = (0.78f + (plaster - 0.5f) * 0.20f).coerceIn(0.60f, 0.96f)
                    albedoBytes[o] = toByte(wall)
                    albedoBytes[o + 1] = toByte(wall * 0.97f)
                    albedoBytes[o + 2] = toByte(wall * 0.93f)
                    albedoBytes[o + 3] = 255.toByte()

                    ormBytes[o] = toByte(0.84f)
                    ormBytes[o + 1] = 0
                    ormBytes[o + 2] = toByte(0.88f)
                    ormBytes[o + 3] = 255.toByte()
                }
            }
        }

        val normalBytes = buildSobelNormal(height, size, strength = 2.6f)
        urbanAlbedo = uploadTexture(size, albedoBytes)
        urbanNormal = uploadTexture(size, normalBytes)
        urbanOrm = uploadTexture(size, ormBytes)
    }

    private fun buildSobelNormal(height: FloatArray, size: Int, strength: Float): ByteArray {
        val out = ByteArray(size * size * 4)
        fun sample(x: Int, y: Int): Float {
            val wx = ((x % size) + size) % size
            val wy = ((y % size) + size) % size
            return height[wy * size + wx]
        }

        for (y in 0 until size) {
            for (x in 0 until size) {
                val tl = sample(x - 1, y - 1)
                val t = sample(x, y - 1)
                val tr = sample(x + 1, y - 1)
                val l = sample(x - 1, y)
                val r = sample(x + 1, y)
                val bl = sample(x - 1, y + 1)
                val b = sample(x, y + 1)
                val br = sample(x + 1, y + 1)

                val dx = (tr + 2f * r + br - tl - 2f * l - bl) * strength
                val dy = (bl + 2f * b + br - tl - 2f * t - tr) * strength
                val nx = -dx
                val ny = -dy
                val nz = 1f
                val invLen = 1f / sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)

                val o = (y * size + x) * 4
                out[o] = toByte((nx * invLen) * 0.5f + 0.5f)
                out[o + 1] = toByte((ny * invLen) * 0.5f + 0.5f)
                out[o + 2] = toByte((nz * invLen) * 0.5f + 0.5f)
                out[o + 3] = 255.toByte()
            }
        }
        return out
    }

    private fun uploadTexture(size: Int, rgba: ByteArray): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)

        val buf = ByteBuffer.allocateDirect(rgba.size)
        buf.put(rgba).position(0)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, size, size, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf
        )
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        return ids[0]
    }

    private fun tileFbm(x: Float, y: Float, octaves: Int, seed: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (o in 0 until octaves) {
            val px = x * freq
            val py = y * freq
            val period = (4 * freq).toInt().coerceAtLeast(1)
            sum += amp * tileValueNoise(px, py, period, seed + o * 37)
            norm += amp
            amp *= 0.5f
            freq *= 2f
        }
        return if (norm > 0f) (sum / norm).coerceIn(0f, 1f) else 0.5f
    }

    private fun tileValueNoise(x: Float, y: Float, period: Int, seed: Int): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)

        val x0 = ((ix % period) + period) % period
        val x1 = (x0 + 1) % period
        val y0 = ((iy % period) + period) % period
        val y1 = (y0 + 1) % period

        val n00 = hash01(x0, y0, seed)
        val n10 = hash01(x1, y0, seed)
        val n01 = hash01(x0, y1, seed)
        val n11 = hash01(x1, y1, seed)

        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun hash01(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h shr 13)) * 1274126177
        h = h xor (h shr 16)
        return ((h and 0x7FFFFFFF) % 10000) / 10000f
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun toByte(v: Float): Byte = (v.coerceIn(0f, 1f) * 255f).toInt().toByte()
}
