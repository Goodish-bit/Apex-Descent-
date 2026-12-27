package com.example.domain

import androidx.compose.ui.graphics.Color

enum class CourseSeries(val label: String, val shortCode: String) {
    ALPINE("ALPINE SERIES", "ALP"),
    URBAN("URBAN SERIES", "URB"),
    PRO("PRO SERIES", "PRO")
}

enum class SteerAssist(val label: String, val shortLabel: String) {
    MANUAL("MANUAL", "NONE"),
    MEDIUM("MEDIUM", "MEDIUM"),
    HIGH("HIGH", "HIGH");

    fun next(): SteerAssist = entries[(ordinal + 1) % entries.size]
}

enum class RunMode(val label: String) {
    RACE("RACE"),
    PRACTICE("PRACTICE")
}

enum class GraphicsQuality(val label: String, val drawSegments: Int, val propStride: Int, val particleLimit: Int) {
    PERFORMANCE("PERFORMANCE", 56, 4, 18),
    BALANCED("BALANCED", 82, 2, 34),
    ULTRA("ULTRA", 112, 1, 56)
}

enum class CourseBiome {
    ALPINE_RIDGE,
    PINE_FOREST,
    MUD_CHUTE,
    URBAN_COASTAL,
    COASTAL_RIDGE,
    ALPINE_SLATE,
    DESERT_CANYON,
    ROOT_TECHNICAL,
    KNIFE_EDGE,
    OLD_TOWN_URBAN,
    DOLOMITE_CRAG
}

enum class SurfaceType(val rollingResistance: Float, val gripFactor: Float, val roughness: Float) {
    HARDPACK(0.016f, 1.0f, 0.25f),
    LOOSE_DIRT(0.024f, 0.84f, 0.45f),
    MUD(0.036f, 0.68f, 0.6f),
    ROCK_GARDEN(0.031f, 0.82f, 1.0f),
    WOOD_RAMP(0.010f, 0.96f, 0.08f),
    COBBLESTONE(0.020f, 0.90f, 0.72f),
    ASPHALT(0.008f, 1.12f, 0.05f)
}

data class CourseSpec(
    val id: String,
    val number: Int,
    val name: String,
    val countryCode: String,
    val series: CourseSeries,
    val difficulty: String,
    val lengthMeters: Int,
    val dropMeters: Int,
    val jumpCount: Int,
    val latitude: Double,
    val longitude: Double,
    val biome: CourseBiome,
    val seed: Long,
    val baseWidthMeters: Float,
    val averageSlopeDeg: Float,
    val technicality: Float,
    val unlockCost: Int,
    val courseNotes: List<String>,
    val elevationProfile: List<Float>
) {
    val numberFormatted: String get() = number.toString().padStart(2, '0')
    val lengthKmFormatted: String get() = String.format(java.util.Locale.US, "%.2f KM", lengthMeters / 1000f)
}

data class SwatchOption(
    val id: String,
    val label: String,
    val color: Color,
    val accent: Color = color
)

enum class BikeSlot(val index: Int, val label: String, val statTitle: String) {
    FRAME(1, "FRAME", "TOP SPEED & AERO"),
    FORK(2, "FORK", "BUMP ABSORPTION"),
    SHOCK(3, "SHOCK", "LANDING TOLERANCE"),
    WHEELS(4, "WHEELS & BRAKES", "GRIP & BRAKING")
}

data class BikeUpgrades(
    val frameLevel: Int = 1,
    val forkLevel: Int = 1,
    val shockLevel: Int = 1,
    val wheelsLevel: Int = 1
) {
    fun levelOf(slot: BikeSlot): Int = when (slot) {
        BikeSlot.FRAME -> frameLevel
        BikeSlot.FORK -> forkLevel
        BikeSlot.SHOCK -> shockLevel
        BikeSlot.WHEELS -> wheelsLevel
    }

    fun upgraded(slot: BikeSlot): BikeUpgrades = when (slot) {
        BikeSlot.FRAME -> copy(frameLevel = (frameLevel + 1).coerceAtMost(5))
        BikeSlot.FORK -> copy(forkLevel = (forkLevel + 1).coerceAtMost(5))
        BikeSlot.SHOCK -> copy(shockLevel = (shockLevel + 1).coerceAtMost(5))
        BikeSlot.WHEELS -> copy(wheelsLevel = (wheelsLevel + 1).coerceAtMost(5))
    }

    val averageRating: Float get() = (frameLevel + forkLevel + shockLevel + wheelsLevel) / 20f
}

data class RiderGear(
    val callsign: String = "APEX RIDER",
    val helmetColorId: String = "ink_black",
    val gogglesColorId: String = "amber_iridium",
    val jerseyColorId: String = "vermilion",
    val glovesColorId: String = "cream_tan"
)

data class PersonalBestRecord(
    val courseId: String,
    val assistLevel: SteerAssist,
    val bestTimeMs: Long,
    val topSpeedKmh: Float,
    val longestAirMs: Long,
    val recoveries: Int,
    val recordedAtEpochMs: Long
)

data class CareerState(
    val credits: Int = 600,
    val xp: Int = 0,
    val unlockedCourseIds: Set<String> = setOf("vesper_pass", "porto_sol"),
    val framePaintId: String = "gloss_red",
    val upgrades: BikeUpgrades = BikeUpgrades(),
    val riderGear: RiderGear = RiderGear(),
    val personalBests: Map<String, PersonalBestRecord> = emptyMap(),
    val lastSyncedEpochMs: Long = 0L
) {
    val riderLevel: Int get() = 1 + (xp / 500)
    fun pbFor(courseId: String, assist: SteerAssist): PersonalBestRecord? =
        personalBests["${courseId}_${assist.name}"]
}

data class GameSettings(
    val defaultAssist: SteerAssist = SteerAssist.MANUAL,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.BALANCED,
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val steerSensitivity: Float = 1.0f
)

data class ControlInput(
    val steer: Float = 0f,     // -1f left .. +1f right
    val pedal: Float = 0f,     // 0f .. 1f
    val brake: Float = 0f,     // 0f .. 1f
    val skid: Boolean = false
)

data class PhysicsSnapshot(
    val distanceMeters: Float = 0f,
    val totalLengthMeters: Float = 1000f,
    val progress: Float = 0f,
    val lateralOffset: Float = 0f,
    val altitude: Float = 0f,
    val speedMps: Float = 0f,
    val speedKmh: Float = 0f,
    val yawAngle: Float = 0f,
    val pitchAngle: Float = 0f,
    val rollAngle: Float = 0f,
    val steerAngle: Float = 0f,
    val forkCompression: Float = 0f,   // 0..1
    val shockCompression: Float = 0f,  // 0..1
    val wheelRotation: Float = 0f,
    val isAirborne: Boolean = false,
    val airTimeMs: Long = 0L,
    val longestAirMs: Long = 0L,
    val topSpeedKmh: Float = 0f,
    val isSkidding: Boolean = false,
    val skidIntensity: Float = 0f,
    val isBraking: Boolean = false,
    val isPedaling: Boolean = false,
    val crashShake: Float = 0f,
    val isRecovering: Boolean = false,
    val recoveryCountdownSec: Float = 0f,
    val recoveries: Int = 0,
    val elapsedMs: Long = 0L,
    val sectorIndex: Int = 1,
    val surface: SurfaceType = SurfaceType.HARDPACK,
    val finished: Boolean = false,
    val countdownSec: Float = 3f,
    val cameraX: Float = 0f,
    val cameraY: Float = 1.7f,
    val cameraZ: Float = 0f,
    val lookX: Float = 0f,
    val lookY: Float = 1.5f,
    val lookZ: Float = 10f
)

data class RaceResult(
    val courseId: String,
    val runMode: RunMode,
    val assistLevel: SteerAssist,
    val rawTimeMs: Long,
    val penaltyMs: Long,
    val totalTimeMs: Long,
    val topSpeedKmh: Float,
    val longestAirMs: Long,
    val recoveries: Int,
    val isNewPersonalBest: Boolean,
    val previousBestMs: Long?,
    val creditsEarned: Int,
    val xpEarned: Int,
    val newlyUnlockedCourseName: String?
)

sealed interface ScreenRoute {
    data object Splash : ScreenRoute
    data object MainMenu : ScreenRoute
    data class SeriesSelect(val initialSeries: CourseSeries = CourseSeries.ALPINE) : ScreenRoute
    data object WorldAtlas : ScreenRoute
    data class PreRaceBriefing(val courseId: String) : ScreenRoute
    data class Gameplay(val courseId: String, val runMode: RunMode, val assist: SteerAssist) : ScreenRoute
    data class RaceResults(val result: RaceResult) : ScreenRoute
    data object Garage : ScreenRoute
    data object RiderProfile : ScreenRoute
}

fun formatRaceTime(ms: Long): String {
    if (ms <= 0L) return "--:--.--"
    val totalHundredths = ms / 10L
    val hundredths = (totalHundredths % 100L).toInt()
    val totalSeconds = (totalHundredths / 100L).toInt()
    val seconds = totalSeconds % 60
    val minutes = totalSeconds / 60
    return String.format(java.util.Locale.US, "%02d:%02d.%02d", minutes, seconds, hundredths)
}

fun formatAirTime(ms: Long): String =
    String.format(java.util.Locale.US, "%.2f S", ms / 1000f)
