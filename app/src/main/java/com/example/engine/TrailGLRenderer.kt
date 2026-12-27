package com.example.engine

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.domain.ControlInput
import com.example.domain.GraphicsQuality
import com.example.domain.PhysicsSnapshot
import com.example.domain.SurfaceType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hardware-accelerated OpenGL ES 2.0 3D renderer for Apex Descent.
 * Renders sky gradient, fog-blended terrain ribbon, sculpted embankments, wooden ramps,
 * racing stakes & overhead gates, pine trees, boulders, urban buildings, and dirt grain.
 */
class TrailGLRenderer(
    private val spline: CourseSpline,
    private val physics: PhysicsEngine,
    private val quality: GraphicsQuality,
    private val previewOnly: Boolean = false,
    private val onSnapshot: (PhysicsSnapshot) -> Unit = {},
    private val onAudioEvents: (AudioEvents) -> Unit = {}
) : GLSurfaceView.Renderer {

    @Volatile var currentInput: ControlInput = ControlInput()
    @Volatile var isPaused: Boolean = false

    private val visuals = BiomePalette.forBiome(spline.spec.biome)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val skyBuffer: FloatBuffer

    private var skyProgram = 0
    private var worldProgram = 0
    private var texId = 0

    // Handles
    private var wPosLoc = 0
    private var wColorLoc = 0
    private var wUvLoc = 0
    private var wMvpLoc = 0
    private var wFogColorLoc = 0
    private var wFogNearLoc = 0
    private var wFogFarLoc = 0
    private var wCamPosLoc = 0
    private var wTexLoc = 0

    private var sPosLoc = 0
    private var sColorLoc = 0

    // Dynamic batched vertex array (pos 3 + color 3 + uv 2 = 8 floats/vertex)
    private val maxVertices = 36000
    private val strideFloats = 8
    private val vertData = FloatArray(maxVertices * strideFloats)
    private val vertBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertData.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var vertCount = 0

    private var width = 1280
    private var height = 720
    private var lastFrameNs = 0L
    private var previewTime = 0f
    private var lastReportMs = 0L

    init {
        val skyVerts = floatArrayOf(
            // x, y, r, g, b
            -1f,  1f, visuals.skyTop[0], visuals.skyTop[1], visuals.skyTop[2],
            -1f, -0.05f, visuals.skyHorizon[0], visuals.skyHorizon[1], visuals.skyHorizon[2],
             1f,  1f, visuals.skyTop[0], visuals.skyTop[1], visuals.skyTop[2],
             1f, -0.05f, visuals.skyHorizon[0], visuals.skyHorizon[1], visuals.skyHorizon[2],
            -1f, -1f, visuals.fogColor[0] * 0.65f, visuals.fogColor[1] * 0.65f, visuals.fogColor[2] * 0.65f,
             1f, -1f, visuals.fogColor[0] * 0.65f, visuals.fogColor[1] * 0.65f, visuals.fogColor[2] * 0.65f
        )
        skyBuffer = ByteBuffer.allocateDirect(skyVerts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        skyBuffer.put(skyVerts).position(0)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(visuals.fogColor[0], visuals.fogColor[1], visuals.fogColor[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        skyProgram = createProgram(SKY_VS, SKY_FS)
        sPosLoc = GLES20.glGetAttribLocation(skyProgram, "aPos")
        sColorLoc = GLES20.glGetAttribLocation(skyProgram, "aColor")

        worldProgram = createProgram(WORLD_VS, WORLD_FS)
        wPosLoc = GLES20.glGetAttribLocation(worldProgram, "aPos")
        wColorLoc = GLES20.glGetAttribLocation(worldProgram, "aColor")
        wUvLoc = GLES20.glGetAttribLocation(worldProgram, "aUv")
        wMvpLoc = GLES20.glGetUniformLocation(worldProgram, "uMvp")
        wFogColorLoc = GLES20.glGetUniformLocation(worldProgram, "uFogColor")
        wFogNearLoc = GLES20.glGetUniformLocation(worldProgram, "uFogNear")
        wFogFarLoc = GLES20.glGetUniformLocation(worldProgram, "uFogFar")
        wCamPosLoc = GLES20.glGetUniformLocation(worldProgram, "uCamPos")
        wTexLoc = GLES20.glGetUniformLocation(worldProgram, "uTex")

        texId = createProceduralTexture()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        this.width = width.coerceAtLeast(1)
        this.height = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, this.width, this.height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = nowNs

        val snap = if (previewOnly) {
            previewTime += dt
            physics.previewSnapshot(previewTime)
        } else if (isPaused) {
            physics.step(0f, ControlInput())
        } else {
            physics.step(dt, currentInput)
        }

        if (!previewOnly && !isPaused) {
            val events = physics.consumeAudioEvents()
            if (events.landingImpact > 0f || events.jumpLaunch || events.crash || events.finish || events.countdownTick >= 0) {
                onAudioEvents(events)
            }
        }

        // Report HUD state at ~60Hz max
        val nowMs = nowNs / 1_000_000L
        if (!previewOnly && (nowMs - lastReportMs >= 16L || snap.finished)) {
            lastReportMs = nowMs
            onSnapshot(snap)
        }

        // Camera & dynamic speed FOV
        val aspect = width.toFloat() / height.toFloat()
        val fov = (68f + (snap.speedKmh / 75f).coerceIn(0f, 1f) * 20f)
        val drawDist = quality.drawSegments * spline.stepMeters
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.4f, drawDist + 40f)

        val upX = sin(snap.rollAngle)
        val upY = cos(snap.rollAngle)
        Matrix.setLookAtM(
            viewMatrix, 0,
            snap.cameraX, snap.cameraY, snap.cameraZ,
            snap.lookX, snap.lookY, snap.lookZ,
            upX, upY, 0f
        )
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Draw sky gradient
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(skyProgram)
        skyBuffer.position(0)
        GLES20.glVertexAttribPointer(sPosLoc, 2, GLES20.GL_FLOAT, false, 20, skyBuffer)
        GLES20.glEnableVertexAttribArray(sPosLoc)
        skyBuffer.position(2)
        GLES20.glVertexAttribPointer(sColorLoc, 3, GLES20.GL_FLOAT, false, 20, skyBuffer)
        GLES20.glEnableVertexAttribArray(sColorLoc)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 6)
        GLES20.glDisableVertexAttribArray(sPosLoc)
        GLES20.glDisableVertexAttribArray(sColorLoc)

        // Build visible world batch
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        vertCount = 0
        buildTerrainRibbon(snap.distanceMeters)
        buildVisibleProps(snap.distanceMeters)

        if (vertCount == 0) return

        vertBuffer.position(0)
        vertBuffer.put(vertData, 0, vertCount * strideFloats)
        vertBuffer.position(0)

        GLES20.glUseProgram(worldProgram)
        GLES20.glUniformMatrix4fv(wMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform3fv(wFogColorLoc, 1, visuals.fogColor, 0)
        GLES20.glUniform1f(wFogNearLoc, drawDist * 0.28f)
        GLES20.glUniform1f(wFogFarLoc, drawDist * 0.94f)
        GLES20.glUniform3f(wCamPosLoc, snap.cameraX, snap.cameraY, snap.cameraZ)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(wTexLoc, 0)

        val byteStride = strideFloats * 4
        vertBuffer.position(0)
        GLES20.glVertexAttribPointer(wPosLoc, 3, GLES20.GL_FLOAT, false, byteStride, vertBuffer)
        GLES20.glEnableVertexAttribArray(wPosLoc)

        vertBuffer.position(3)
        GLES20.glVertexAttribPointer(wColorLoc, 3, GLES20.GL_FLOAT, false, byteStride, vertBuffer)
        GLES20.glEnableVertexAttribArray(wColorLoc)

        vertBuffer.position(6)
        GLES20.glVertexAttribPointer(wUvLoc, 2, GLES20.GL_FLOAT, false, byteStride, vertBuffer)
        GLES20.glEnableVertexAttribArray(wUvLoc)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertCount)

        GLES20.glDisableVertexAttribArray(wPosLoc)
        GLES20.glDisableVertexAttribArray(wColorLoc)
        GLES20.glDisableVertexAttribArray(wUvLoc)
    }

    private fun buildTerrainRibbon(camS: Float) {
        val startIdx = ((camS / spline.stepMeters).toInt() - 4).coerceAtLeast(0)
        val endIdx = (startIdx + quality.drawSegments + 4).coerceAtMost(spline.samples.size - 2)
        val embankmentWidth = 22f
        val embankmentDrop = 7.5f

        for (i in startIdx..endIdx) {
            val a = spline.samples[i]
            val b = spline.samples[i + 1]
            val v0 = i * 0.55f
            val v1 = (i + 1) * 0.55f

            val base = when (a.surface) {
                SurfaceType.WOOD_RAMP -> if (a.isJumpLip) floatArrayOf(0.92f, 0.72f, 0.18f) else floatArrayOf(0.46f, 0.34f, 0.22f)
                SurfaceType.MUD -> floatArrayOf(0.28f, 0.20f, 0.14f)
                SurfaceType.ROCK_GARDEN -> visuals.rockColor
                SurfaceType.COBBLESTONE -> floatArrayOf(0.50f, 0.48f, 0.45f)
                SurfaceType.ASPHALT -> floatArrayOf(0.26f, 0.26f, 0.27f)
                else -> visuals.trailBase
            }
            val stripeBoost = if ((i % 2) == 0) 1.0f else 0.91f
            val tr = base[0] * stripeBoost
            val tg = base[1] * stripeBoost
            val tb = base[2] * stripeBoost

            // Subtle berm tilt on road edges
            val aBankY = sin(a.bankRad) * a.halfWidth
            val bBankY = sin(b.bankRad) * b.halfWidth

            val alx = a.x - a.rightX * a.halfWidth
            val alz = a.z - a.rightZ * a.halfWidth
            val aly = a.y + aBankY
            val arx = a.x + a.rightX * a.halfWidth
            val arz = a.z + a.rightZ * a.halfWidth
            val ary = a.y - aBankY

            val blx = b.x - b.rightX * b.halfWidth
            val blz = b.z - b.rightZ * b.halfWidth
            val bly = b.y + bBankY
            val brx = b.x + b.rightX * b.halfWidth
            val brz = b.z + b.rightZ * b.halfWidth
            val bry = b.y - bBankY

            // Main rideable trail quad
            pushQuad(
                alx, aly, alz, 0f, v0,
                arx, ary, arz, 2.2f, v0,
                brx, bry, brz, 2.2f, v1,
                blx, bly, blz, 0f, v1,
                tr, tg, tb
            )

            // Jump lip warning hazard stripe on front face of ramp drop
            if (a.isJumpLip && !b.isJumpLip && a.jumpHeight > 0.2f) {
                pushQuad(
                    alx, aly, alz, 0f, 0f,
                    arx, ary, arz, 1f, 0f,
                    arx, ary - a.jumpHeight, arz, 1f, 1f,
                    alx, aly - a.jumpHeight, alz, 0f, 1f,
                    0.94f, 0.22f, 0.11f
                )
            }

            // Left embankment
            val gr = visuals.grassSide[0] * stripeBoost
            val gg = visuals.grassSide[1] * stripeBoost
            val gb = visuals.grassSide[2] * stripeBoost
            val aolx = a.x - a.rightX * (a.halfWidth + embankmentWidth)
            val aolz = a.z - a.rightZ * (a.halfWidth + embankmentWidth)
            val bolx = b.x - b.rightX * (b.halfWidth + embankmentWidth)
            val bolz = b.z - b.rightZ * (b.halfWidth + embankmentWidth)
            pushQuad(
                aolx, a.y - embankmentDrop, aolz, 0f, v0,
                alx, aly, alz, 3.0f, v0,
                blx, bly, blz, 3.0f, v1,
                bolx, b.y - embankmentDrop, bolz, 0f, v1,
                gr, gg, gb
            )

            // Right embankment
            val aorx = a.x + a.rightX * (a.halfWidth + embankmentWidth)
            val aorz = a.z + a.rightZ * (a.halfWidth + embankmentWidth)
            val borx = b.x + b.rightX * (b.halfWidth + embankmentWidth)
            val borz = b.z + b.rightZ * (b.halfWidth + embankmentWidth)
            pushQuad(
                arx, ary, arz, 0f, v0,
                aorx, a.y - embankmentDrop, aorz, 3.0f, v0,
                borx, b.y - embankmentDrop, borz, 3.0f, v1,
                brx, bry, brz, 0f, v1,
                gr * 0.9f, gg * 0.9f, gb * 0.9f
            )
        }
    }

    private fun buildVisibleProps(camS: Float) {
        val minS = camS - 10f
        val maxS = camS + quality.drawSegments * spline.stepMeters
        var propCounter = 0

        for (p in spline.props) {
            if (p.distanceS < minS || p.distanceS > maxS) continue
            propCounter++
            if ((p.kind == PropKind.PINE_TREE || p.kind == PropKind.BOULDER) && (propCounter % quality.propStride != 0)) {
                continue
            }

            when (p.kind) {
                PropKind.PINE_TREE -> {
                    // Trunk
                    pushBox(p.x, p.y, p.z, 0.28f, p.scaleY * 0.4f, 0.28f, 0.28f, 0.19f, 0.12f)
                    // Layered pine foliage pyramids
                    val tc = visuals.treeColor
                    val shade = 0.85f + p.colorTint * 0.30f
                    pushPyramid(p.x, p.y + p.scaleY * 0.25f, p.z, p.scaleX * 1.15f, p.scaleY * 0.55f, tc[0] * shade, tc[1] * shade, tc[2] * shade)
                    pushPyramid(p.x, p.y + p.scaleY * 0.55f, p.z, p.scaleX * 0.82f, p.scaleY * 0.50f, tc[0] * shade * 1.1f, tc[1] * shade * 1.1f, tc[2] * shade * 1.1f)
                }
                PropKind.BOULDER, PropKind.OBSTACLE_ROCK -> {
                    val rc = visuals.rockColor
                    val tint = if (p.kind == PropKind.OBSTACLE_ROCK) 1.25f else (0.85f + p.colorTint * 0.3f)
                    pushBox(p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, rc[0] * tint, rc[1] * tint, rc[2] * tint)
                }
                PropKind.URBAN_BUILDING -> {
                    val bc = visuals.buildingColors[(p.colorTint * visuals.buildingColors.size).toInt().coerceIn(0, visuals.buildingColors.size - 1)]
                    pushBox(p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, bc[0], bc[1], bc[2])
                    // Roof cap
                    pushBox(p.x, p.y + p.scaleY, p.z, p.scaleX * 1.04f, 0.45f, p.scaleZ * 1.04f, 0.56f, 0.26f, 0.18f)
                }
                PropKind.STAKE_LEFT, PropKind.STAKE_RIGHT -> {
                    val isRed = p.colorTint > 0.5f
                    pushBox(
                        p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ,
                        if (isRed) 0.94f else 0.92f,
                        if (isRed) 0.22f else 0.89f,
                        if (isRed) 0.11f else 0.82f
                    )
                }
                PropKind.START_GATE, PropKind.SECTOR_GATE, PropKind.FINISH_GATE -> {
                    val halfSpan = p.scaleX * 0.5f
                    val rx = cos(p.yawRad)
                    val rz = -sin(p.yawRad)
                    val lx = p.x - rx * halfSpan
                    val lz = p.z - rz * halfSpan
                    val rpx = p.x + rx * halfSpan
                    val rpz = p.z + rz * halfSpan
                    // Posts
                    pushBox(lx, p.y, lz, 0.32f, p.scaleY, 0.32f, 0.12f, 0.11f, 0.10f)
                    pushBox(rpx, p.y, rpz, 0.32f, p.scaleY, 0.32f, 0.12f, 0.11f, 0.10f)
                    // Overhead banner
                    val rCol: Float
                    val gCol: Float
                    val bCol: Float
                    when (p.kind) {
                        PropKind.START_GATE -> { rCol = 0.94f; gCol = 0.22f; bCol = 0.11f }
                        PropKind.FINISH_GATE -> { rCol = 0.95f; gCol = 0.90f; bCol = 0.82f }
                        else -> { rCol = 0.95f; gCol = 0.72f; bCol = 0.20f }
                    }
                    pushQuad(
                        lx, p.y + p.scaleY, lz, 0f, 0f,
                        rpx, p.y + p.scaleY, rpz, 1f, 0f,
                        rpx, p.y + p.scaleY - 0.95f, rpz, 1f, 1f,
                        lx, p.y + p.scaleY - 0.95f, lz, 0f, 1f,
                        rCol, gCol, bCol
                    )
                }
            }
        }
    }

    private fun pushBox(cx: Float, by: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        val ty = by + sy
        // Front
        pushQuad(cx - hx, by, cz - hz, 0f, 0f, cx + hx, by, cz - hz, 1f, 0f, cx + hx, ty, cz - hz, 1f, 1f, cx - hx, ty, cz - hz, 0f, 1f, r, g, b)
        // Back
        pushQuad(cx + hx, by, cz + hz, 0f, 0f, cx - hx, by, cz + hz, 1f, 0f, cx - hx, ty, cz + hz, 1f, 1f, cx + hx, ty, cz + hz, 0f, 1f, r * 0.82f, g * 0.82f, b * 0.82f)
        // Left
        pushQuad(cx - hx, by, cz + hz, 0f, 0f, cx - hx, by, cz - hz, 1f, 0f, cx - hx, ty, cz - hz, 1f, 1f, cx - hx, ty, cz + hz, 0f, 1f, r * 0.76f, g * 0.76f, b * 0.76f)
        // Right
        pushQuad(cx + hx, by, cz - hz, 0f, 0f, cx + hx, by, cz + hz, 1f, 0f, cx + hx, ty, cz + hz, 1f, 1f, cx + hx, ty, cz - hz, 0f, 1f, r * 0.90f, g * 0.90f, b * 0.90f)
        // Top
        pushQuad(cx - hx, ty, cz - hz, 0f, 0f, cx + hx, ty, cz - hz, 1f, 0f, cx + hx, ty, cz + hz, 1f, 1f, cx - hx, ty, cz + hz, 0f, 1f, (r * 1.1f).coerceAtMost(1f), (g * 1.1f).coerceAtMost(1f), (b * 1.1f).coerceAtMost(1f))
    }

    private fun pushPyramid(cx: Float, by: Float, cz: Float, baseW: Float, h: Float, r: Float, g: Float, b: Float) {
        val hw = baseW * 0.5f
        val ty = by + h
        pushTri(cx, ty, cz, 0.5f, 0f, cx - hw, by, cz - hw, 0f, 1f, cx + hw, by, cz - hw, 1f, 1f, r, g, b)
        pushTri(cx, ty, cz, 0.5f, 0f, cx + hw, by, cz - hw, 0f, 1f, cx + hw, by, cz + hw, 1f, 1f, r * 0.88f, g * 0.88f, b * 0.88f)
        pushTri(cx, ty, cz, 0.5f, 0f, cx + hw, by, cz + hw, 0f, 1f, cx - hw, by, cz + hw, 1f, 1f, r * 0.78f, g * 0.78f, b * 0.78f)
        pushTri(cx, ty, cz, 0.5f, 0f, cx - hw, by, cz + hw, 0f, 1f, cx - hw, by, cz - hw, 1f, 1f, r * 0.82f, g * 0.82f, b * 0.82f)
    }

    private fun pushQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        r: Float, g: Float, b: Float
    ) {
        pushTri(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, r, g, b)
        pushTri(x0, y0, z0, u0, v0, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, r, g, b)
    }

    private fun pushTri(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        r: Float, g: Float, b: Float
    ) {
        if (vertCount + 3 > maxVertices) return
        putVert(x0, y0, z0, r, g, b, u0, v0)
        putVert(x1, y1, z1, r, g, b, u1, v1)
        putVert(x2, y2, z2, r, g, b, u2, v2)
    }

    private fun putVert(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, u: Float, v: Float) {
        val o = vertCount * strideFloats
        vertData[o] = x
        vertData[o + 1] = y
        vertData[o + 2] = z
        vertData[o + 3] = r
        vertData[o + 4] = g
        vertData[o + 5] = b
        vertData[o + 6] = u
        vertData[o + 7] = v
        vertCount++
    }

    private fun createProceduralTexture(): Int {
        val size = 128
        val pixels = IntArray(size * size)
        val rng = Random(77)
        for (y in 0 until size) {
            for (x in 0 until size) {
                // Subtle gritty dirt / gravel noise + slight longitudinal tire rut streaks
                val streak = (sin(x * 0.22f) * 10f).toInt()
                val grain = rng.nextInt(-24, 24)
                val v = (224 + streak + grain).coerceIn(168, 255)
                pixels[y * size + x] = (0xFF shl 24) or (v shl 16) or ((v - 4).coerceAtLeast(150) shl 8) or (v - 10).coerceAtLeast(140)
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return ids[0]
    }

    private fun createProgram(vs: String, fs: String): Int {
        val vsh = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fsh = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vsh)
        GLES20.glAttachShader(p, fsh)
        GLES20.glLinkProgram(p)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    companion object {
        private const val SKY_VS = """
            attribute vec2 aPos;
            attribute vec3 aColor;
            varying vec3 vColor;
            void main() {
                vColor = aColor;
                gl_Position = vec4(aPos, 0.999, 1.0);
            }
        """
        private const val SKY_FS = """
            precision mediump float;
            varying vec3 vColor;
            void main() {
                gl_FragColor = vec4(vColor, 1.0);
            }
        """
        private const val WORLD_VS = """
            uniform mat4 uMvp;
            uniform vec3 uCamPos;
            attribute vec3 aPos;
            attribute vec3 aColor;
            attribute vec2 aUv;
            varying vec3 vColor;
            varying vec2 vUv;
            varying float vDist;
            void main() {
                vColor = aColor;
                vUv = aUv;
                vDist = length(aPos - uCamPos);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """
        private const val WORLD_FS = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec3 uFogColor;
            uniform float uFogNear;
            uniform float uFogFar;
            varying vec3 vColor;
            varying vec2 vUv;
            varying float vDist;
            void main() {
                vec3 tex = texture2D(uTex, vUv).rgb;
                vec3 lit = vColor * tex;
                float f = clamp((vDist - uFogNear) / max(1.0, (uFogFar - uFogNear)), 0.0, 1.0);
                gl_FragColor = vec4(mix(lit, uFogColor, f), 1.0);
            }
        """
    }
}
