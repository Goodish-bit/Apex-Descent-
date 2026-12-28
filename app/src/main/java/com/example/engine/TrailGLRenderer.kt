package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.domain.ControlInput
import com.example.domain.CourseBiome
import com.example.domain.GraphicsQuality
import com.example.domain.PhysicsSnapshot
import com.example.domain.SurfaceType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Multi-pass OpenGL ES 3.0 / 2.0 3D renderer for Apex Descent featuring:
 *  1. Half-res mirrored-camera planar reflection pass (wet trail puddles, asphalt & bike clear coat)
 *  2. Atmospheric sky dome with Rayleigh/Mie glow, sun disc, and drifting cloud bands
 *  3. Cook-Torrance PBR terrain ribbon with mipmapped procedural albedo/normal/ORM maps & clear coat
 *  4. Procedural hardware instancing (GLES 3.0 glDrawArraysInstanced) for trees, boulders,
 *     urban buildings (with lit emissive windows), stakes, and swaying edge grass tufts
 *     (+ clean batched GLES 2.0 fallback if ES 3.0 is unavailable)
 *  5. Overhead race gates with emissive light bars & additive 3D volumetric spotlight cones
 *  6. True articulated 3D first-person downhill MTB cockpit (steering, fork compression,
 *     brake lever pull, spinning knobby wheel + glowing rotor, clear-coat paint, Kashima stanchions,
 *     and emissive cockpit headlamp/LEDs)
 *  7. Post-processing: bright-pass + radial volumetric god-rays, separable Gaussian bloom blur,
 *     ACES filmic tone mapping, biome color grading, vignette & high-speed chromatic aberration
 */
class TrailGLRenderer(
    private val spline: CourseSpline,
    private val physics: PhysicsEngine,
    private val quality: GraphicsQuality,
    private val previewOnly: Boolean = false,
    private val onSnapshot: (PhysicsSnapshot) -> Unit = {},
    private val onAudioEvents: (AudioEvents) -> Unit = {},
    private val framePaintColor: FloatArray = floatArrayOf(0.86f, 0.22f, 0.14f),
    private val gloveColor: FloatArray = floatArrayOf(0.88f, 0.80f, 0.66f),
    private val jerseyColor: FloatArray = floatArrayOf(0.88f, 0.20f, 0.12f),
    private val forkLevel: Int = 1,
    private val useEs3: Boolean = false
) : GLSurfaceView.Renderer {

    @Volatile var currentInput: ControlInput = ControlInput()
    @Volatile var isPaused: Boolean = false

    private val visuals = BiomePalette.forBiome(spline.spec.biome)
    private val isUrban = spline.spec.biome == CourseBiome.URBAN_COASTAL || spline.spec.biome == CourseBiome.OLD_TOWN_URBAN
    private val stanchionColor = if (forkLevel >= 3) floatArrayOf(0.85f, 0.66f, 0.23f) else floatArrayOf(0.16f, 0.15f, 0.15f)

    // Sub-systems
    private val textures = ProceduralPBRTextures()
    private val propLibrary = PropMeshLibrary()
    private val bikeMeshes = Bike3DMeshBuilder()
    private val postProcess = PostProcessPipeline()

    // Matrices
    private val projMatrix = FloatArray(16)
    private val bikeProjMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val invViewProjMatrix = FloatArray(16)
    private val reflViewMatrix = FloatArray(16)
    private val reflVpMatrix = FloatArray(16)
    private val invReflVpMatrix = FloatArray(16)
    private val bikeBaseMat = FloatArray(16)
    private val partMat = FloatArray(16)
    private val leftMv = FloatArray(16)
    private val rightMv = FloatArray(16)
    private val forkMv = FloatArray(16)
    private val wheelMv = FloatArray(16)
    private val tmpVec4 = FloatArray(4)
    private val sunDirView = FloatArray(4)

    // Shader programs
    private var skyProg = 0
    private var worldProg = 0
    private var instProg = 0
    private var bikeProg = 0
    private var volConeProg = 0
    private var instancingActive = false

    // Sky locs
    private var skPos = 0; private var skInvVp = 0; private var skTop = 0; private var skHor = 0
    private var skFog = 0; private var skSunDir = 0; private var skSunCol = 0; private var skTime = 0

    // World PBR locs
    private var wPos = 0; private var wNorm = 0; private var wCol = 0; private var wUv = 0; private var wMat = 0
    private var wMvp = 0; private var wCamPos = 0; private var wAlbedo = 0; private var wNormal = 0
    private var wOrm = 0; private var wRefl = 0; private var wSunDir = 0; private var wSunCol = 0
    private var wAmbSky = 0; private var wAmbGnd = 0; private var wFogCol = 0; private var wFogNear = 0
    private var wFogFar = 0; private var wWet = 0; private var wReflOn = 0

    // Instanced ES3 locs
    private var iMvp = 0; private var iCamPos = 0; private var iTime = 0
    private var iAlbedo = 0; private var iNormal = 0; private var iColA = 0; private var iColB = 0
    private var iEmissive = 0; private var iSunDir = 0; private var iSunCol = 0
    private var iAmbSky = 0; private var iAmbGnd = 0; private var iFogCol = 0
    private var iFogNear = 0; private var iFogFar = 0; private var iUseWin = 0

    // Bike 3D PBR locs
    private var bPos = 0; private var bNorm = 0; private var bUv = 0; private var bMatId = 0
    private var bProj = 0; private var bMv = 0; private var bAlbedo = 0; private var bNormal = 0
    private var bRefl = 0; private var bSunDir = 0; private var bSunCol = 0
    private var bAmbSky = 0; private var bAmbGnd = 0; private var bFrameCol = 0
    private var bStanchCol = 0; private var bGloveCol = 0; private var bJerseyCol = 0
    private var bEmissive = 0; private var bBrakeHeat = 0; private var bReflOn = 0

    // Volumetric gate cones locs
    private var vcPos = 0; private var vcAlpha = 0; private var vcMvp = 0; private var vcCol = 0

    // Dynamic world batch buffer: pos3 + norm3 + col3 + uv2 + mat1 = 12 floats/vertex
    private val maxWorldVerts = 40000
    private val worldStride = 12
    private val worldData = FloatArray(maxWorldVerts * worldStride)
    private val worldBuf: FloatBuffer = ByteBuffer.allocateDirect(worldData.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var worldVertCount = 0

    // Dynamic volumetric cone buffer: pos3 + alpha1 = 4 floats/vertex
    private val maxConeVerts = 1200
    private val coneData = FloatArray(maxConeVerts * 4)
    private val coneBuf: FloatBuffer = ByteBuffer.allocateDirect(coneData.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var coneVertCount = 0

    // Runtime state
    private var width = 1280
    private var height = 720
    private var lastFrameNs = 0L
    private var elapsedTimeSec = 0f
    private var previewTime = 0f
    private var lastReportMs = 0L
    private var brakeHeat = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(visuals.fogColor[0], visuals.fogColor[1], visuals.fogColor[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        textures.initialize(isUrban)
        bikeMeshes.build()
        postProcess.initialize()

        skyProg = PBRShaders.createProgram(PBRShaders.SKY_VS, PBRShaders.SKY_FS, "Sky")
        skPos = GLES20.glGetAttribLocation(skyProg, "aPos")
        skInvVp = GLES20.glGetUniformLocation(skyProg, "uInvViewProj")
        skTop = GLES20.glGetUniformLocation(skyProg, "uSkyTop")
        skHor = GLES20.glGetUniformLocation(skyProg, "uSkyHorizon")
        skFog = GLES20.glGetUniformLocation(skyProg, "uFogColor")
        skSunDir = GLES20.glGetUniformLocation(skyProg, "uSunDir")
        skSunCol = GLES20.glGetUniformLocation(skyProg, "uSunColor")
        skTime = GLES20.glGetUniformLocation(skyProg, "uTime")

        worldProg = PBRShaders.createProgram(PBRShaders.WORLD_VS, PBRShaders.WORLD_FS, "WorldPBR")
        wPos = GLES20.glGetAttribLocation(worldProg, "aPos")
        wNorm = GLES20.glGetAttribLocation(worldProg, "aNormal")
        wCol = GLES20.glGetAttribLocation(worldProg, "aColor")
        wUv = GLES20.glGetAttribLocation(worldProg, "aUv")
        wMat = GLES20.glGetAttribLocation(worldProg, "aMat")
        wMvp = GLES20.glGetUniformLocation(worldProg, "uMvp")
        wCamPos = GLES20.glGetUniformLocation(worldProg, "uCamPos")
        wAlbedo = GLES20.glGetUniformLocation(worldProg, "uAlbedoTex")
        wNormal = GLES20.glGetUniformLocation(worldProg, "uNormalTex")
        wOrm = GLES20.glGetUniformLocation(worldProg, "uOrmTex")
        wRefl = GLES20.glGetUniformLocation(worldProg, "uReflectTex")
        wSunDir = GLES20.glGetUniformLocation(worldProg, "uSunDir")
        wSunCol = GLES20.glGetUniformLocation(worldProg, "uSunColor")
        wAmbSky = GLES20.glGetUniformLocation(worldProg, "uAmbientSky")
        wAmbGnd = GLES20.glGetUniformLocation(worldProg, "uAmbientGround")
        wFogCol = GLES20.glGetUniformLocation(worldProg, "uFogColor")
        wFogNear = GLES20.glGetUniformLocation(worldProg, "uFogNear")
        wFogFar = GLES20.glGetUniformLocation(worldProg, "uFogFar")
        wWet = GLES20.glGetUniformLocation(worldProg, "uWetness")
        wReflOn = GLES20.glGetUniformLocation(worldProg, "uReflectEnabled")

        bikeProg = PBRShaders.createProgram(PBRShaders.BIKE_VS, PBRShaders.BIKE_FS, "Bike3D")
        bPos = GLES20.glGetAttribLocation(bikeProg, "aPos")
        bNorm = GLES20.glGetAttribLocation(bikeProg, "aNormal")
        bUv = GLES20.glGetAttribLocation(bikeProg, "aUv")
        bMatId = GLES20.glGetAttribLocation(bikeProg, "aMatId")
        bProj = GLES20.glGetUniformLocation(bikeProg, "uProj")
        bMv = GLES20.glGetUniformLocation(bikeProg, "uModelView")
        bAlbedo = GLES20.glGetUniformLocation(bikeProg, "uBikeAlbedo")
        bNormal = GLES20.glGetUniformLocation(bikeProg, "uBikeNormal")
        bRefl = GLES20.glGetUniformLocation(bikeProg, "uReflectTex")
        bSunDir = GLES20.glGetUniformLocation(bikeProg, "uSunDirView")
        bSunCol = GLES20.glGetUniformLocation(bikeProg, "uSunColor")
        bAmbSky = GLES20.glGetUniformLocation(bikeProg, "uAmbientSky")
        bAmbGnd = GLES20.glGetUniformLocation(bikeProg, "uAmbientGround")
        bFrameCol = GLES20.glGetUniformLocation(bikeProg, "uFrameColor")
        bStanchCol = GLES20.glGetUniformLocation(bikeProg, "uStanchionColor")
        bGloveCol = GLES20.glGetUniformLocation(bikeProg, "uGloveColor")
        bJerseyCol = GLES20.glGetUniformLocation(bikeProg, "uJerseyColor")
        bEmissive = GLES20.glGetUniformLocation(bikeProg, "uEmissiveAccent")
        bBrakeHeat = GLES20.glGetUniformLocation(bikeProg, "uBrakeHeat")
        bReflOn = GLES20.glGetUniformLocation(bikeProg, "uReflectEnabled")

        volConeProg = PBRShaders.createProgram(PBRShaders.VOL_CONE_VS, PBRShaders.VOL_CONE_FS, "VolCone")
        vcPos = GLES20.glGetAttribLocation(volConeProg, "aPos")
        vcAlpha = GLES20.glGetAttribLocation(volConeProg, "aAlpha")
        vcMvp = GLES20.glGetUniformLocation(volConeProg, "uMvp")
        vcCol = GLES20.glGetUniformLocation(volConeProg, "uColor")

        // Enable real GLES 3.0 hardware instancing when device supports ES 3.0
        instancingActive = false
        if (useEs3) {
            val versionStr = GLES20.glGetString(GLES20.GL_VERSION) ?: ""
            if (versionStr.contains("3.")) {
                instProg = PBRShaders.createProgram(PBRShaders.INSTANCED_ES3_VS, PBRShaders.INSTANCED_ES3_FS, "InstancedES3")
                if (instProg != 0) {
                    propLibrary.initialize()
                    iMvp = GLES20.glGetUniformLocation(instProg, "uMvp")
                    iCamPos = GLES20.glGetUniformLocation(instProg, "uCamPos")
                    iTime = GLES20.glGetUniformLocation(instProg, "uTime")
                    iAlbedo = GLES20.glGetUniformLocation(instProg, "uAlbedoTex")
                    iNormal = GLES20.glGetUniformLocation(instProg, "uNormalTex")
                    iColA = GLES20.glGetUniformLocation(instProg, "uBaseColorA")
                    iColB = GLES20.glGetUniformLocation(instProg, "uBaseColorB")
                    iEmissive = GLES20.glGetUniformLocation(instProg, "uEmissiveColor")
                    iSunDir = GLES20.glGetUniformLocation(instProg, "uSunDir")
                    iSunCol = GLES20.glGetUniformLocation(instProg, "uSunColor")
                    iAmbSky = GLES20.glGetUniformLocation(instProg, "uAmbientSky")
                    iAmbGnd = GLES20.glGetUniformLocation(instProg, "uAmbientGround")
                    iFogCol = GLES20.glGetUniformLocation(instProg, "uFogColor")
                    iFogNear = GLES20.glGetUniformLocation(instProg, "uFogNear")
                    iFogFar = GLES20.glGetUniformLocation(instProg, "uFogFar")
                    iUseWin = GLES20.glGetUniformLocation(instProg, "uUseWindows")
                    instancingActive = true
                }
            }
        }

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        this.width = width.coerceAtLeast(1)
        this.height = height.coerceAtLeast(1)
        postProcess.resize(this.width, this.height, quality)
        GLES20.glViewport(0, 0, this.width, this.height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = nowNs
        elapsedTimeSec += dt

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

        val targetHeat = if (snap.isBraking && snap.speedKmh > 18f) 1f else 0f
        brakeHeat += (targetHeat - brakeHeat) * (dt * 4.5f).coerceIn(0f, 1f)

        val nowMs = nowNs / 1_000_000L
        if (!previewOnly && (nowMs - lastReportMs >= 16L || snap.finished)) {
            lastReportMs = nowMs
            onSnapshot(snap)
        }

        // Camera matrices
        val aspect = width.toFloat() / height.toFloat()
        val speedNorm = (snap.speedKmh / 75f).coerceIn(0f, 1f)
        val fov = 68f + speedNorm * 19f
        val drawDist = quality.drawSegments * spline.stepMeters
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.35f, drawDist + 45f)
        Matrix.perspectiveM(bikeProjMatrix, 0, 56f, aspect, 0.08f, 6.0f)

        val upX = sin(snap.rollAngle)
        val upY = cos(snap.rollAngle)
        Matrix.setLookAtM(
            viewMatrix, 0,
            snap.cameraX, snap.cameraY, snap.cameraZ,
            snap.lookX, snap.lookY, snap.lookZ,
            upX, upY, 0f
        )
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invViewProjMatrix, 0, viewProjMatrix, 0)

        // Transform sun direction into view space for realistic bike cockpit lighting
        tmpVec4[0] = visuals.sunDir[0]; tmpVec4[1] = visuals.sunDir[1]; tmpVec4[2] = visuals.sunDir[2]; tmpVec4[3] = 0f
        Matrix.multiplyMV(sunDirView, 0, viewMatrix, 0, tmpVec4, 0)

        // Build terrain & gate batch (reused for both reflection & main pass!)
        worldVertCount = 0
        coneVertCount = 0
        buildTerrainRibbon(snap.distanceMeters)
        buildGatesAndVolumetricCones(snap.distanceMeters)
        if (!instancingActive) {
            buildFallbackProps(snap.distanceMeters)
        }

        // Upload dynamic world buffer once
        if (worldVertCount > 0) {
            worldBuf.position(0)
            worldBuf.put(worldData, 0, worldVertCount * worldStride)
            worldBuf.position(0)
        }

        // Compute sun screen position for volumetric god-rays
        val sunFarX = snap.cameraX + visuals.sunDir[0] * 120f
        val sunFarY = snap.cameraY + visuals.sunDir[1] * 120f
        val sunFarZ = snap.cameraZ + visuals.sunDir[2] * 120f
        tmpVec4[0] = sunFarX; tmpVec4[1] = sunFarY; tmpVec4[2] = sunFarZ; tmpVec4[3] = 1f
        Matrix.multiplyMV(tmpVec4, 0, viewProjMatrix, 0, tmpVec4, 0)
        val sunScreenX: Float
        val sunScreenY: Float
        if (tmpVec4[3] > 0.01f) {
            sunScreenX = (tmpVec4[0] / tmpVec4[3]) * 0.5f + 0.5f
            sunScreenY = (tmpVec4[1] / tmpVec4[3]) * 0.5f + 0.5f
        } else {
            sunScreenX = 0.5f
            sunScreenY = 1.6f
        }

        val reflTarget = postProcess.reflectionTarget
        val reflAvailable = reflTarget != null && postProcess.isReady

        // -----------------------------------------------------------------
        // PASS 1: Half-res Planar Reflection Pass (mirrored camera across ground)
        // -----------------------------------------------------------------
        if (reflAvailable && reflTarget != null) {
            val groundY = spline.sampleAt(snap.distanceMeters).y
            val mirCamY = 2f * groundY - snap.cameraY
            val mirLookY = 2f * groundY - snap.lookY
            Matrix.setLookAtM(
                reflViewMatrix, 0,
                snap.cameraX, mirCamY, snap.cameraZ,
                snap.lookX, mirLookY, snap.lookZ,
                -upX, upY, 0f
            )
            Matrix.multiplyMM(reflVpMatrix, 0, projMatrix, 0, reflViewMatrix, 0)
            Matrix.invertM(invReflVpMatrix, 0, reflVpMatrix, 0)

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, reflTarget.fbo)
            GLES20.glViewport(0, 0, reflTarget.width, reflTarget.height)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            drawSky(invReflVpMatrix)
            if (instancingActive) {
                drawInstancedProps(reflVpMatrix, snap.cameraX, mirCamY, snap.cameraZ, drawDist, snap.distanceMeters, isReflection = true)
            }
        }

        // -----------------------------------------------------------------
        // PASS 2: Main 3D Scene Pass (into sceneFbo when post-processing ready)
        // -----------------------------------------------------------------
        val sceneTarget = postProcess.sceneTarget
        if (postProcess.isReady && sceneTarget != null) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneTarget.fbo)
            GLES20.glViewport(0, 0, sceneTarget.width, sceneTarget.height)
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, width, height)
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Sky dome + sun + clouds
        drawSky(invViewProjMatrix)

        // Terrain PBR + clear coat puddles + planar reflections + overhead gates
        if (worldVertCount > 0) {
            drawWorldBatch(
                mvp = viewProjMatrix,
                camX = snap.cameraX, camY = snap.cameraY, camZ = snap.cameraZ,
                drawDist = drawDist,
                reflTex = reflTarget?.colorTex ?: 0,
                reflEnabled = reflAvailable
            )
        }

        // Hardware-instanced trees, boulders, urban buildings, stakes & swaying edge grass tufts
        if (instancingActive) {
            drawInstancedProps(viewProjMatrix, snap.cameraX, snap.cameraY, snap.cameraZ, drawDist, snap.distanceMeters, isReflection = false)
        }

        // Additive 3D volumetric spotlight cones descending from gates
        if (coneVertCount > 0) {
            drawVolumetricCones(viewProjMatrix)
        }

        // True 3D First-Person Bike Cockpit (hidden only in Briefing preview flythrough)
        if (!previewOnly) {
            drawBike3DCockpit(snap, reflTarget?.colorTex ?: 0, reflAvailable)
        }

        // -----------------------------------------------------------------
        // PASS 3-5: Bloom + Volumetric God-Rays + ACES Color Grading Composite
        // -----------------------------------------------------------------
        if (postProcess.isReady) {
            val blurPasses = when (quality) {
                GraphicsQuality.PERFORMANCE -> 1
                GraphicsQuality.BALANCED -> 2
                GraphicsQuality.ULTRA -> 3
            }
            postProcess.runPostProcess(
                screenW = width,
                screenH = height,
                visuals = visuals,
                sunScreenX = sunScreenX,
                sunScreenY = sunScreenY,
                speedNorm = speedNorm,
                blurPasses = blurPasses
            )
        }
    }

    private fun drawSky(invVp: FloatArray) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(skyProg)
        GLES20.glUniformMatrix4fv(skInvVp, 1, false, invVp, 0)
        GLES20.glUniform3fv(skTop, 1, visuals.skyTop, 0)
        GLES20.glUniform3fv(skHor, 1, visuals.skyHorizon, 0)
        GLES20.glUniform3fv(skFog, 1, visuals.fogColor, 0)
        GLES20.glUniform3fv(skSunDir, 1, visuals.sunDir, 0)
        GLES20.glUniform3fv(skSunCol, 1, visuals.sunColor, 0)
        GLES20.glUniform1f(skTime, elapsedTimeSec)
        postProcess.quadBuffer.position(0)
        GLES20.glVertexAttribPointer(skPos, 2, GLES20.GL_FLOAT, false, 0, postProcess.quadBuffer)
        GLES20.glEnableVertexAttribArray(skPos)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(skPos)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun drawWorldBatch(
        mvp: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        drawDist: Float,
        reflTex: Int,
        reflEnabled: Boolean
    ) {
        GLES20.glUseProgram(worldProg)
        GLES20.glUniformMatrix4fv(wMvp, 1, false, mvp, 0)
        GLES20.glUniform3f(wCamPos, camX, camY, camZ)
        GLES20.glUniform3fv(wSunDir, 1, visuals.sunDir, 0)
        GLES20.glUniform3fv(wSunCol, 1, visuals.sunColor, 0)
        GLES20.glUniform3fv(wAmbSky, 1, visuals.ambientSky, 0)
        GLES20.glUniform3fv(wAmbGnd, 1, visuals.ambientGround, 0)
        GLES20.glUniform3fv(wFogCol, 1, visuals.fogColor, 0)
        GLES20.glUniform1f(wFogNear, drawDist * 0.28f)
        GLES20.glUniform1f(wFogFar, drawDist * 0.94f)
        GLES20.glUniform1f(wWet, visuals.wetness)
        GLES20.glUniform1f(wReflOn, if (reflEnabled && reflTex != 0) 1f else 0f)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.terrainAlbedo)
        GLES20.glUniform1i(wAlbedo, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.terrainNormal)
        GLES20.glUniform1i(wNormal, 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.terrainOrm)
        GLES20.glUniform1i(wOrm, 2)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (reflTex != 0) reflTex else textures.terrainAlbedo)
        GLES20.glUniform1i(wRefl, 3)

        val strideBytes = worldStride * 4
        worldBuf.position(0)
        GLES20.glVertexAttribPointer(wPos, 3, GLES20.GL_FLOAT, false, strideBytes, worldBuf)
        GLES20.glEnableVertexAttribArray(wPos)
        worldBuf.position(3)
        GLES20.glVertexAttribPointer(wNorm, 3, GLES20.GL_FLOAT, false, strideBytes, worldBuf)
        GLES20.glEnableVertexAttribArray(wNorm)
        worldBuf.position(6)
        GLES20.glVertexAttribPointer(wCol, 3, GLES20.GL_FLOAT, false, strideBytes, worldBuf)
        GLES20.glEnableVertexAttribArray(wCol)
        worldBuf.position(9)
        GLES20.glVertexAttribPointer(wUv, 2, GLES20.GL_FLOAT, false, strideBytes, worldBuf)
        GLES20.glEnableVertexAttribArray(wUv)
        worldBuf.position(11)
        GLES20.glVertexAttribPointer(wMat, 1, GLES20.GL_FLOAT, false, strideBytes, worldBuf)
        GLES20.glEnableVertexAttribArray(wMat)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, worldVertCount)

        GLES20.glDisableVertexAttribArray(wPos)
        GLES20.glDisableVertexAttribArray(wNorm)
        GLES20.glDisableVertexAttribArray(wCol)
        GLES20.glDisableVertexAttribArray(wUv)
        GLES20.glDisableVertexAttribArray(wMat)
    }

    private fun drawInstancedProps(
        mvp: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        drawDist: Float,
        camS: Float,
        isReflection: Boolean
    ) {
        val minS = camS - 8f
        val maxS = camS + drawDist * (if (isReflection) 0.65f else 1.0f)

        GLES20.glUseProgram(instProg)
        GLES20.glUniformMatrix4fv(iMvp, 1, false, mvp, 0)
        GLES20.glUniform3f(iCamPos, camX, camY, camZ)
        GLES20.glUniform1f(iTime, elapsedTimeSec)
        GLES20.glUniform3fv(iSunDir, 1, visuals.sunDir, 0)
        GLES20.glUniform3fv(iSunCol, 1, visuals.sunColor, 0)
        GLES20.glUniform3fv(iAmbSky, 1, visuals.ambientSky, 0)
        GLES20.glUniform3fv(iAmbGnd, 1, visuals.ambientGround, 0)
        GLES20.glUniform3fv(iFogCol, 1, visuals.fogColor, 0)
        GLES20.glUniform1f(iFogNear, drawDist * 0.28f)
        GLES20.glUniform1f(iFogFar, drawDist * 0.94f)
        GLES20.glUniform3fv(iEmissive, 1, visuals.emissiveAccent, 0)

        // Bind PBR terrain detail maps by default
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.terrainAlbedo)
        GLES20.glUniform1i(iAlbedo, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.terrainNormal)
        GLES20.glUniform1i(iNormal, 1)

        // 1. Pine Trees
        propLibrary.beginBatch()
        var idx = 0
        val stride = if (isReflection) (quality.propStride * 2) else quality.propStride
        for (p in spline.props) {
            if (p.kind != PropKind.PINE_TREE || p.distanceS < minS || p.distanceS > maxS) continue
            if ((idx++ % stride) != 0) continue
            propLibrary.pushInstance(p.x, p.y, p.z, p.scaleX * 1.15f, p.yawRad, p.scaleY, p.colorTint, 0f)
        }
        GLES20.glUniform3f(iColA, 0.28f, 0.19f, 0.12f)
        GLES20.glUniform3fv(iColB, 1, visuals.treeColor, 0)
        GLES20.glUniform1f(iUseWin, 0f)
        propLibrary.drawInstancedEs3(propLibrary.treeMesh)

        // 2. Boulders & On-Track Obstacle Rocks
        propLibrary.beginBatch()
        idx = 0
        for (p in spline.props) {
            if (p.distanceS < minS || p.distanceS > maxS) continue
            if (p.kind == PropKind.BOULDER) {
                if ((idx++ % stride) != 0) continue
                propLibrary.pushInstance(p.x, p.y, p.z, p.scaleX * 1.15f, p.yawRad, p.scaleY * 1.2f, p.colorTint, 2f)
            } else if (p.kind == PropKind.OBSTACLE_ROCK && !isReflection) {
                propLibrary.pushInstance(p.x, p.y, p.z, p.scaleX * 1.15f, p.yawRad, p.scaleY * 1.25f, 1.0f, 2f)
            }
        }
        GLES20.glUniform3fv(iColA, 1, visuals.rockColor, 0)
        GLES20.glUniform3fv(iColB, 1, visuals.rockColor, 0)
        propLibrary.drawInstancedEs3(propLibrary.boulderMesh)

        // 3. Urban Buildings (with procedural lit emissive windows!)
        if (isUrban) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.urbanAlbedo)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.urbanNormal)
            propLibrary.beginBatch()
            for (p in spline.props) {
                if (p.kind != PropKind.URBAN_BUILDING || p.distanceS < minS || p.distanceS > maxS) continue
                propLibrary.pushInstance(p.x, p.y, p.z, p.scaleX * 1.18f, p.yawRad, p.scaleY, p.colorTint, 2f)
            }
            val bc = visuals.buildingColors.first()
            GLES20.glUniform3fv(iColA, 1, bc, 0)
            GLES20.glUniform3f(iColB, 0.56f, 0.26f, 0.18f)
            GLES20.glUniform1f(iUseWin, 1f)
            propLibrary.drawInstancedEs3(propLibrary.buildingMesh)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.terrainAlbedo)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.terrainNormal)
            GLES20.glUniform1f(iUseWin, 0f)
        }

        // 4. Racing Stakes with emissive reflector caps (skip in reflection pass)
        if (!isReflection) {
            propLibrary.beginBatch()
            for (p in spline.props) {
                if (p.distanceS < minS || p.distanceS > maxS) continue
                if (p.kind == PropKind.STAKE_LEFT || p.kind == PropKind.STAKE_RIGHT) {
                    val isRed = p.colorTint > 0.5f
                    propLibrary.pushInstance(
                        p.x, p.y, p.z, p.scaleX, p.yawRad, p.scaleY,
                        if (isRed) 0.9f else 0.35f,
                        if (isRed) 2.2f else 0.5f
                    )
                }
            }
            GLES20.glUniform3f(iColA, 0.90f, 0.87f, 0.80f)
            GLES20.glUniform3f(iColB, 0.96f, 0.24f, 0.12f)
            propLibrary.drawInstancedEs3(propLibrary.stakeMesh)

            // 5. Dense Procedural Edge Grass Tufts (swaying in the wind!)
            if (!isUrban && quality != GraphicsQuality.PERFORMANCE) {
                propLibrary.beginBatch()
                val startIdx = ((camS / spline.stepMeters).toInt() - 2).coerceAtLeast(0)
                val endIdx = (startIdx + quality.drawSegments / 2 + 8).coerceAtMost(spline.samples.size - 1)
                for (i in startIdx..endIdx) {
                    val s = spline.samples[i]
                    for (side in -1..1 step 2) {
                        val h = ((i * 31 + side * 17) and 1023) / 1023f
                        val edgeOff = s.halfWidth + 0.55f + h * 1.45f
                        val sc = 0.55f + (h * 0.65f)
                        propLibrary.pushInstance(
                            s.x + s.rightX * side * edgeOff,
                            s.y - 0.18f,
                            s.z + s.rightZ * side * edgeOff,
                            sc * 0.9f,
                            h * 6.28f,
                            sc * 1.1f,
                            0.72f + h * 0.3f,
                            0.8f
                        )
                    }
                }
                GLES20.glUniform3fv(iColA, 1, visuals.grassSide, 0)
                GLES20.glUniform3f(iColB, visuals.grassSide[0] * 1.25f, visuals.grassSide[1] * 1.28f, visuals.grassSide[2] * 0.95f)
                propLibrary.drawInstancedEs3(propLibrary.grassMesh)
            }
        }
    }

    private fun drawVolumetricCones(mvp: FloatArray) {
        coneBuf.position(0)
        coneBuf.put(coneData, 0, coneVertCount * 4)
        coneBuf.position(0)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        GLES20.glUseProgram(volConeProg)
        GLES20.glUniformMatrix4fv(vcMvp, 1, false, mvp, 0)
        GLES20.glUniform3fv(vcCol, 1, visuals.emissiveAccent, 0)

        coneBuf.position(0)
        GLES20.glVertexAttribPointer(vcPos, 3, GLES20.GL_FLOAT, false, 16, coneBuf)
        GLES20.glEnableVertexAttribArray(vcPos)
        coneBuf.position(3)
        GLES20.glVertexAttribPointer(vcAlpha, 1, GLES20.GL_FLOAT, false, 16, coneBuf)
        GLES20.glEnableVertexAttribArray(vcAlpha)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coneVertCount)

        GLES20.glDisableVertexAttribArray(vcPos)
        GLES20.glDisableVertexAttribArray(vcAlpha)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawBike3DCockpit(snap: PhysicsSnapshot, reflTex: Int, reflEnabled: Boolean) {
        // Clear depth so the 3D bike never clips into uphill terrain/walls!
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        GLES20.glUseProgram(bikeProg)
        GLES20.glUniformMatrix4fv(bProj, 1, false, bikeProjMatrix, 0)
        GLES20.glUniform3f(bSunDir, sunDirView[0], sunDirView[1], sunDirView[2])
        GLES20.glUniform3fv(bSunCol, 1, visuals.sunColor, 0)
        GLES20.glUniform3fv(bAmbSky, 1, visuals.ambientSky, 0)
        GLES20.glUniform3fv(bAmbGnd, 1, visuals.ambientGround, 0)
        GLES20.glUniform3fv(bFrameCol, 1, framePaintColor, 0)
        GLES20.glUniform3fv(bStanchCol, 1, stanchionColor, 0)
        GLES20.glUniform3fv(bGloveCol, 1, gloveColor, 0)
        GLES20.glUniform3fv(bJerseyCol, 1, jerseyColor, 0)
        GLES20.glUniform3fv(bEmissive, 1, visuals.emissiveAccent, 0)
        GLES20.glUniform1f(bBrakeHeat, brakeHeat)
        GLES20.glUniform1f(bReflOn, if (reflEnabled && reflTex != 0) 1f else 0f)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.bikeAlbedo)
        GLES20.glUniform1i(bAlbedo, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.bikeNormal)
        GLES20.glUniform1i(bNormal, 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (reflTex != 0) reflTex else textures.bikeAlbedo)
        GLES20.glUniform1i(bRefl, 2)

        // Base cockpit transform: natural FPV view angle + pedal sway + steering yaw/roll + fork dive
        val pedalSwayX = if (snap.isPedaling) sin(snap.elapsedMs * 0.015f) * 0.018f else 0f
        val pedalBobY = if (snap.isPedaling) cos(snap.elapsedMs * 0.030f) * 0.009f else 0f
        val forkDropY = -snap.forkCompression * 0.068f
        val steerYawDeg = -snap.steerAngle * 14f
        val leanRollDeg = -snap.rollAngle * 14f - snap.steerAngle * 5f
        val pitchDeg = -17f + snap.forkCompression * 5.5f + (if (snap.isAirborne) 4.5f else 0f)

        Matrix.setIdentityM(bikeBaseMat, 0)
        Matrix.translateM(bikeBaseMat, 0, pedalSwayX, -0.255f + forkDropY + pedalBobY, -0.60f)
        Matrix.rotateM(bikeBaseMat, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(bikeBaseMat, 0, leanRollDeg, 0f, 0f, 1f)
        Matrix.rotateM(bikeBaseMat, 0, steerYawDeg, 0f, 1f, 0f)

        // 1. Handlebar + stem + upper crown + Kashima stanchions + headlamp + cables + hands/forearms
        drawBikeMesh(bikeMeshes.barAssembly, bikeBaseMat)

        // 2. Pivoting brake levers (pull inward on brake)
        val leverDeg = if (snap.isBraking) 18f else 0f
        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, -bikeMeshes.leverPivotX, bikeMeshes.leverPivotY, bikeMeshes.leverPivotZ)
        Matrix.rotateM(partMat, 0, leverDeg, 0f, 1f, 0f)
        Matrix.multiplyMM(leftMv, 0, bikeBaseMat, 0, partMat, 0)
        drawBikeMesh(bikeMeshes.leftLever, leftMv)

        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, bikeMeshes.leverPivotX, bikeMeshes.leverPivotY, bikeMeshes.leverPivotZ)
        Matrix.rotateM(partMat, 0, -leverDeg, 0f, 1f, 0f)
        Matrix.multiplyMM(rightMv, 0, bikeBaseMat, 0, partMat, 0)
        drawBikeMesh(bikeMeshes.rightLever, rightMv)

        // 3. Lower fork legs + clear-coat mudguard fender (compresses slightly relative to upper stanchions!)
        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, 0f, snap.forkCompression * 0.095f, snap.forkCompression * 0.042f)
        Matrix.multiplyMM(forkMv, 0, bikeBaseMat, 0, partMat, 0)
        drawBikeMesh(bikeMeshes.lowerForkAssembly, forkMv)

        // 4. Spinning 3D front wheel + knobby tire + spokes + disc brake rotor
        val wheelDeg = (-snap.wheelRotation * 57.2958f) % 360f
        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, 0f, bikeMeshes.wheelCenterY, bikeMeshes.wheelCenterZ)
        Matrix.rotateM(partMat, 0, wheelDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(wheelMv, 0, forkMv, 0, partMat, 0)
        drawBikeMesh(bikeMeshes.wheelAssembly, wheelMv)
    }

    private fun drawBikeMesh(mesh: Bike3DMeshBuilder.GpuMesh?, mv: FloatArray) {
        if (mesh == null) return
        GLES20.glUniformMatrix4fv(bMv, 1, false, mv, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, mesh.vboId)
        val stride = 9 * 4
        GLES20.glEnableVertexAttribArray(bPos)
        GLES20.glVertexAttribPointer(bPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glEnableVertexAttribArray(bNorm)
        GLES20.glVertexAttribPointer(bNorm, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glEnableVertexAttribArray(bUv)
        GLES20.glVertexAttribPointer(bUv, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)
        GLES20.glEnableVertexAttribArray(bMatId)
        GLES20.glVertexAttribPointer(bMatId, 1, GLES20.GL_FLOAT, false, stride, 8 * 4)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(bPos)
        GLES20.glDisableVertexAttribArray(bNorm)
        GLES20.glDisableVertexAttribArray(bUv)
        GLES20.glDisableVertexAttribArray(bMatId)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun buildTerrainRibbon(camS: Float) {
        val startIdx = ((camS / spline.stepMeters).toInt() - 4).coerceAtLeast(0)
        val endIdx = (startIdx + quality.drawSegments + 4).coerceAtMost(spline.samples.size - 2)
        val embankmentWidth = 22f
        val embankmentDrop = 7.5f

        for (i in startIdx..endIdx) {
            val a = spline.samples[i]
            val b = spline.samples[i + 1]
            val v0 = i * 0.52f
            val v1 = (i + 1) * 0.52f

            val base = when (a.surface) {
                SurfaceType.WOOD_RAMP -> if (a.isJumpLip) floatArrayOf(0.95f, 0.72f, 0.16f) else floatArrayOf(0.46f, 0.34f, 0.22f)
                SurfaceType.MUD -> floatArrayOf(0.24f, 0.17f, 0.12f)
                SurfaceType.ROCK_GARDEN -> visuals.rockColor
                SurfaceType.COBBLESTONE -> floatArrayOf(0.50f, 0.48f, 0.45f)
                SurfaceType.ASPHALT -> floatArrayOf(0.22f, 0.23f, 0.25f)
                else -> visuals.trailBase
            }
            val matFlag = when {
                a.surface == SurfaceType.MUD || a.surface == SurfaceType.ASPHALT -> 3.0f
                a.surface == SurfaceType.WOOD_RAMP && a.isJumpLip -> 2.0f
                else -> 0.2f
            }
            val stripeBoost = if ((i % 2) == 0) 1.0f else 0.92f
            val tr = base[0] * stripeBoost
            val tg = base[1] * stripeBoost
            val tb = base[2] * stripeBoost

            val aBankY = sin(a.bankRad) * a.halfWidth
            val bBankY = sin(b.bankRad) * b.halfWidth
            val alx = a.x - a.rightX * a.halfWidth; val alz = a.z - a.rightZ * a.halfWidth; val aly = a.y + aBankY
            val arx = a.x + a.rightX * a.halfWidth; val arz = a.z + a.rightZ * a.halfWidth; val ary = a.y - aBankY
            val blx = b.x - b.rightX * b.halfWidth; val blz = b.z - b.rightZ * b.halfWidth; val bly = b.y + bBankY
            val brx = b.x + b.rightX * b.halfWidth; val brz = b.z + b.rightZ * b.halfWidth; val bry = b.y - bBankY

            val nLen = sqrt(a.bankRad * a.bankRad + 1f)
            val rnx = -sin(a.bankRad) * a.rightX / nLen
            val rny = 1f / nLen
            val rnz = -sin(a.bankRad) * a.rightZ / nLen

            pushQuad(
                alx, aly, alz, 0f, v0,
                arx, ary, arz, 2.2f, v0,
                brx, bry, brz, 2.2f, v1,
                blx, bly, blz, 0f, v1,
                rnx, rny, rnz, tr, tg, tb, matFlag
            )

            // Jump lip glowing emissive hazard bar
            if (a.isJumpLip && !b.isJumpLip && a.jumpHeight > 0.2f) {
                pushQuad(
                    alx, aly, alz, 0f, 0f,
                    arx, ary, arz, 1f, 0f,
                    arx, ary - a.jumpHeight, arz, 1f, 1f,
                    alx, aly - a.jumpHeight, alz, 0f, 1f,
                    0f, 0f, -1f, 1.0f, 0.28f, 0.12f, 2.0f
                )
            }

            val gr = visuals.grassSide[0] * stripeBoost
            val gg = visuals.grassSide[1] * stripeBoost
            val gb = visuals.grassSide[2] * stripeBoost
            val aolx = a.x - a.rightX * (a.halfWidth + embankmentWidth); val aolz = a.z - a.rightZ * (a.halfWidth + embankmentWidth)
            val bolx = b.x - b.rightX * (b.halfWidth + embankmentWidth); val bolz = b.z - b.rightZ * (b.halfWidth + embankmentWidth)
            pushQuad(
                aolx, a.y - embankmentDrop, aolz, 0f, v0,
                alx, aly, alz, 3.0f, v0,
                blx, bly, blz, 3.0f, v1,
                bolx, b.y - embankmentDrop, bolz, 0f, v1,
                a.rightX * 0.34f, 0.94f, a.rightZ * 0.34f, gr, gg, gb, 0.2f
            )

            val aorx = a.x + a.rightX * (a.halfWidth + embankmentWidth); val aorz = a.z + a.rightZ * (a.halfWidth + embankmentWidth)
            val borx = b.x + b.rightX * (b.halfWidth + embankmentWidth); val borz = b.z + b.rightZ * (b.halfWidth + embankmentWidth)
            pushQuad(
                arx, ary, arz, 0f, v0,
                aorx, a.y - embankmentDrop, aorz, 3.0f, v0,
                borx, b.y - embankmentDrop, borz, 3.0f, v1,
                brx, bry, brz, 0f, v1,
                -a.rightX * 0.34f, 0.94f, -a.rightZ * 0.34f, gr * 0.9f, gg * 0.9f, gb * 0.9f, 0.2f
            )
        }
    }

    private fun buildGatesAndVolumetricCones(camS: Float) {
        val minS = camS - 10f
        val maxS = camS + quality.drawSegments * spline.stepMeters
        for (p in spline.props) {
            if (p.distanceS < minS || p.distanceS > maxS) continue
            if (p.kind != PropKind.START_GATE && p.kind != PropKind.SECTOR_GATE && p.kind != PropKind.FINISH_GATE) continue

            val halfSpan = p.scaleX * 0.5f
            val rx = cos(p.yawRad)
            val rz = -sin(p.yawRad)
            val lx = p.x - rx * halfSpan; val lz = p.z - rz * halfSpan
            val rpx = p.x + rx * halfSpan; val rpz = p.z + rz * halfSpan

            pushBox(lx, p.y, lz, 0.34f, p.scaleY, 0.34f, 0.14f, 0.13f, 0.13f, 3.0f)
            pushBox(rpx, p.y, rpz, 0.34f, p.scaleY, 0.34f, 0.14f, 0.13f, 0.13f, 3.0f)

            val rCol: Float; val gCol: Float; val bCol: Float
            when (p.kind) {
                PropKind.START_GATE -> { rCol = 1.0f; gCol = 0.28f; bCol = 0.12f }
                PropKind.FINISH_GATE -> { rCol = 1.0f; gCol = 0.94f; bCol = 0.78f }
                else -> { rCol = 1.0f; gCol = 0.78f; bCol = 0.22f }
            }
            pushQuad(
                lx, p.y + p.scaleY, lz, 0f, 0f,
                rpx, p.y + p.scaleY, rpz, 1f, 0f,
                rpx, p.y + p.scaleY - 0.92f, rpz, 1f, 1f,
                lx, p.y + p.scaleY - 0.92f, lz, 0f, 1f,
                0f, 0f, -1f, rCol, gCol, bCol, 2.0f
            )

            // 2 volumetric spotlight cones descending from left & right gate lamps
            val lampY = p.y + p.scaleY - 0.90f
            pushVolCone(lx + rx * 0.85f, lampY, lz + rz * 0.85f, p.y + 0.08f, 1.55f)
            pushVolCone(rpx - rx * 0.85f, lampY, rpz - rz * 0.85f, p.y + 0.08f, 1.55f)
        }
    }

    private fun buildFallbackProps(camS: Float) {
        val minS = camS - 10f
        val maxS = camS + quality.drawSegments * spline.stepMeters
        var propCounter = 0
        for (p in spline.props) {
            if (p.distanceS < minS || p.distanceS > maxS) continue
            propCounter++
            if ((p.kind == PropKind.PINE_TREE || p.kind == PropKind.BOULDER) && (propCounter % quality.propStride != 0)) continue

            when (p.kind) {
                PropKind.PINE_TREE -> {
                    pushBox(p.x, p.y, p.z, 0.28f, p.scaleY * 0.4f, 0.28f, 0.28f, 0.19f, 0.12f, 0.2f)
                    val tc = visuals.treeColor
                    val shade = 0.85f + p.colorTint * 0.30f
                    pushPyramid(p.x, p.y + p.scaleY * 0.25f, p.z, p.scaleX * 1.15f, p.scaleY * 0.55f, tc[0] * shade, tc[1] * shade, tc[2] * shade)
                    pushPyramid(p.x, p.y + p.scaleY * 0.55f, p.z, p.scaleX * 0.82f, p.scaleY * 0.50f, tc[0] * shade * 1.1f, tc[1] * shade * 1.1f, tc[2] * shade * 1.1f)
                }
                PropKind.BOULDER, PropKind.OBSTACLE_ROCK -> {
                    val rc = visuals.rockColor
                    val tint = if (p.kind == PropKind.OBSTACLE_ROCK) 1.25f else (0.85f + p.colorTint * 0.3f)
                    pushBox(p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, rc[0] * tint, rc[1] * tint, rc[2] * tint, 0.2f)
                }
                PropKind.URBAN_BUILDING -> {
                    val bc = visuals.buildingColors[(p.colorTint * visuals.buildingColors.size).toInt().coerceIn(0, visuals.buildingColors.size - 1)]
                    pushBox(p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ, bc[0], bc[1], bc[2], 0.2f)
                    pushBox(p.x, p.y + p.scaleY, p.z, p.scaleX * 1.04f, 0.45f, p.scaleZ * 1.04f, 0.56f, 0.26f, 0.18f, 0.2f)
                }
                PropKind.STAKE_LEFT, PropKind.STAKE_RIGHT -> {
                    val isRed = p.colorTint > 0.5f
                    pushBox(
                        p.x, p.y, p.z, p.scaleX, p.scaleY, p.scaleZ,
                        if (isRed) 1.0f else 0.92f,
                        if (isRed) 0.28f else 0.89f,
                        if (isRed) 0.12f else 0.82f,
                        if (isRed) 2.0f else 0.2f
                    )
                }
                else -> {}
            }
        }
    }

    private fun pushVolCone(tx: Float, ty: Float, tz: Float, by: Float, rad: Float) {
        val segs = 10
        for (i in 0 until segs) {
            if (coneVertCount + 3 > maxConeVerts) return
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            putConeVert(tx, ty, tz, 0.22f)
            putConeVert(tx + cos(a0) * rad, by, tz + sin(a0) * rad, 0.0f)
            putConeVert(tx + cos(a1) * rad, by, tz + sin(a1) * rad, 0.0f)
        }
    }

    private fun putConeVert(x: Float, y: Float, z: Float, a: Float) {
        val o = coneVertCount * 4
        coneData[o] = x; coneData[o + 1] = y; coneData[o + 2] = z; coneData[o + 3] = a
        coneVertCount++
    }

    private fun pushBox(cx: Float, by: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, mat: Float) {
        val hx = sx * 0.5f; val hz = sz * 0.5f; val ty = by + sy
        pushQuad(cx - hx, by, cz - hz, 0f, 0f, cx + hx, by, cz - hz, 1f, 0f, cx + hx, ty, cz - hz, 1f, 1f, cx - hx, ty, cz - hz, 0f, 1f, 0f, 0f, -1f, r, g, b, mat)
        pushQuad(cx + hx, by, cz + hz, 0f, 0f, cx - hx, by, cz + hz, 1f, 0f, cx - hx, ty, cz + hz, 1f, 1f, cx + hx, ty, cz + hz, 0f, 1f, 0f, 0f, 1f, r * 0.85f, g * 0.85f, b * 0.85f, mat)
        pushQuad(cx - hx, by, cz + hz, 0f, 0f, cx - hx, by, cz - hz, 1f, 0f, cx - hx, ty, cz - hz, 1f, 1f, cx - hx, ty, cz + hz, 0f, 1f, -1f, 0f, 0f, r * 0.78f, g * 0.78f, b * 0.78f, mat)
        pushQuad(cx + hx, by, cz - hz, 0f, 0f, cx + hx, by, cz + hz, 1f, 0f, cx + hx, ty, cz + hz, 1f, 1f, cx + hx, ty, cz - hz, 0f, 1f, 1f, 0f, 0f, r * 0.92f, g * 0.92f, b * 0.92f, mat)
        pushQuad(cx - hx, ty, cz - hz, 0f, 0f, cx + hx, ty, cz - hz, 1f, 0f, cx + hx, ty, cz + hz, 1f, 1f, cx - hx, ty, cz + hz, 0f, 1f, 0f, 1f, 0f, (r * 1.1f).coerceAtMost(1f), (g * 1.1f).coerceAtMost(1f), (b * 1.1f).coerceAtMost(1f), mat)
    }

    private fun pushPyramid(cx: Float, by: Float, cz: Float, baseW: Float, h: Float, r: Float, g: Float, b: Float) {
        val hw = baseW * 0.5f; val ty = by + h
        pushTri(cx, ty, cz, 0.5f, 0f, cx - hw, by, cz - hw, 0f, 1f, cx + hw, by, cz - hw, 1f, 1f, 0f, 0.5f, -0.86f, r, g, b, 0.2f)
        pushTri(cx, ty, cz, 0.5f, 0f, cx + hw, by, cz - hw, 0f, 1f, cx + hw, by, cz + hw, 1f, 1f, 0.86f, 0.5f, 0f, r * 0.9f, g * 0.9f, b * 0.9f, 0.2f)
        pushTri(cx, ty, cz, 0.5f, 0f, cx + hw, by, cz + hw, 0f, 1f, cx - hw, by, cz + hw, 1f, 1f, 0f, 0.5f, 0.86f, r * 0.8f, g * 0.8f, b * 0.8f, 0.2f)
        pushTri(cx, ty, cz, 0.5f, 0f, cx - hw, by, cz + hw, 0f, 1f, cx - hw, by, cz - hw, 1f, 1f, -0.86f, 0.5f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 0.2f)
    }

    private fun pushQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, mat: Float
    ) {
        pushTri(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, nx, ny, nz, r, g, b, mat)
        pushTri(x0, y0, z0, u0, v0, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, r, g, b, mat)
    }

    private fun pushTri(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, mat: Float
    ) {
        if (worldVertCount + 3 > maxWorldVerts) return
        putVert(x0, y0, z0, nx, ny, nz, r, g, b, u0, v0, mat)
        putVert(x1, y1, z1, nx, ny, nz, r, g, b, u1, v1, mat)
        putVert(x2, y2, z2, nx, ny, nz, r, g, b, u2, v2, mat)
    }

    private fun putVert(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        u: Float, v: Float, mat: Float
    ) {
        val o = worldVertCount * worldStride
        worldData[o] = x; worldData[o + 1] = y; worldData[o + 2] = z
        worldData[o + 3] = nx; worldData[o + 4] = ny; worldData[o + 5] = nz
        worldData[o + 6] = r; worldData[o + 7] = g; worldData[o + 8] = b
        worldData[o + 9] = u; worldData[o + 10] = v; worldData[o + 11] = mat
        worldVertCount++
    }
}
