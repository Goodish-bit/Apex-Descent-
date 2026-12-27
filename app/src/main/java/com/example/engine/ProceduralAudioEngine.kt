package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight real-time procedural audio synthesizer for downhill riding feedback:
 * velocity-mapped wind rush, gravel/dirt skid hiss, freehub click tick when coasting,
 * jump whoosh, landing thud, countdown beeps, crash thud, and finish horn.
 */
class ProceduralAudioEngine {
    private val sampleRate = 22050
    @Volatile private var running = false
    @Volatile private var enabled = true
    @Volatile private var masterVolume = 0.85f

    @Volatile private var speedKmh = 0f
    @Volatile private var skidIntensity = 0f
    @Volatile private var isAirborne = false
    @Volatile private var isPedaling = false
    @Volatile private var isPaused = false

    @Volatile private var thudEnv = 0f
    @Volatile private var thudFreq = 90f
    @Volatile private var beepEnv = 0f
    @Volatile private var beepFreq = 660f
    @Volatile private var hornEnv = 0f
    @Volatile private var whooshEnv = 0f

    private var worker: Thread? = null
    private var track: AudioTrack? = null

    fun configure(enabled: Boolean, volume: Float) {
        this.enabled = enabled
        this.masterVolume = volume.coerceIn(0f, 1f)
    }

    fun updateState(speedKmh: Float, skidIntensity: Float, isAirborne: Boolean, isPedaling: Boolean, isPaused: Boolean) {
        this.speedKmh = speedKmh
        this.skidIntensity = skidIntensity
        this.isAirborne = isAirborne
        this.isPedaling = isPedaling
        this.isPaused = isPaused
    }

    fun triggerLanding(impact: Float) {
        thudFreq = 68f + (1f - impact) * 24f
        thudEnv = impact.coerceIn(0.25f, 1.0f)
    }

    fun triggerJump() {
        whooshEnv = 0.75f
    }

    fun triggerCrash() {
        thudFreq = 52f
        thudEnv = 1.0f
        whooshEnv = 0.5f
    }

    fun triggerCountdown(tick: Int) {
        beepFreq = if (tick == 0) 980f else 540f
        beepEnv = if (tick == 0) 0.9f else 0.55f
    }

    fun triggerFinish() {
        hornEnv = 1.0f
    }

    fun start() {
        if (running) return
        running = true
        worker = thread(name = "ApexAudioSynth", isDaemon = true) {
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf)
                    .build()
                track = audioTrack
                audioTrack.play()

                val buffer = ShortArray(512)
                val rng = Random(42)
                var lpWind = 0f
                var lpSkid = 0f
                var hubPhase = 0f
                var phaseBeep = 0f
                var phaseThud = 0f
                var phaseHorn = 0f

                while (running) {
                    val activeVol = if (enabled && !isPaused) masterVolume else 0f
                    val spdNorm = (speedKmh / 72f).coerceIn(0f, 1.3f)
                    val hubRate = 18f + spdNorm * 44f

                    for (i in buffer.indices) {
                        val white = rng.nextFloat() * 2f - 1f
                        // Wind rush (low-pass filtered noise)
                        val windCut = 0.04f + spdNorm * 0.14f
                        lpWind += (white - lpWind) * windCut
                        val wind = lpWind * spdNorm * (if (isAirborne) 0.42f else 0.24f)

                        // Gravel / dirt skid hiss (band-ish noise)
                        lpSkid += (white - lpSkid) * 0.35f
                        val skid = (white - lpSkid * 0.5f) * skidIntensity * 0.28f

                        // Freehub buzz click when coasting
                        var hub = 0f
                        if (!isPedaling && speedKmh > 6f && !isAirborne) {
                            hubPhase += hubRate / sampleRate
                            if (hubPhase >= 1f) {
                                hubPhase -= 1f
                                hub = 0.16f
                            }
                        }

                        // Jump whoosh
                        var whoosh = 0f
                        if (whooshEnv > 0.005f) {
                            whoosh = lpWind * whooshEnv * 0.7f
                            whooshEnv *= 0.9991f
                        }

                        // Landing / crash thud
                        var thud = 0f
                        if (thudEnv > 0.005f) {
                            phaseThud += (2f * PI.toFloat() * thudFreq) / sampleRate
                            thud = sin(phaseThud) * thudEnv * 0.65f
                            thudEnv *= 0.9983f
                            thudFreq *= 0.9997f
                        }

                        // Countdown beep
                        var beep = 0f
                        if (beepEnv > 0.005f) {
                            phaseBeep += (2f * PI.toFloat() * beepFreq) / sampleRate
                            beep = sin(phaseBeep) * beepEnv * 0.36f
                            beepEnv *= 0.9989f
                        }

                        // Finish chord horn
                        var horn = 0f
                        if (hornEnv > 0.005f) {
                            phaseHorn += (2f * PI.toFloat() * 392f) / sampleRate
                            horn = (sin(phaseHorn) * 0.6f + sin(phaseHorn * 1.25f) * 0.35f + sin(phaseHorn * 1.5f) * 0.25f) * hornEnv * 0.30f
                            hornEnv *= 0.99972f
                        }

                        val mixed = ((wind + skid + hub + whoosh + thud + beep + horn) * activeVol)
                            .coerceIn(-0.98f, 0.98f)
                        buffer[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
                    }
                    audioTrack.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
                // Ignore audio output errors on headless/muted devices
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) { }
                track = null
            }
        }
    }

    fun stop() {
        running = false
        worker?.interrupt()
        worker = null
    }
}
