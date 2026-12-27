package com.example.engine

import com.example.domain.BikeUpgrades
import com.example.domain.ControlInput
import com.example.domain.PhysicsSnapshot
import com.example.domain.SteerAssist
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class PhysicsEngine(
    val spline: CourseSpline,
    private val assist: SteerAssist,
    private val upgrades: BikeUpgrades,
    private val steerSensitivity: Float = 1.0f
) {
    private val fixedDt = 1f / 120f
    private var accumulator = 0f

    // Upgrade-driven physical constants
    private val aeroDrag = 0.0086f - (upgrades.frameLevel - 1) * 0.00055f
    private val maxSpeedMps = 23.0f + (upgrades.frameLevel - 1) * 1.45f
    private val pedalAccelMax = 5.4f + (upgrades.frameLevel - 1) * 0.45f + (upgrades.wheelsLevel - 1) * 0.30f
    private val brakeDecel = 11.2f + (upgrades.wheelsLevel - 1) * 1.15f
    private val tireGrip = 1.0f + (upgrades.wheelsLevel - 1) * 0.11f
    private val forkDamping = 0.60f + (upgrades.forkLevel - 1) * 0.09f
    private val shockTolerance = 10.5f + (upgrades.shockLevel - 1) * 1.4f

    // Core dynamic state
    private var s = 0f
    private var lateral = 0f
    private var lateralVel = 0f
    private var speed = 0f
    private var alt = spline.sampleAt(0f).y
    private var verticalVel = 0f
    private var airborne = false
    private var currentAirMs = 0L
    private var longestAirMs = 0L
    private var topSpeedKmh = 0f
    private var elapsedMs = 0L
    private var countdownSec = 2.6f
    private var recoveries = 0
    private var recoveryTimer = 0f
    private var wasOnLip = false

    // Suspension & visual feel
    private var forkComp = 0f
    private var forkVel = 0f
    private var shockComp = 0f
    private var shockVel = 0f
    private var wheelRot = 0f
    private var smoothSteer = 0f
    private var rollAngle = 0f
    private var crashShake = 0f
    private var skidIntensity = 0f
    private var finished = false
    private var prevSample = spline.sampleAt(0f)

    // Audio event queues (consumed by caller each frame)
    var pendingLandingImpact: Float = 0f
        private set
    var pendingJumpLaunch: Boolean = false
        private set
    var pendingCrash: Boolean = false
        private set
    var pendingFinish: Boolean = false
        private set
    var pendingCountdownTick: Int = -1
        private set
    private var lastCountdownBeep = 4

    fun consumeAudioEvents(): AudioEvents {
        val ev = AudioEvents(
            landingImpact = pendingLandingImpact,
            jumpLaunch = pendingJumpLaunch,
            crash = pendingCrash,
            finish = pendingFinish,
            countdownTick = pendingCountdownTick
        )
        pendingLandingImpact = 0f
        pendingJumpLaunch = false
        pendingCrash = false
        pendingFinish = false
        pendingCountdownTick = -1
        return ev
    }

    fun reset() {
        s = 0f
        lateral = 0f
        lateralVel = 0f
        speed = 0f
        prevSample = spline.sampleAt(0f)
        alt = prevSample.y
        verticalVel = 0f
        airborne = false
        currentAirMs = 0L
        longestAirMs = 0L
        topSpeedKmh = 0f
        elapsedMs = 0L
        countdownSec = 2.6f
        lastCountdownBeep = 4
        recoveries = 0
        recoveryTimer = 0f
        wasOnLip = false
        forkComp = 0f
        forkVel = 0f
        shockComp = 0f
        shockVel = 0f
        wheelRot = 0f
        smoothSteer = 0f
        rollAngle = 0f
        crashShake = 0f
        skidIntensity = 0f
        finished = false
        accumulator = 0f
    }

    fun step(deltaSec: Float, input: ControlInput): PhysicsSnapshot {
        val clampedDt = deltaSec.coerceIn(0f, 0.05f)
        accumulator += clampedDt
        while (accumulator >= fixedDt) {
            stepFixed(fixedDt, input)
            accumulator -= fixedDt
        }
        return buildSnapshot(input)
    }

    fun previewSnapshot(timeSec: Float): PhysicsSnapshot {
        val smp = spline.sampleAt(2f)
        val sway = sin(timeSec * 0.65f) * 0.16f
        val lookSmp = spline.sampleAt(20f)
        return PhysicsSnapshot(
            distanceMeters = 0f,
            totalLengthMeters = spline.totalLength,
            progress = 0f,
            altitude = smp.y,
            surface = smp.surface,
            cameraX = smp.x + smp.rightX * sway,
            cameraY = smp.y + 1.85f + sin(timeSec * 1.1f) * 0.05f,
            cameraZ = smp.z + smp.rightZ * sway,
            lookX = lookSmp.x,
            lookY = lookSmp.y + 1.1f,
            lookZ = lookSmp.z,
            pitchAngle = -smp.slopeRad,
            yawAngle = smp.headingRad
        )
    }

    private fun stepFixed(dt: Float, input: ControlInput) {
        if (finished) {
            speed = (speed - 5.0f * dt).coerceAtLeast(0f)
            s = (s + speed * dt).coerceAtMost(spline.totalLength + 25f)
            crashShake = (crashShake - dt * 3f).coerceAtLeast(0f)
            return
        }

        // Countdown before gate drops
        if (countdownSec > 0f) {
            countdownSec -= dt
            val tick = kotlin.math.ceil(countdownSec).toInt().coerceAtLeast(0)
            if (tick < lastCountdownBeep && tick in 0..3) {
                lastCountdownBeep = tick
                pendingCountdownTick = tick
            }
            smoothSteer += (input.steer - smoothSteer) * 8f * dt
            if (countdownSec <= 0f) {
                countdownSec = 0f
                speed = 3.8f // rolling gate start
            }
            return
        }

        elapsedMs += (dt * 1000f).toLong()

        // Crash recovery countdown
        if (recoveryTimer > 0f) {
            recoveryTimer -= dt
            crashShake = (crashShake - dt * 2.5f).coerceAtLeast(0f)
            lateral *= 0.88f
            lateralVel = 0f
            speed = 0f
            val smp = spline.sampleAt(s)
            alt = smp.y
            verticalVel = 0f
            airborne = false
            if (recoveryTimer <= 0f) {
                recoveryTimer = 0f
                lateral = 0f
                speed = 5.5f
            }
            return
        }

        val smp = spline.sampleAt(s)
        val surf = smp.surface

        // Smooth steer input
        val assistGain = when (assist) {
            SteerAssist.MANUAL -> 0f
            SteerAssist.MEDIUM -> 0.42f
            SteerAssist.HIGH -> 0.82f
        }
        val targetSteer = (input.steer * steerSensitivity).coerceIn(-1f, 1f)
        smoothSteer += (targetSteer - smoothSteer) * (9.5f * dt)

        // Longitudinal forces
        val gravityAlongSlope = 9.81f * sin(smp.slopeRad)
        val rollingRes = 9.81f * surf.rollingResistance * (if (airborne) 0.05f else 1f)
        val drag = aeroDrag * speed * speed
        val cadenceFactor = (1f - (speed / (maxSpeedMps * 0.92f)).coerceIn(0f, 1f))
        val pedalAccel = if (!airborne) input.pedal * pedalAccelMax * (0.28f + 0.72f * cadenceFactor) else 0f
        val brakeForce = if (!airborne) input.brake * brakeDecel * surf.gripFactor else 0f
        val skidDrag = if (!airborne && input.skid) 4.6f * surf.gripFactor else 0f

        var longAccel = gravityAlongSlope + pedalAccel - rollingRes - drag - brakeForce - skidDrag
        // Gentle speed cap in High assist on steep bends
        if (assist == SteerAssist.HIGH && abs(smp.curvature) > 0.015f && speed > 16.5f) {
            longAccel -= 4.5f
        }
        if (airborne) longAccel = -drag * 0.65f + 1.2f

        speed = (speed + longAccel * dt).coerceIn(1.2f, maxSpeedMps)
        val speedKmh = speed * 3.6f
        if (speedKmh > topSpeedKmh) topSpeedKmh = speedKmh

        // Advance along spline
        s += speed * dt
        val nextSmp = spline.sampleAt(s)

        // Check finish line
        if (s >= spline.totalLength) {
            finished = true
            pendingFinish = true
            return
        }

        // Steering, centrifugal force & berm carving
        val steerForce = smoothSteer * (6.8f + speed * 0.25f) * tireGrip * (if (airborne) 0.22f else 1f)
        val centrifugal = -(smp.curvature * speed * speed) * 0.42f
        val bermPull = -smp.bankRad * 4.8f
        val skidBoost = if (input.skid && !airborne) 1.48f else 1.0f
        val assistCentering = -lateral * assistGain * 3.6f - lateralVel * assistGain * 2.5f

        if (!airborne) {
            val latAccel = (steerForce * skidBoost) + centrifugal + bermPull + assistCentering
            lateralVel += latAccel * dt
            val damping = if (input.skid) 3.1f else (5.2f * surf.gripFactor)
            lateralVel *= (1f - (damping * dt).coerceAtMost(0.95f))
        } else {
            lateralVel += steerForce * 0.25f * dt
            lateralVel *= (1f - 0.5f * dt)
        }
        lateral += lateralVel * dt

        // Skid state
        val lateralSlip = abs(lateralVel) / (speed.coerceAtLeast(3f))
        val activeSkid = !airborne && (input.skid || lateralSlip > 0.36f) && speed > 4.5f
        skidIntensity = if (activeSkid) {
            ((if (input.skid) 0.65f else 0.25f) + lateralSlip).coerceIn(0f, 1f)
        } else {
            (skidIntensity - dt * 5f).coerceAtLeast(0f)
        }

        // Edge boundary & crash check
        val edgeLimit = nextSmp.halfWidth + 0.55f
        if (abs(lateral) > edgeLimit) {
            if (assist == SteerAssist.HIGH || (speed < 10.5f && abs(lateral) < edgeLimit + 0.9f)) {
                lateral = lateral.coerceIn(-nextSmp.halfWidth, nextSmp.halfWidth)
                lateralVel *= -0.35f
                speed *= 0.84f
                crashShake = 0.45f
            } else {
                triggerCrash()
                return
            }
        }

        // Jump launch & vertical ballistics
        val slopeDeltaY = nextSmp.y - alt
        if (!airborne) {
            if (prevSample.isJumpLip && !nextSmp.isJumpLip) {
                // Launch off jump lip!
                airborne = true
                verticalVel = (speed * 0.36f + prevSample.jumpHeight * 2.1f).coerceIn(3.6f, 8.8f)
                currentAirMs = 0L
                pendingJumpLaunch = true
                wasOnLip = true
            } else if (slopeDeltaY < -0.55f && speed > 13.5f && nextSmp.jumpHeight < prevSample.jumpHeight - 0.3f) {
                airborne = true
                verticalVel = (speed * 0.22f).coerceIn(2.0f, 6.0f)
                currentAirMs = 0L
                pendingJumpLaunch = true
            } else {
                alt = nextSmp.y
                verticalVel = -speed * sin(nextSmp.slopeRad)
                wasOnLip = prevSample.isJumpLip
            }
        } else {
            verticalVel -= 14.5f * dt // snappy arcade-realistic MTB gravity
            alt += verticalVel * dt
            currentAirMs += (dt * 1000f).toLong()
            if (currentAirMs > longestAirMs) longestAirMs = currentAirMs

            if (alt <= nextSmp.y) {
                val impact = abs(verticalVel)
                alt = nextSmp.y
                airborne = false
                pendingLandingImpact = (impact / 11f).coerceIn(0.15f, 1.0f)
                forkVel += (impact / 12f).coerceIn(0.8f, 6.0f)
                shockVel += (impact / 11f).coerceIn(1.0f, 6.5f)
                crashShake = (impact / 18f).coerceIn(0.1f, 0.55f)
                if (impact > shockTolerance && assist != SteerAssist.HIGH && !wasOnLip) {
                    triggerCrash()
                    return
                }
                if (impact > shockTolerance * 0.85f) {
                    speed *= 0.80f
                }
                wasOnLip = false
            }
        }

        // Obstacle rock collisions (only when on ground or very low)
        if (!airborne || (alt - nextSmp.y) < 0.7f) {
            for (obs in spline.obstacles) {
                val ds = abs(obs.distanceS - s)
                if (ds < 1.35f) {
                    val dl = abs(obs.lateralOffset - lateral)
                    if (dl < (obs.scaleX * 0.75f + 0.35f)) {
                        if (speed > 13.5f && assist == SteerAssist.MANUAL && upgrades.forkLevel <= 2) {
                            triggerCrash()
                            return
                        } else {
                            speed *= 0.68f
                            forkVel += 5.0f
                            shockVel += 4.2f
                            crashShake = 0.65f
                            lateralVel += (if (lateral >= obs.lateralOffset) 3.5f else -3.5f)
                            pendingLandingImpact = 0.85f
                        }
                    }
                }
            }
        }

        // Dual suspension spring-damper simulation
        val bumpInput = if (!airborne) {
            (sin(s * 2.1f) * 0.5f + sin(s * 5.7f) * 0.5f) * surf.roughness * nextSmp.bumpAmp * (speed / 12f).coerceIn(0.1f, 1.4f)
        } else 0f
        val brakeDive = if (!airborne) input.brake * 0.42f else 0f
        val targetFork = (brakeDive + bumpInput).coerceIn(0f, 1f)
        val targetShock = (bumpInput * 0.85f + (if (!airborne) input.pedal * 0.08f else 0f)).coerceIn(0f, 1f)

        forkVel += ((targetFork - forkComp) * 65f - forkVel * (8.5f * forkDamping)) * dt
        forkComp = (forkComp + forkVel * dt).coerceIn(0f, 1f)
        shockVel += ((targetShock - shockComp) * 58f - shockVel * (8.0f * forkDamping)) * dt
        shockComp = (shockComp + shockVel * dt).coerceIn(0f, 1f)

        // Wheel spin & lean angle
        wheelRot += (speed / 0.36f) * dt
        val targetRoll = (smoothSteer * 0.24f + nextSmp.bankRad * 0.55f + (if (activeSkid) -smoothSteer * 0.10f else 0f))
            .coerceIn(-0.42f, 0.42f)
        rollAngle += (targetRoll - rollAngle) * 7.5f * dt
        crashShake = (crashShake - dt * 2.2f).coerceAtLeast(0f)

        prevSample = nextSmp
    }

    private fun triggerCrash() {
        recoveries++
        recoveryTimer = 1.6f // crisp fast respawn; race slip still applies +3s penalty per recovery!
        crashShake = 1.0f
        pendingCrash = true
        speed = 0f
        lateralVel = 0f
        airborne = false
    }

    private fun buildSnapshot(input: ControlInput): PhysicsSnapshot {
        val smp = spline.sampleAt(s)
        val lookAheadDist = (14f + speed * 0.38f).coerceIn(14f, 28f)
        val lookSmp = spline.sampleAt((s + lookAheadDist).coerceAtMost(spline.totalLength))

        val shakeX = if (crashShake > 0f) (sin(elapsedMs * 0.09f) * crashShake * 0.26f) else 0f
        val shakeY = if (crashShake > 0f) (cos(elapsedMs * 0.13f) * crashShake * 0.22f) else 0f

        val eyeHeight = 1.62f - forkComp * 0.24f - shockComp * 0.12f
        val camX = smp.x + smp.rightX * (lateral + shakeX)
        val camY = alt + eyeHeight + shakeY
        val camZ = smp.z + smp.rightZ * (lateral + shakeX)

        val lookLat = lateral * 0.55f + smoothSteer * 2.2f
        val lookX = lookSmp.x + lookSmp.rightX * lookLat
        val lookY = lookSmp.y + 1.05f - forkComp * 0.18f
        val lookZ = lookSmp.z + lookSmp.rightZ * lookLat

        val sector = when {
            s < spline.totalLength * 0.33f -> 1
            s < spline.totalLength * 0.66f -> 2
            else -> 3
        }

        return PhysicsSnapshot(
            distanceMeters = s,
            totalLengthMeters = spline.totalLength,
            progress = (s / spline.totalLength).coerceIn(0f, 1f),
            lateralOffset = lateral,
            altitude = alt,
            speedMps = speed,
            speedKmh = speed * 3.6f,
            yawAngle = smp.headingRad,
            pitchAngle = -smp.slopeRad,
            rollAngle = rollAngle,
            steerAngle = smoothSteer,
            forkCompression = forkComp,
            shockCompression = shockComp,
            wheelRotation = wheelRot,
            isAirborne = airborne,
            airTimeMs = if (airborne) currentAirMs else 0L,
            longestAirMs = longestAirMs,
            topSpeedKmh = topSpeedKmh,
            isSkidding = skidIntensity > 0.15f,
            skidIntensity = skidIntensity,
            isBraking = input.brake > 0.15f && !airborne,
            isPedaling = input.pedal > 0.15f && !airborne && !finished,
            crashShake = crashShake,
            isRecovering = recoveryTimer > 0f,
            recoveryCountdownSec = recoveryTimer,
            recoveries = recoveries,
            elapsedMs = elapsedMs,
            sectorIndex = sector,
            surface = smp.surface,
            finished = finished,
            countdownSec = countdownSec,
            cameraX = camX,
            cameraY = camY,
            cameraZ = camZ,
            lookX = lookX,
            lookY = lookY,
            lookZ = lookZ
        )
    }
}

data class AudioEvents(
    val landingImpact: Float = 0f,
    val jumpLaunch: Boolean = false,
    val crash: Boolean = false,
    val finish: Boolean = false,
    val countdownTick: Int = -1
)
