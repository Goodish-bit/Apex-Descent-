package com.example.engine

import com.example.domain.CourseBiome
import com.example.domain.CourseSpec
import com.example.domain.SurfaceType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class PropKind {
    PINE_TREE,
    BOULDER,
    URBAN_BUILDING,
    STAKE_LEFT,
    STAKE_RIGHT,
    START_GATE,
    SECTOR_GATE,
    FINISH_GATE,
    OBSTACLE_ROCK
}

data class TrackProp(
    val kind: PropKind,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val scaleX: Float,
    val scaleY: Float,
    val scaleZ: Float,
    val colorTint: Float,
    val distanceS: Float,
    val lateralOffset: Float
)

data class TrackSample(
    val s: Float,            // arc distance in meters
    val x: Float,            // world X
    val y: Float,            // world Y (altitude)
    val z: Float,            // world Z (downhill forward)
    val tangentX: Float,
    val tangentY: Float,
    val tangentZ: Float,
    val rightX: Float,
    val rightZ: Float,
    val headingRad: Float,   // angle around Y
    val slopeRad: Float,     // downward positive pitch
    val curvature: Float,    // dHeading/ds
    val bankRad: Float,      // berm banking angle
    val halfWidth: Float,
    val surface: SurfaceType,
    val jumpHeight: Float,   // > 0 if wooden ramp / dirt lip
    val isJumpLip: Boolean,
    val bumpAmp: Float
)

class CourseSpline(val spec: CourseSpec) {
    val stepMeters = 3.0f
    val samples: List<TrackSample>
    val props: List<TrackProp>
    val obstacles: List<TrackProp>
    val totalLength: Float get() = spec.lengthMeters.toFloat()

    init {
        val rng = Random(spec.seed)
        val count = (spec.lengthMeters / stepMeters).toInt() + 1
        val raw = ArrayList<TrackSample>(count)

        val isUrban = spec.biome == CourseBiome.URBAN_COASTAL || spec.biome == CourseBiome.OLD_TOWN_URBAN
        val jumpSpacing = (spec.lengthMeters / (spec.jumpCount.coerceAtLeast(3) + 1)).toFloat()
        val jumpCenters = (1..spec.jumpCount).map { idx ->
            (idx * jumpSpacing + (rng.nextFloat() - 0.5f) * 18f)
                .coerceIn(55f, spec.lengthMeters - 70f)
        }

        // Smooth multi-octave curvature frequencies
        val f1 = 0.008f + rng.nextFloat() * 0.004f
        val f2 = 0.019f + rng.nextFloat() * 0.008f
        val f3 = 0.041f + rng.nextFloat() * 0.012f
        val p1 = rng.nextFloat() * 6.28f
        val p2 = rng.nextFloat() * 6.28f
        val p3 = rng.nextFloat() * 6.28f

        var curX = 0f
        var curY = spec.dropMeters.toFloat()
        var curZ = 0f
        var heading = 0f

        val baseSlopeRad = (spec.averageSlopeDeg * PI / 180.0).toFloat()

        for (i in 0 until count) {
            val s = i * stepMeters
            val t = (s / spec.lengthMeters).coerceIn(0f, 1f)

            // Straight start/finish gates for clean framing
            val turnEnvelope = when {
                s < 28f -> 0f
                s > spec.lengthMeters - 36f -> 0f
                else -> 1f
            }
            val techAmp = 0.018f + spec.technicality * 0.022f
            val curvRaw = (sin(s * f1 + p1) * 0.58f + sin(s * f2 + p2) * 0.30f + sin(s * f3 + p3) * 0.16f) * techAmp
            val curvature = curvRaw * turnEnvelope

            // Gentle pitch undulation matching the profile curve
            val profileWave = sin(s * 0.015f + p1) * 0.045f + sin(s * 0.038f + p2) * 0.025f
            val slopeRad = (baseSlopeRad + profileWave).coerceIn(0.08f, 0.42f)

            // Jumps / ramps
            var jumpH = 0f
            var isLip = false
            for (jc in jumpCenters) {
                val dist = s - jc
                if (dist in -9f..0f) {
                    val u = (dist + 9f) / 9f
                    jumpH = maxOf(jumpH, (u * u) * (1.2f + spec.technicality * 0.7f))
                    if (dist >= -2.2f) isLip = true
                }
            }

            // Surface assignment
            val surface = when {
                jumpH > 0.12f && isUrban -> SurfaceType.WOOD_RAMP
                jumpH > 0.12f -> SurfaceType.HARDPACK
                isUrban -> if (((s / 48f).toInt() % 3) == 1) SurfaceType.COBBLESTONE else SurfaceType.ASPHALT
                spec.biome == CourseBiome.MUD_CHUTE -> if (sin(s * 0.04f) > 0.0f) SurfaceType.MUD else SurfaceType.LOOSE_DIRT
                spec.biome == CourseBiome.ROOT_TECHNICAL -> if (sin(s * 0.06f) > 0.25f) SurfaceType.ROCK_GARDEN else SurfaceType.LOOSE_DIRT
                spec.biome == CourseBiome.DESERT_CANYON || spec.biome == CourseBiome.KNIFE_EDGE ->
                    if (sin(s * 0.05f) > 0.35f) SurfaceType.ROCK_GARDEN else SurfaceType.LOOSE_DIRT
                spec.biome == CourseBiome.DOLOMITE_CRAG || spec.biome == CourseBiome.ALPINE_SLATE ->
                    if (sin(s * 0.045f) > 0.2f) SurfaceType.ROCK_GARDEN else SurfaceType.HARDPACK
                else -> if (sin(s * 0.03f) > 0.55f) SurfaceType.LOOSE_DIRT else SurfaceType.HARDPACK
            }

            val bumpAmp = when (surface) {
                SurfaceType.ROCK_GARDEN -> 0.18f + spec.technicality * 0.14f
                SurfaceType.COBBLESTONE -> 0.08f
                SurfaceType.MUD -> 0.09f
                SurfaceType.LOOSE_DIRT -> 0.05f
                SurfaceType.WOOD_RAMP -> 0.02f
                else -> 0.03f
            }

            val tx = sin(heading) * cos(slopeRad)
            val ty = -sin(slopeRad)
            val tz = cos(heading) * cos(slopeRad)
            val rx = cos(heading)
            val rz = -sin(heading)

            val halfWidth = (spec.baseWidthMeters * 0.5f) *
                (0.92f + 0.16f * (0.5f + 0.5f * sin(s * 0.025f + p3)))
            val bankRad = (curvature * 14f).coerceIn(-0.28f, 0.28f)

            raw.add(
                TrackSample(
                    s = s,
                    x = curX,
                    y = curY + jumpH,
                    z = curZ,
                    tangentX = tx,
                    tangentY = ty,
                    tangentZ = tz,
                    rightX = rx,
                    rightZ = rz,
                    headingRad = heading,
                    slopeRad = slopeRad,
                    curvature = curvature,
                    bankRad = bankRad,
                    halfWidth = halfWidth,
                    surface = surface,
                    jumpHeight = jumpH,
                    isJumpLip = isLip,
                    bumpAmp = bumpAmp
                )
            )

            heading += curvature * stepMeters
            curX += sin(heading) * stepMeters
            curZ += cos(heading) * stepMeters
            curY -= sin(slopeRad) * stepMeters
        }
        samples = raw

        // Populate biome scenery & gameplay obstacles
        val generatedProps = ArrayList<TrackProp>()
        val generatedObstacles = ArrayList<TrackProp>()

        // Start, Sector, Finish gates
        val first = samples.first()
        generatedProps.add(
            TrackProp(PropKind.START_GATE, first.x, first.y, first.z + 2f, first.headingRad, first.halfWidth * 2.2f, 4.2f, 0.6f, 1f, 0f, 0f)
        )
        val s1 = sampleAt((totalLength * 0.33f))
        val s2 = sampleAt((totalLength * 0.66f))
        generatedProps.add(
            TrackProp(PropKind.SECTOR_GATE, s1.x, s1.y, s1.z, s1.headingRad, s1.halfWidth * 2.3f, 3.8f, 0.5f, 0.8f, s1.s, 0f)
        )
        generatedProps.add(
            TrackProp(PropKind.SECTOR_GATE, s2.x, s2.y, s2.z, s2.headingRad, s2.halfWidth * 2.3f, 3.8f, 0.5f, 0.8f, s2.s, 0f)
        )
        val last = samples.last()
        generatedProps.add(
            TrackProp(PropKind.FINISH_GATE, last.x, last.y, last.z - 3f, last.headingRad, last.halfWidth * 2.4f, 4.4f, 0.7f, 1f, last.s, 0f)
        )

        for (i in 4 until samples.size - 4) {
            val smp = samples[i]
            // Racing stakes every ~15m
            if (i % 5 == 0) {
                val edge = smp.halfWidth + 0.55f
                generatedProps.add(
                    TrackProp(
                        PropKind.STAKE_LEFT,
                        smp.x - smp.rightX * edge,
                        smp.y,
                        smp.z - smp.rightZ * edge,
                        smp.headingRad,
                        0.16f, 1.35f, 0.16f,
                        if (i % 10 == 0) 1f else 0.3f,
                        smp.s, -edge
                    )
                )
                generatedProps.add(
                    TrackProp(
                        PropKind.STAKE_RIGHT,
                        smp.x + smp.rightX * edge,
                        smp.y,
                        smp.z + smp.rightZ * edge,
                        smp.headingRad,
                        0.16f, 1.35f, 0.16f,
                        if (i % 10 == 0) 1f else 0.3f,
                        smp.s, edge
                    )
                )
            }

            // Trackside scenery
            if (isUrban) {
                if (i % 4 == 0) {
                    for (side in listOf(-1f, 1f)) {
                        val offset = smp.halfWidth + 3.8f + rng.nextFloat() * 1.6f
                        val h = 6.0f + rng.nextFloat() * 7.5f
                        generatedProps.add(
                            TrackProp(
                                PropKind.URBAN_BUILDING,
                                smp.x + smp.rightX * side * offset,
                                smp.y - 1.2f,
                                smp.z + smp.rightZ * side * offset,
                                smp.headingRad,
                                4.8f, h, 8.5f,
                                rng.nextFloat(),
                                smp.s, side * offset
                            )
                        )
                    }
                }
            } else {
                val treeChance = when (spec.biome) {
                    CourseBiome.PINE_FOREST, CourseBiome.ROOT_TECHNICAL, CourseBiome.MUD_CHUTE -> 0.85f
                    CourseBiome.ALPINE_RIDGE, CourseBiome.ALPINE_SLATE, CourseBiome.COASTAL_RIDGE -> 0.45f
                    CourseBiome.DESERT_CANYON, CourseBiome.KNIFE_EDGE, CourseBiome.DOLOMITE_CRAG -> 0.18f
                    else -> 0.3f
                }
                for (side in listOf(-1f, 1f)) {
                    if (rng.nextFloat() < treeChance) {
                        val offset = smp.halfWidth + 2.6f + rng.nextFloat() * 11f
                        val h = 5.5f + rng.nextFloat() * 5.8f
                        val yDrop = (offset - smp.halfWidth) * 0.20f
                        generatedProps.add(
                            TrackProp(
                                PropKind.PINE_TREE,
                                smp.x + smp.rightX * side * offset,
                                smp.y - yDrop,
                                smp.z + smp.rightZ * side * offset,
                                rng.nextFloat() * 6.28f,
                                1.6f + rng.nextFloat() * 0.9f, h, 1.6f + rng.nextFloat() * 0.9f,
                                rng.nextFloat(),
                                smp.s, side * offset
                            )
                        )
                    } else if (rng.nextFloat() < 0.42f) {
                        val offset = smp.halfWidth + 1.5f + rng.nextFloat() * 7f
                        val sc = 0.85f + rng.nextFloat() * 1.4f
                        val yDrop = (offset - smp.halfWidth) * 0.18f
                        generatedProps.add(
                            TrackProp(
                                PropKind.BOULDER,
                                smp.x + smp.rightX * side * offset,
                                smp.y - yDrop,
                                smp.z + smp.rightZ * side * offset,
                                rng.nextFloat() * 6.28f,
                                sc * 1.2f, sc * 0.78f, sc,
                                rng.nextFloat(),
                                smp.s, side * offset
                            )
                        )
                    }
                }
            }

            // Avoidable on-track rocks/chicanes (never on jump lips or start/finish zones)
            val obsSpacing = (24 - (spec.technicality * 10).toInt()).coerceAtLeast(11)
            if (i > 12 && i < samples.size - 12 && i % obsSpacing == 0 && smp.jumpHeight < 0.05f && rng.nextFloat() < 0.65f) {
                val side = if (rng.nextBoolean()) 1f else -1f
                val lat = side * (smp.halfWidth * (0.42f + rng.nextFloat() * 0.30f))
                val r = 0.48f + rng.nextFloat() * 0.28f
                val obs = TrackProp(
                    PropKind.OBSTACLE_ROCK,
                    smp.x + smp.rightX * lat,
                    smp.y,
                    smp.z + smp.rightZ * lat,
                    rng.nextFloat() * 6.28f,
                    r * 1.2f, r * 0.68f, r,
                    rng.nextFloat(),
                    smp.s, lat
                )
                generatedObstacles.add(obs)
                generatedProps.add(obs)
            }
        }

        props = generatedProps
        obstacles = generatedObstacles
    }

    fun sampleAt(distanceMeters: Float): TrackSample {
        if (samples.isEmpty()) error("CourseSpline has no samples")
        val clamped = distanceMeters.coerceIn(0f, (samples.size - 1) * stepMeters)
        val idxF = clamped / stepMeters
        val i0 = idxF.toInt().coerceIn(0, samples.size - 1)
        val i1 = (i0 + 1).coerceIn(0, samples.size - 1)
        val t = (idxF - i0).coerceIn(0f, 1f)
        val a = samples[i0]
        val b = samples[i1]
        if (i0 == i1) return a

        val heading = lerpAngle(a.headingRad, b.headingRad, t)
        val slope = lerp(a.slopeRad, b.slopeRad, t)
        val tx = sin(heading) * cos(slope)
        val ty = -sin(slope)
        val tz = cos(heading) * cos(slope)
        val rx = cos(heading)
        val rz = -sin(heading)
        val len = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)

        return TrackSample(
            s = lerp(a.s, b.s, t),
            x = lerp(a.x, b.x, t),
            y = lerp(a.y, b.y, t),
            z = lerp(a.z, b.z, t),
            tangentX = tx / len,
            tangentY = ty / len,
            tangentZ = tz / len,
            rightX = rx,
            rightZ = rz,
            headingRad = heading,
            slopeRad = slope,
            curvature = lerp(a.curvature, b.curvature, t),
            bankRad = lerp(a.bankRad, b.bankRad, t),
            halfWidth = lerp(a.halfWidth, b.halfWidth, t),
            surface = if (t < 0.5f) a.surface else b.surface,
            jumpHeight = lerp(a.jumpHeight, b.jumpHeight, t),
            isJumpLip = a.isJumpLip || b.isJumpLip,
            bumpAmp = lerp(a.bumpAmp, b.bumpAmp, t)
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = b - a
        while (diff > PI) diff -= (2.0 * PI).toFloat()
        while (diff < -PI) diff += (2.0 * PI).toFloat()
        return a + diff * t
    }
}
