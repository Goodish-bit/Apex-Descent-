package com.example.engine

import android.opengl.GLES20
import android.util.Log
import com.example.domain.GraphicsQuality
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Manages offscreen render targets for:
 *  - Main 3D scene pass (sceneFbo)
 *  - Half-res mirrored-camera planar reflection pass (reflectionFbo)
 *  - Quarter-res emissive bloom + volumetric god-rays ping-pong (bloomFboA, bloomFboB)
 */
class PostProcessPipeline {

    class RenderTarget(
        val fbo: Int,
        val colorTex: Int,
        val depthRbo: Int,
        val width: Int,
        val height: Int
    ) {
        fun release() {
            if (fbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
            if (colorTex != 0) GLES20.glDeleteTextures(1, intArrayOf(colorTex), 0)
            if (depthRbo != 0) GLES20.glDeleteRenderbuffers(1, intArrayOf(depthRbo), 0)
        }
    }

    var sceneTarget: RenderTarget? = null; private set
    var reflectionTarget: RenderTarget? = null; private set
    var bloomA: RenderTarget? = null; private set
    var bloomB: RenderTarget? = null; private set

    private var brightVolProg = 0
    private var blurProg = 0
    private var compositeProg = 0

    private var bvPosLoc = 0
    private var bvSceneLoc = 0
    private var bvSunPosLoc = 0
    private var bvShaftLoc = 0
    private var bvSunColLoc = 0

    private var blPosLoc = 0
    private var blTexLoc = 0
    private var blDirLoc = 0

    private var cpPosLoc = 0
    private var cpSceneLoc = 0
    private var cpBloomLoc = 0
    private var cpLiftLoc = 0
    private var cpGainLoc = 0
    private var cpSatLoc = 0
    private var cpContrastLoc = 0
    private var cpExposureLoc = 0
    private var cpBloomStrLoc = 0
    private var cpSpeedLoc = 0

    val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            position(0)
        }

    var isReady: Boolean = false; private set

    fun initialize() {
        brightVolProg = PBRShaders.createProgram(PBRShaders.FULLSCREEN_VS, PBRShaders.BRIGHT_VOL_FS, "BrightVol")
        blurProg = PBRShaders.createProgram(PBRShaders.FULLSCREEN_VS, PBRShaders.BLUR_FS, "Blur")
        compositeProg = PBRShaders.createProgram(PBRShaders.FULLSCREEN_VS, PBRShaders.COMPOSITE_FS, "Composite")

        if (brightVolProg != 0) {
            bvPosLoc = GLES20.glGetAttribLocation(brightVolProg, "aPos")
            bvSceneLoc = GLES20.glGetUniformLocation(brightVolProg, "uSceneTex")
            bvSunPosLoc = GLES20.glGetUniformLocation(brightVolProg, "uSunScreenPos")
            bvShaftLoc = GLES20.glGetUniformLocation(brightVolProg, "uShaftIntensity")
            bvSunColLoc = GLES20.glGetUniformLocation(brightVolProg, "uSunColor")
        }
        if (blurProg != 0) {
            blPosLoc = GLES20.glGetAttribLocation(blurProg, "aPos")
            blTexLoc = GLES20.glGetUniformLocation(blurProg, "uTex")
            blDirLoc = GLES20.glGetUniformLocation(blurProg, "uDir")
        }
        if (compositeProg != 0) {
            cpPosLoc = GLES20.glGetAttribLocation(compositeProg, "aPos")
            cpSceneLoc = GLES20.glGetUniformLocation(compositeProg, "uSceneTex")
            cpBloomLoc = GLES20.glGetUniformLocation(compositeProg, "uBloomTex")
            cpLiftLoc = GLES20.glGetUniformLocation(compositeProg, "uGradeLift")
            cpGainLoc = GLES20.glGetUniformLocation(compositeProg, "uGradeGain")
            cpSatLoc = GLES20.glGetUniformLocation(compositeProg, "uSaturation")
            cpContrastLoc = GLES20.glGetUniformLocation(compositeProg, "uContrast")
            cpExposureLoc = GLES20.glGetUniformLocation(compositeProg, "uExposure")
            cpBloomStrLoc = GLES20.glGetUniformLocation(compositeProg, "uBloomStrength")
            cpSpeedLoc = GLES20.glGetUniformLocation(compositeProg, "uSpeedNorm")
        }
    }

    fun resize(screenW: Int, screenH: Int, quality: GraphicsQuality) {
        releaseTargets()
        val sceneScale = when (quality) {
            GraphicsQuality.PERFORMANCE -> 0.80f
            GraphicsQuality.BALANCED -> 1.0f
            GraphicsQuality.ULTRA -> 1.0f
        }
        val reflScale = when (quality) {
            GraphicsQuality.PERFORMANCE -> 0.30f
            GraphicsQuality.BALANCED -> 0.42f
            GraphicsQuality.ULTRA -> 0.55f
        }
        val sw = (screenW * sceneScale).toInt().coerceAtLeast(16)
        val sh = (screenH * sceneScale).toInt().coerceAtLeast(16)
        val rw = (screenW * reflScale).toInt().coerceAtLeast(16)
        val rh = (screenH * reflScale).toInt().coerceAtLeast(16)
        val bw = (screenW / 4).coerceAtLeast(16)
        val bh = (screenH / 4).coerceAtLeast(16)

        sceneTarget = createTarget(sw, sh, withDepth = true)
        reflectionTarget = createTarget(rw, rh, withDepth = true)
        bloomA = createTarget(bw, bh, withDepth = false)
        bloomB = createTarget(bw, bh, withDepth = false)

        isReady = brightVolProg != 0 && blurProg != 0 && compositeProg != 0 &&
            sceneTarget != null && bloomA != null && bloomB != null
    }

    fun runPostProcess(
        screenW: Int,
        screenH: Int,
        visuals: BiomeVisuals,
        sunScreenX: Float,
        sunScreenY: Float,
        speedNorm: Float,
        blurPasses: Int
    ) {
        val scene = sceneTarget ?: return
        val bA = bloomA ?: return
        val bB = bloomB ?: return
        if (!isReady) return

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        // 1. Bright-pass extract + radial volumetric light scattering (god-rays) -> bloomA
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bA.fbo)
        GLES20.glViewport(0, 0, bA.width, bA.height)
        GLES20.glUseProgram(brightVolProg)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, scene.colorTex)
        GLES20.glUniform1i(bvSceneLoc, 0)
        GLES20.glUniform2f(bvSunPosLoc, sunScreenX, sunScreenY)
        GLES20.glUniform1f(bvShaftLoc, visuals.sunShaftIntensity)
        GLES20.glUniform3fv(bvSunColLoc, 1, visuals.sunColor, 0)
        drawQuad(bvPosLoc)

        // 2. Separable Gaussian blur ping-pong (bloomA <-> bloomB)
        GLES20.glUseProgram(blurProg)
        val texelX = 1.0f / bA.width
        val texelY = 1.0f / bA.height
        for (pass in 0 until blurPasses) {
            // Horizontal: A -> B
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bB.fbo)
            GLES20.glViewport(0, 0, bB.width, bB.height)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bA.colorTex)
            GLES20.glUniform1i(blTexLoc, 0)
            GLES20.glUniform2f(blDirLoc, texelX * (1f + pass * 0.6f), 0f)
            drawQuad(blPosLoc)

            // Vertical: B -> A
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bA.fbo)
            GLES20.glViewport(0, 0, bA.width, bA.height)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bB.colorTex)
            GLES20.glUniform1i(blTexLoc, 0)
            GLES20.glUniform2f(blDirLoc, 0f, texelY * (1f + pass * 0.6f))
            drawQuad(blPosLoc)
        }

        // 3. Final composite to default framebuffer (screen)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, screenW, screenH)
        GLES20.glUseProgram(compositeProg)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, scene.colorTex)
        GLES20.glUniform1i(cpSceneLoc, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bA.colorTex)
        GLES20.glUniform1i(cpBloomLoc, 1)

        GLES20.glUniform3fv(cpLiftLoc, 1, visuals.gradeLift, 0)
        GLES20.glUniform3fv(cpGainLoc, 1, visuals.gradeGain, 0)
        GLES20.glUniform1f(cpSatLoc, visuals.saturation)
        GLES20.glUniform1f(cpContrastLoc, visuals.contrast)
        GLES20.glUniform1f(cpExposureLoc, visuals.exposure)
        GLES20.glUniform1f(cpBloomStrLoc, 0.72f)
        GLES20.glUniform1f(cpSpeedLoc, speedNorm)
        drawQuad(cpPosLoc)
    }

    private fun drawQuad(posLoc: Int) {
        quadBuffer.position(0)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadBuffer)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
    }

    private fun createTarget(w: Int, h: Int, withDepth: Boolean): RenderTarget? {
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val tex = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val fboIds = IntArray(1)
        GLES20.glGenFramebuffers(1, fboIds, 0)
        val fbo = fboIds[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, tex, 0
        )

        var rbo = 0
        if (withDepth) {
            val rboIds = IntArray(1)
            GLES20.glGenRenderbuffers(1, rboIds, 0)
            rbo = rboIds[0]
            GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, rbo)
            GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, w, h)
            GLES20.glFramebufferRenderbuffer(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT,
                GLES20.GL_RENDERBUFFER, rbo
            )
        }

        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            Log.e("PostProcessPipeline", "FBO incomplete ($w x $h): status=$status")
            val rt = RenderTarget(fbo, tex, rbo, w, h)
            rt.release()
            return null
        }
        return RenderTarget(fbo, tex, rbo, w, h)
    }

    fun releaseTargets() {
        sceneTarget?.release(); sceneTarget = null
        reflectionTarget?.release(); reflectionTarget = null
        bloomA?.release(); bloomA = null
        bloomB?.release(); bloomB = null
        isReady = false
    }

    fun releaseAll() {
        releaseTargets()
        if (brightVolProg != 0) GLES20.glDeleteProgram(brightVolProg)
        if (blurProg != 0) GLES20.glDeleteProgram(blurProg)
        if (compositeProg != 0) GLES20.glDeleteProgram(compositeProg)
        brightVolProg = 0; blurProg = 0; compositeProg = 0
    }
}
