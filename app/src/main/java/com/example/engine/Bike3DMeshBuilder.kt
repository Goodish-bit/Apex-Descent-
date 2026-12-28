package com.example.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Builds true 3D triangle meshes (pos3 + norm3 + uv2 + matId1 = 9 floats/vertex)
 * for an articulated first-person downhill mountain bike cockpit in local camera space:
 *  - Handlebar group (bar, riser sweep, grips, bar ends, stem, top cap, glowing headlamp & LEDs,
 *    braided brake cables, dual-crown upper crown, hands/gloves, jersey forearms)
 *  - Brake lever sub-meshes (left & right pivot cleanly when braking)
 *  - Fork lower + mudguard fender + head tube (compresses with suspension travel)
 *  - Front wheel sub-mesh (torus knobby tire, 3D raised tread knobs, rim, hub, spokes, disc rotor)
 *
 * Material IDs match BIKE_FS:
 *  0 = carbon/anodized dark, 1 = clear-coat frame paint, 2 = fork stanchions (Kashima gold),
 *  3 = knobby rubber, 4 = CNC brushed alloy/rotor/lever, 5 = gloves, 6 = jersey, 7 = emissive LED
 *
 * Coordinate frame (local bike space looking straight ahead down -Z, +Y up, +X right):
 *  Origin (0, 0, 0) is near the handlebar stem pivot.
 */
class Bike3DMeshBuilder {

    class GpuMesh(val vboId: Int, val vertexCount: Int) {
        fun release() {
            if (vboId != 0) GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
        }
    }

    var barAssembly: GpuMesh? = null; private set
    var leftLever: GpuMesh? = null; private set
    var rightLever: GpuMesh? = null; private set
    var lowerForkAssembly: GpuMesh? = null; private set
    var wheelAssembly: GpuMesh? = null; private set

    // Pivot points in bike-local space
    val wheelCenterY = -0.58f
    val wheelCenterZ = -0.54f
    val leverPivotX = 0.235f
    val leverPivotY = 0.015f
    val leverPivotZ = -0.055f

    fun build() {
        release()
        barAssembly = upload(buildBarAssembly())
        leftLever = upload(buildBrakeLever(-1f))
        rightLever = upload(buildBrakeLever(1f))
        lowerForkAssembly = upload(buildLowerForkAndFender())
        wheelAssembly = upload(buildFrontWheel())
    }

    fun release() {
        barAssembly?.release(); barAssembly = null
        leftLever?.release(); leftLever = null
        rightLever?.release(); rightLever = null
        lowerForkAssembly?.release(); lowerForkAssembly = null
        wheelAssembly?.release(); wheelAssembly = null
    }

    private fun buildBarAssembly(): FloatArray {
        val mb = MeshBuf()

        // 1. Swept 3D riser handlebar tube (mat 0 = twill carbon)
        val barPts = arrayOf(
            floatArrayOf(-0.42f,  0.025f,  0.065f),
            floatArrayOf(-0.30f,  0.028f,  0.018f),
            floatArrayOf(-0.18f,  0.032f, -0.012f),
            floatArrayOf(-0.08f,  0.008f, -0.016f),
            floatArrayOf( 0.00f,  0.004f, -0.018f),
            floatArrayOf( 0.08f,  0.008f, -0.016f),
            floatArrayOf( 0.18f,  0.032f, -0.012f),
            floatArrayOf( 0.30f,  0.028f,  0.018f),
            floatArrayOf( 0.42f,  0.025f,  0.065f)
        )
        val barRadii = floatArrayOf(0.013f, 0.014f, 0.0145f, 0.0165f, 0.018f, 0.0165f, 0.0145f, 0.014f, 0.013f)
        mb.addTube(barPts, barRadii, sides = 12, matId = 0f)

        // 2. Ribbed rubber grips + anodized bar-end plugs + lock-on rings
        for (side in listOf(-1f, 1f)) {
            val g0 = floatArrayOf(side * 0.27f, 0.029f, 0.008f)
            val g1 = floatArrayOf(side * 0.415f, 0.025f, 0.062f)
            mb.addCylinderBetween(g0, g1, 0.0195f, 12, 3f)
            // Inner & outer metallic lock-on collars
            val cIn = lerp3(g0, g1, 0.06f)
            val cOut = lerp3(g0, g1, 0.94f)
            mb.addCylinderBetween(g0, cIn, 0.021f, 12, 4f)
            mb.addCylinderBetween(cOut, g1, 0.021f, 12, 1f)
            // Emissive subtle ring accent inside bar end
            val eOut = lerp3(g0, g1, 0.99f)
            mb.addCylinderBetween(cOut, eOut, 0.0165f, 10, 7f)
        }

        // 3. CNC stem clamp & body (clear-coated paint accent faceplate + carbon body)
        mb.addBox(0f, -0.002f, -0.024f, 0.072f, 0.044f, 0.062f, matId = 0f)
        mb.addBox(0f, -0.002f, -0.056f, 0.058f, 0.042f, 0.012f, matId = 1f)
        // 4 stem faceplate alloy bolts
        for (sx in listOf(-0.020f, 0.020f)) {
            for (sy in listOf(-0.014f, 0.012f)) {
                mb.addCylinderBetween(
                    floatArrayOf(sx, sy, -0.056f),
                    floatArrayOf(sx, sy, -0.065f),
                    0.0045f, 8, 4f
                )
            }
        }
        // Top cap & painted head-stem spacer stack
        mb.addCylinderBetween(floatArrayOf(0f, 0.020f, 0.012f), floatArrayOf(0f, 0.036f, 0.012f), 0.019f, 14, 1f)
        mb.addCylinderBetween(floatArrayOf(0f, 0.036f, 0.012f), floatArrayOf(0f, 0.041f, 0.012f), 0.016f, 14, 4f)
        // Cockpit telemetry bar / emissive speed-mode LEDs mounted flush on stem
        mb.addBox(0f, 0.028f, -0.034f, 0.052f, 0.010f, 0.028f, matId = 0f)
        for (k in -1..1) {
            mb.addBox(k * 0.014f, 0.0345f, -0.032f, 0.009f, 0.004f, 0.010f, matId = 7f)
        }

        // 4. Dual-crown upper crown + anodized stanchions (Kashima gold at forkLevel >= 3)
        mb.addBox(0f, -0.036f, -0.026f, 0.215f, 0.022f, 0.052f, matId = 0f)
        // Center painted racing badge strip on upper crown
        mb.addBox(0f, -0.024f, -0.026f, 0.072f, 0.006f, 0.048f, matId = 1f)
        for (side in listOf(-1f, 1f)) {
            val sx = side * 0.088f
            // Upper stanchion tube plunging down toward lower legs
            mb.addCylinderBetween(
                floatArrayOf(sx, -0.024f, -0.034f),
                floatArrayOf(sx, -0.34f, -0.175f),
                0.021f, 14, 2f
            )
            // Fork preload/rebound adjuster dial cap
            mb.addCylinderBetween(
                floatArrayOf(sx, -0.024f, -0.034f),
                floatArrayOf(sx, -0.012f, -0.029f),
                0.023f, 12, 4f
            )
            mb.addCylinderBetween(
                floatArrayOf(sx, -0.012f, -0.029f),
                floatArrayOf(sx, -0.005f, -0.026f),
                0.011f, 10, 1f
            )
            // Brake clamp housing on bar
            mb.addBox(side * 0.235f, 0.020f, -0.028f, 0.028f, 0.024f, 0.034f, matId = 0f)
        }

        // 5. Handlebar-mounted LED trail headlamp (bright emissive lens drives bloom!)
        mb.addCylinderBetween(floatArrayOf(0f, 0.044f, -0.068f), floatArrayOf(0f, 0.048f, -0.118f), 0.022f, 14, 0f)
        mb.addCylinderBetween(floatArrayOf(0f, 0.048f, -0.118f), floatArrayOf(0f, 0.049f, -0.123f), 0.019f, 14, 7f)
        // Rear tiny status rim so rider sees the warm halo right from the cockpit
        mb.addCylinderBetween(floatArrayOf(0f, 0.044f, -0.063f), floatArrayOf(0f, 0.045f, -0.068f), 0.013f, 12, 7f)

        // 6. Curved braided 3D brake cables sweeping ahead of head tube
        val leftCable = arrayOf(
            floatArrayOf(-0.225f, 0.018f, -0.042f),
            floatArrayOf(-0.150f, -0.030f, -0.115f),
            floatArrayOf(-0.075f, -0.095f, -0.145f),
            floatArrayOf(-0.032f, -0.180f, -0.128f),
            floatArrayOf(-0.018f, -0.285f, -0.145f)
        )
        val rightCable = arrayOf(
            floatArrayOf(0.225f, 0.018f, -0.042f),
            floatArrayOf(0.145f, -0.018f, -0.105f),
            floatArrayOf(0.070f, -0.088f, -0.135f),
            floatArrayOf(0.030f, -0.175f, -0.122f),
            floatArrayOf(0.020f, -0.280f, -0.140f)
        )
        val cableRad = FloatArray(5) { 0.0045f }
        mb.addTube(leftCable, cableRad, sides = 8, matId = 0f)
        mb.addTube(rightCable, cableRad, sides = 8, matId = 0f)

        // 7. Sculpted 3D gloved hands + jersey forearms gripping the bars
        for (side in listOf(-1f, 1f)) {
            val gx = side * 0.345f
            val gy = 0.030f
            val gz = 0.038f
            // Palm & knuckle body wrapping around grip
            mb.addBox(gx, gy + 0.004f, gz - 0.002f, 0.084f, 0.042f, 0.056f, matId = 5f)
            // Hard knuckle armor plate
            mb.addBox(gx, gy + 0.026f, gz - 0.014f, 0.074f, 0.012f, 0.024f, matId = 0f)
            // Curved fingers wrapping forward over grip
            for (f in 0 until 4) {
                val fx = side * (0.312f + f * 0.021f)
                val fPts = arrayOf(
                    floatArrayOf(fx, gy + 0.020f, gz - 0.018f),
                    floatArrayOf(fx, gy + 0.010f, gz - 0.038f),
                    floatArrayOf(fx, gy - 0.012f, gz - 0.034f)
                )
                mb.addTube(fPts, floatArrayOf(0.009f, 0.0085f, 0.0075f), 8, 5f)
            }
            // Thumb tucked inside grip
            mb.addCylinderBetween(
                floatArrayOf(side * 0.300f, gy + 0.006f, gz + 0.012f),
                floatArrayOf(side * 0.278f, gy - 0.002f, gz - 0.012f),
                0.010f, 8, 5f
            )
            // Wrist cuff
            mb.addCylinderBetween(
                floatArrayOf(gx, gy + 0.002f, gz + 0.024f),
                floatArrayOf(gx + side * 0.018f, gy - 0.016f, gz + 0.088f),
                0.028f, 10, 5f
            )
            // Jersey forearm extending toward rider shoulders
            val armPts = arrayOf(
                floatArrayOf(gx + side * 0.016f, gy - 0.014f, gz + 0.082f),
                floatArrayOf(gx + side * 0.068f, gy - 0.082f, gz + 0.24f),
                floatArrayOf(gx + side * 0.145f, gy - 0.165f, gz + 0.44f)
            )
            mb.addTube(armPts, floatArrayOf(0.034f, 0.044f, 0.054f), 10, 6f)
        }

        return mb.toArray()
    }

    private fun buildBrakeLever(side: Float): FloatArray {
        val mb = MeshBuf()
        // Built around origin so renderer can rotate around Y cleanly when braking
        val pts = arrayOf(
            floatArrayOf(0f, 0f, 0f),
            floatArrayOf(side * 0.045f, -0.002f, -0.014f),
            floatArrayOf(side * 0.088f, -0.004f, -0.006f),
            floatArrayOf(side * 0.105f, -0.004f, 0.008f)
        )
        mb.addTube(pts, floatArrayOf(0.006f, 0.0065f, 0.006f, 0.009f), 8, 4f)
        return mb.toArray()
    }

    private fun buildLowerForkAndFender(): FloatArray {
        val mb = MeshBuf()

        // Lower crown + clear-coated frame head-tube snippet
        mb.addBox(0f, -0.22f, -0.145f, 0.220f, 0.026f, 0.054f, matId = 0f)
        mb.addCylinderBetween(
            floatArrayOf(0f, -0.06f, -0.04f),
            floatArrayOf(0f, -0.26f, -0.11f),
            0.034f, 14, 1f
        )

        // Sculpted curved front mudguard fender in clear-coated frame paint!
        val segs = 12
        val fWidth = 0.092f
        val rFender = 0.345f
        for (i in 0 until segs) {
            val a0 = -0.35f + (i.toFloat() / segs) * 1.15f
            val a1 = -0.35f + ((i + 1).toFloat() / segs) * 1.15f
            val y0 = wheelCenterY + cos(a0) * rFender
            val z0 = wheelCenterZ - sin(a0) * rFender
            val y1 = wheelCenterY + cos(a1) * rFender
            val z1 = wheelCenterZ - sin(a1) * rFender
            val ny0 = cos(a0); val nz0 = -sin(a0)
            val ny1 = cos(a1); val nz1 = -sin(a1)
            val w0 = fWidth * (0.85f + 0.15f * sin(i.toFloat() / segs * PI.toFloat()))
            val w1 = fWidth * (0.85f + 0.15f * sin((i + 1).toFloat() / segs * PI.toFloat()))

            // Top face
            mb.addQuad(
                -w0, y0, z0, 0f, ny0, nz0, 0f, i.toFloat() / segs,
                 w0, y0, z0, 0f, ny0, nz0, 1f, i.toFloat() / segs,
                 w1, y1, z1, 0f, ny1, nz1, 1f, (i + 1).toFloat() / segs,
                -w1, y1, z1, 0f, ny1, nz1, 0f, (i + 1).toFloat() / segs,
                1f
            )
            // Underside dark carbon face so fender has solid 3D look from below
            mb.addQuad(
                 w0, y0 - 0.008f, z0, 0f, -ny0, -nz0, 1f, i.toFloat() / segs,
                -w0, y0 - 0.008f, z0, 0f, -ny0, -nz0, 0f, i.toFloat() / segs,
                -w1, y1 - 0.008f, z1, 0f, -ny1, -nz1, 0f, (i + 1).toFloat() / segs,
                 w1, y1 - 0.008f, z1, 0f, -ny1, -nz1, 1f, (i + 1).toFloat() / segs,
                0f
            )
        }

        // Left & right fork lower legs extending to front axle + brake arch bridge
        for (side in listOf(-1f, 1f)) {
            val sx = side * 0.088f
            mb.addCylinderBetween(
                floatArrayOf(sx, -0.32f, -0.21f),
                floatArrayOf(sx, wheelCenterY, wheelCenterZ),
                0.029f, 14, 0f
            )
            // Paint decal stripe wrapping lower leg
            mb.addCylinderBetween(
                floatArrayOf(sx, -0.39f, -0.31f),
                floatArrayOf(sx, -0.45f, -0.39f),
                0.0305f, 14, 1f
            )
        }
        // Fork brace arch over tire
        mb.addCylinderBetween(
            floatArrayOf(-0.088f, -0.32f, -0.23f),
            floatArrayOf(0.088f, -0.32f, -0.23f),
            0.017f, 10, 0f
        )
        // Front axle shaft
        mb.addCylinderBetween(
            floatArrayOf(-0.105f, wheelCenterY, wheelCenterZ),
            floatArrayOf(0.105f, wheelCenterY, wheelCenterZ),
            0.014f, 10, 4f
        )
        // Left brake caliper housing
        mb.addBox(-0.072f, wheelCenterY + 0.085f, wheelCenterZ + 0.095f, 0.032f, 0.064f, 0.046f, matId = 0f)

        return mb.toArray()
    }

    private fun buildFrontWheel(): FloatArray {
        val mb = MeshBuf()
        // Built centered at (0, 0, 0) in YZ plane (spins around X axis!)
        val majorR = 0.285f
        val minorR = 0.036f
        val majorSegs = 28
        val minorSegs = 12

        // 1. Torus knobby rubber tire
        for (i in 0 until majorSegs) {
            val u0 = (i.toFloat() / majorSegs) * 2f * PI.toFloat()
            val u1 = ((i + 1).toFloat() / majorSegs) * 2f * PI.toFloat()
            val cu0 = cos(u0); val su0 = sin(u0)
            val cu1 = cos(u1); val su1 = sin(u1)

            for (j in 0 until minorSegs) {
                val v0 = (j.toFloat() / minorSegs) * 2f * PI.toFloat()
                val v1 = ((j + 1).toFloat() / minorSegs) * 2f * PI.toFloat()
                val cv0 = cos(v0); val sv0 = sin(v0)
                val cv1 = cos(v1); val sv1 = sin(v1)

                val r00 = majorR + minorR * cv0
                val r10 = majorR + minorR * cv0
                val r11 = majorR + minorR * cv1
                val r01 = majorR + minorR * cv1

                mb.addQuad(
                    minorR * sv0, r00 * cu0, r00 * su0, sv0, cv0 * cu0, cv0 * su0, i / majorSegs.toFloat(), j / minorSegs.toFloat(),
                    minorR * sv0, r10 * cu1, r10 * su1, sv0, cv0 * cu1, cv0 * su1, (i + 1) / majorSegs.toFloat(), j / minorSegs.toFloat(),
                    minorR * sv1, r11 * cu1, r11 * su1, sv1, cv1 * cu1, cv1 * su1, (i + 1) / majorSegs.toFloat(), (j + 1) / minorSegs.toFloat(),
                    minorR * sv1, r01 * cu0, r01 * su0, sv1, cv1 * cu0, cv1 * su0, i / majorSegs.toFloat(), (j + 1) / minorSegs.toFloat(),
                    3f
                )
            }

            // 2. Raised 3D knobby tire lugs alternating center/side
            val knobR = majorR + minorR + 0.006f
            val ky = knobR * cu0
            val kz = knobR * su0
            if (i % 2 == 0) {
                mb.addBox(0f, ky, kz, 0.022f, 0.014f, 0.018f, matId = 3f)
            } else {
                mb.addBox(-0.024f, ky, kz, 0.014f, 0.012f, 0.016f, matId = 3f)
                mb.addBox( 0.024f, ky, kz, 0.014f, 0.012f, 0.016f, matId = 3f)
            }
        }

        // 3. Alloy rim ring inside tire
        val rimR = 0.242f
        val rimW = 0.024f
        for (i in 0 until majorSegs) {
            val u0 = (i.toFloat() / majorSegs) * 2f * PI.toFloat()
            val u1 = ((i + 1).toFloat() / majorSegs) * 2f * PI.toFloat()
            mb.addQuad(
                -rimW, rimR * cos(u0), rimR * sin(u0), 0f, -cos(u0), -sin(u0), 0f, 0f,
                 rimW, rimR * cos(u0), rimR * sin(u0), 0f, -cos(u0), -sin(u0), 1f, 0f,
                 rimW, rimR * cos(u1), rimR * sin(u1), 0f, -cos(u1), -sin(u1), 1f, 1f,
                -rimW, rimR * cos(u1), rimR * sin(u1), 0f, -cos(u1), -sin(u1), 0f, 1f,
                0f
            )
        }

        // 4. Hub + metallic spokes + left disc brake rotor (mat 4 catches brake heat glow!)
        mb.addCylinderBetween(floatArrayOf(-0.056f, 0f, 0f), floatArrayOf(0.056f, 0f, 0f), 0.024f, 12, 0f)
        for (s in 0 until 12) {
            val a = (s.toFloat() / 12f) * 2f * PI.toFloat()
            val side = if (s % 2 == 0) -0.044f else 0.044f
            mb.addCylinderBetween(
                floatArrayOf(side, cos(a) * 0.022f, sin(a) * 0.022f),
                floatArrayOf(0f, cos(a + 0.16f) * 0.240f, sin(a + 0.16f) * 0.240f),
                0.0028f, 6, 4f
            )
        }
        // Disc rotor on left side
        val rotorX = -0.058f
        val rInner = 0.068f
        val rOuter = 0.102f
        val rSegs = 20
        for (i in 0 until rSegs) {
            val a0 = (i.toFloat() / rSegs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / rSegs) * 2f * PI.toFloat()
            mb.addQuad(
                rotorX, rInner * cos(a0), rInner * sin(a0), -1f, 0f, 0f, 0f, 0f,
                rotorX, rOuter * cos(a0), rOuter * sin(a0), -1f, 0f, 0f, 1f, 0f,
                rotorX, rOuter * cos(a1), rOuter * sin(a1), -1f, 0f, 0f, 1f, 1f,
                rotorX, rInner * cos(a1), rInner * sin(a1), -1f, 0f, 0f, 0f, 1f,
                4f
            )
        }

        return mb.toArray()
    }

    private fun upload(data: FloatArray): GpuMesh {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        val buf = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data).position(0)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return GpuMesh(ids[0], data.size / 9)
    }

    private fun lerp3(a: FloatArray, b: FloatArray, t: Float) = floatArrayOf(
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t
    )

    // Minimal float-array mesh builder (pos3 + norm3 + uv2 + matId1)
    private class MeshBuf {
        private var data = FloatArray(9 * 256)
        private var count = 0

        private fun ensure(extraFloats: Int) {
            if (count + extraFloats > data.size) {
                var newCap = data.size * 2
                while (newCap < count + extraFloats) newCap *= 2
                data = data.copyOf(newCap)
            }
        }

        fun pushVert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, matId: Float) {
            ensure(9)
            data[count++] = x; data[count++] = y; data[count++] = z
            data[count++] = nx; data[count++] = ny; data[count++] = nz
            data[count++] = u; data[count++] = v; data[count++] = matId
        }

        fun addQuad(
            x0: Float, y0: Float, z0: Float, nx0: Float, ny0: Float, nz0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float, u2: Float, v2: Float,
            x3: Float, y3: Float, z3: Float, nx3: Float, ny3: Float, nz3: Float, u3: Float, v3: Float,
            matId: Float
        ) {
            pushVert(x0, y0, z0, nx0, ny0, nz0, u0, v0, matId)
            pushVert(x1, y1, z1, nx1, ny1, nz1, u1, v1, matId)
            pushVert(x2, y2, z2, nx2, ny2, nz2, u2, v2, matId)
            pushVert(x0, y0, z0, nx0, ny0, nz0, u0, v0, matId)
            pushVert(x2, y2, z2, nx2, ny2, nz2, u2, v2, matId)
            pushVert(x3, y3, z3, nx3, ny3, nz3, u3, v3, matId)
        }

        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, matId: Float) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            // Front (-Z)
            addQuad(cx - hx, cy - hy, cz - hz, 0f, 0f, -1f, 0f, 0f, cx + hx, cy - hy, cz - hz, 0f, 0f, -1f, 1f, 0f, cx + hx, cy + hy, cz - hz, 0f, 0f, -1f, 1f, 1f, cx - hx, cy + hy, cz - hz, 0f, 0f, -1f, 0f, 1f, matId)
            // Back (+Z)
            addQuad(cx + hx, cy - hy, cz + hz, 0f, 0f, 1f, 0f, 0f, cx - hx, cy - hy, cz + hz, 0f, 0f, 1f, 1f, 0f, cx - hx, cy + hy, cz + hz, 0f, 0f, 1f, 1f, 1f, cx + hx, cy + hy, cz + hz, 0f, 0f, 1f, 0f, 1f, matId)
            // Left (-X)
            addQuad(cx - hx, cy - hy, cz + hz, -1f, 0f, 0f, 0f, 0f, cx - hx, cy - hy, cz - hz, -1f, 0f, 0f, 1f, 0f, cx - hx, cy + hy, cz - hz, -1f, 0f, 0f, 1f, 1f, cx - hx, cy + hy, cz + hz, -1f, 0f, 0f, 0f, 1f, matId)
            // Right (+X)
            addQuad(cx + hx, cy - hy, cz - hz, 1f, 0f, 0f, 0f, 0f, cx + hx, cy - hy, cz + hz, 1f, 0f, 0f, 1f, 0f, cx + hx, cy + hy, cz + hz, 1f, 0f, 0f, 1f, 1f, cx + hx, cy + hy, cz - hz, 1f, 0f, 0f, 0f, 1f, matId)
            // Top (+Y)
            addQuad(cx - hx, cy + hy, cz - hz, 0f, 1f, 0f, 0f, 0f, cx + hx, cy + hy, cz - hz, 0f, 1f, 0f, 1f, 0f, cx + hx, cy + hy, cz + hz, 0f, 1f, 0f, 1f, 1f, cx - hx, cy + hy, cz + hz, 0f, 1f, 0f, 0f, 1f, matId)
            // Bottom (-Y)
            addQuad(cx - hx, cy - hy, cz + hz, 0f, -1f, 0f, 0f, 0f, cx + hx, cy - hy, cz + hz, 0f, -1f, 0f, 1f, 0f, cx + hx, cy - hy, cz - hz, 0f, -1f, 0f, 1f, 1f, cx - hx, cy - hy, cz - hz, 0f, -1f, 0f, 0f, 1f, matId)
        }

        fun addCylinderBetween(p0: FloatArray, p1: FloatArray, radius: Float, sides: Int, matId: Float) {
            addTube(arrayOf(p0, p1), floatArrayOf(radius, radius), sides, matId, capEnds = true)
        }

        fun addTube(points: Array<FloatArray>, radii: FloatArray, sides: Int, matId: Float, capEnds: Boolean = true) {
            val n = points.size
            if (n < 2) return
            val rings = Array(n) { Array(sides) { FloatArray(6) } } // xyz + nxyz

            for (i in 0 until n) {
                val prev = points[(i - 1).coerceAtLeast(0)]
                val next = points[(i + 1).coerceAtMost(n - 1)]
                val dir = norm(next[0] - prev[0], next[1] - prev[1], next[2] - prev[2])
                val upRef = if (kotlin.math.abs(dir[1]) > 0.88f) floatArrayOf(1f, 0f, 0f) else floatArrayOf(0f, 1f, 0f)
                val right = normCross(upRef, dir)
                val up = normCross(dir, right)
                val r = radii[i]
                val p = points[i]
                for (s in 0 until sides) {
                    val a = (s.toFloat() / sides) * 2f * PI.toFloat()
                    val ca = cos(a); val sa = sin(a)
                    val nx = right[0] * ca + up[0] * sa
                    val ny = right[1] * ca + up[1] * sa
                    val nz = right[2] * ca + up[2] * sa
                    rings[i][s] = floatArrayOf(p[0] + nx * r, p[1] + ny * r, p[2] + nz * r, nx, ny, nz)
                }
            }

            for (i in 0 until n - 1) {
                val v0 = i.toFloat() / (n - 1)
                val v1 = (i + 1).toFloat() / (n - 1)
                for (s in 0 until sides) {
                    val sNext = (s + 1) % sides
                    val u0 = s.toFloat() / sides
                    val u1 = (s + 1).toFloat() / sides
                    val a = rings[i][s]
                    val b = rings[i][sNext]
                    val c = rings[i + 1][sNext]
                    val d = rings[i + 1][s]
                    addQuad(
                        a[0], a[1], a[2], a[3], a[4], a[5], u0, v0,
                        b[0], b[1], b[2], b[3], b[4], b[5], u1, v0,
                        c[0], c[1], c[2], c[3], c[4], c[5], u1, v1,
                        d[0], d[1], d[2], d[3], d[4], d[5], u0, v1,
                        matId
                    )
                }
            }

            if (capEnds) {
                val p0 = points.first()
                val p1 = points[1]
                val nStart = norm(p0[0] - p1[0], p0[1] - p1[1], p0[2] - p1[2])
                for (s in 0 until sides) {
                    val sn = (s + 1) % sides
                    val a = rings[0][s]; val b = rings[0][sn]
                    pushVert(p0[0], p0[1], p0[2], nStart[0], nStart[1], nStart[2], 0.5f, 0.5f, matId)
                    pushVert(b[0], b[1], b[2], nStart[0], nStart[1], nStart[2], 0f, 1f, matId)
                    pushVert(a[0], a[1], a[2], nStart[0], nStart[1], nStart[2], 1f, 1f, matId)
                }
                val pe = points.last()
                val pp = points[n - 2]
                val nEnd = norm(pe[0] - pp[0], pe[1] - pp[1], pe[2] - pp[2])
                for (s in 0 until sides) {
                    val sn = (s + 1) % sides
                    val a = rings[n - 1][s]; val b = rings[n - 1][sn]
                    pushVert(pe[0], pe[1], pe[2], nEnd[0], nEnd[1], nEnd[2], 0.5f, 0.5f, matId)
                    pushVert(a[0], a[1], a[2], nEnd[0], nEnd[1], nEnd[2], 0f, 1f, matId)
                    pushVert(b[0], b[1], b[2], nEnd[0], nEnd[1], nEnd[2], 1f, 1f, matId)
                }
            }
        }

        private fun norm(x: Float, y: Float, z: Float): FloatArray {
            val l = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
            return floatArrayOf(x / l, y / l, z / l)
        }

        private fun normCross(a: FloatArray, b: FloatArray) = norm(
            a[1] * b[2] - a[2] * b[1],
            a[2] * b[0] - a[0] * b[2],
            a[0] * b[1] - a[1] * b[0]
        )

        fun toArray(): FloatArray = data.copyOf(count)
    }
}
