package com.example.data

import android.content.Context
import com.example.domain.BikeSlot
import com.example.domain.BikeUpgrades
import com.example.domain.CareerState
import com.example.domain.CourseCatalog
import com.example.domain.GameSettings
import com.example.domain.PersonalBestRecord
import com.example.domain.RaceResult
import com.example.domain.RiderGear
import com.example.domain.RunMode
import com.example.domain.SteerAssist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class CareerRepository(context: Context) {
    private val db = ApexDatabase.getInstance(context)
    private val dao = db.careerDao()
    val settingsStore = SettingsStore(context)
    val cloudSync = FirestoreSyncManager(context)

    val careerStateFlow: Flow<CareerState> = combine(
        dao.observeProfile(),
        dao.observePersonalBests()
    ) { profile, bests ->
        val p = profile ?: CareerProfileEntity()
        val pbMap = bests.associate { e ->
            val assist = SteerAssist.entries.firstOrNull { it.name == e.assistLevel } ?: SteerAssist.MANUAL
            e.recordKey to PersonalBestRecord(
                courseId = e.courseId,
                assistLevel = assist,
                bestTimeMs = e.bestTimeMs,
                topSpeedKmh = e.topSpeedKmh,
                longestAirMs = e.longestAirMs,
                recoveries = e.recoveries,
                recordedAtEpochMs = e.recordedAtEpochMs
            )
        }
        CareerState(
            credits = p.credits,
            xp = p.xp,
            unlockedCourseIds = p.unlockedCourseIdsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
                .ifEmpty { setOf("vesper_pass", "porto_sol") },
            framePaintId = p.framePaintId,
            upgrades = BikeUpgrades(
                frameLevel = p.frameLevel.coerceIn(1, 5),
                forkLevel = p.forkLevel.coerceIn(1, 5),
                shockLevel = p.shockLevel.coerceIn(1, 5),
                wheelsLevel = p.wheelsLevel.coerceIn(1, 5)
            ),
            riderGear = RiderGear(
                callsign = p.callsign.ifBlank { "APEX RIDER" },
                helmetColorId = p.helmetColorId,
                gogglesColorId = p.gogglesColorId,
                jerseyColorId = p.jerseyColorId,
                glovesColorId = p.glovesColorId
            ),
            personalBests = pbMap,
            lastSyncedEpochMs = p.lastSyncedEpochMs
        )
    }

    val settingsFlow: Flow<GameSettings> = settingsStore.settingsFlow

    suspend fun getCareerOnce(): CareerState {
        val p = dao.getProfileOnce() ?: CareerProfileEntity().also { dao.saveProfile(it) }
        val bests = dao.getPersonalBestsOnce()
        return CareerState(
            credits = p.credits,
            xp = p.xp,
            unlockedCourseIds = p.unlockedCourseIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                .ifEmpty { setOf("vesper_pass", "porto_sol") },
            framePaintId = p.framePaintId,
            upgrades = BikeUpgrades(p.frameLevel, p.forkLevel, p.shockLevel, p.wheelsLevel),
            riderGear = RiderGear(p.callsign, p.helmetColorId, p.gogglesColorId, p.jerseyColorId, p.glovesColorId),
            personalBests = bests.associate { e ->
                val assist = SteerAssist.entries.firstOrNull { it.name == e.assistLevel } ?: SteerAssist.MANUAL
                e.recordKey to PersonalBestRecord(e.courseId, assist, e.bestTimeMs, e.topSpeedKmh, e.longestAirMs, e.recoveries, e.recordedAtEpochMs)
            },
            lastSyncedEpochMs = p.lastSyncedEpochMs
        )
    }

    private suspend fun persistCareer(state: CareerState) {
        dao.saveProfile(
            CareerProfileEntity(
                id = 1,
                credits = state.credits,
                xp = state.xp,
                unlockedCourseIdsCsv = state.unlockedCourseIds.joinToString(","),
                framePaintId = state.framePaintId,
                frameLevel = state.upgrades.frameLevel,
                forkLevel = state.upgrades.forkLevel,
                shockLevel = state.upgrades.shockLevel,
                wheelsLevel = state.upgrades.wheelsLevel,
                callsign = state.riderGear.callsign.trim().ifEmpty { "APEX RIDER" }.take(24),
                helmetColorId = state.riderGear.helmetColorId,
                gogglesColorId = state.riderGear.gogglesColorId,
                jerseyColorId = state.riderGear.jerseyColorId,
                glovesColorId = state.riderGear.glovesColorId,
                lastSyncedEpochMs = state.lastSyncedEpochMs
            )
        )
    }

    suspend fun recordRaceFinish(
        courseId: String,
        runMode: RunMode,
        assist: SteerAssist,
        rawTimeMs: Long,
        topSpeedKmh: Float,
        longestAirMs: Long,
        recoveries: Int
    ): RaceResult {
        val current = getCareerOnce()
        val course = CourseCatalog.courseById(courseId)
        val penaltyMs = recoveries * 3000L
        val totalTimeMs = rawTimeMs + penaltyMs

        val key = "${courseId}_${assist.name}"
        val prevPb = current.personalBests[key]
        val isNewPb = runMode == RunMode.RACE && (prevPb == null || totalTimeMs < prevPb.bestTimeMs)

        val assistBonus = when (assist) {
            SteerAssist.MANUAL -> 1.35f
            SteerAssist.MEDIUM -> 1.1f
            SteerAssist.HIGH -> 1.0f
        }
        val baseCredits = if (runMode == RunMode.RACE) {
            ((160 + course.number * 22) * assistBonus).toInt() + (if (isNewPb) 120 else 0)
        } else 45
        val xpEarned = if (runMode == RunMode.RACE) {
            (120 + course.number * 15) + (if (isNewPb) 80 else 0)
        } else 30

        val nextUnlocked = if (runMode == RunMode.RACE) {
            CourseCatalog.nextCourseToUnlock(courseId, current.unlockedCourseIds)
        } else null
        val updatedUnlocked = if (nextUnlocked != null) {
            current.unlockedCourseIds + nextUnlocked.id
        } else current.unlockedCourseIds

        if (isNewPb) {
            dao.savePersonalBest(
                PersonalBestEntity(
                    recordKey = key,
                    courseId = courseId,
                    assistLevel = assist.name,
                    bestTimeMs = totalTimeMs,
                    topSpeedKmh = topSpeedKmh,
                    longestAirMs = longestAirMs,
                    recoveries = recoveries,
                    recordedAtEpochMs = System.currentTimeMillis()
                )
            )
        }

        val updated = current.copy(
            credits = current.credits + baseCredits,
            xp = current.xp + xpEarned,
            unlockedCourseIds = updatedUnlocked
        )
        persistCareer(updated)

        return RaceResult(
            courseId = courseId,
            runMode = runMode,
            assistLevel = assist,
            rawTimeMs = rawTimeMs,
            penaltyMs = penaltyMs,
            totalTimeMs = totalTimeMs,
            topSpeedKmh = topSpeedKmh,
            longestAirMs = longestAirMs,
            recoveries = recoveries,
            isNewPersonalBest = isNewPb,
            previousBestMs = prevPb?.bestTimeMs,
            creditsEarned = baseCredits,
            xpEarned = xpEarned,
            newlyUnlockedCourseName = nextUnlocked?.name
        )
    }

    suspend fun purchaseUpgrade(slot: BikeSlot): Boolean {
        val current = getCareerOnce()
        val level = current.upgrades.levelOf(slot)
        if (level >= 5) return false
        val cost = CourseCatalog.upgradeCost(level)
        if (current.credits < cost) return false
        persistCareer(
            current.copy(
                credits = current.credits - cost,
                upgrades = current.upgrades.upgraded(slot)
            )
        )
        return true
    }

    suspend fun selectFramePaint(paintId: String) {
        val current = getCareerOnce()
        persistCareer(current.copy(framePaintId = paintId))
    }

    suspend fun updateRiderGear(gear: RiderGear) {
        val current = getCareerOnce()
        persistCareer(current.copy(riderGear = gear.copy(callsign = gear.callsign.trim().ifEmpty { "APEX RIDER" }.take(24))))
    }

    suspend fun unlockCourseWithCredits(courseId: String): Boolean {
        val current = getCareerOnce()
        if (courseId in current.unlockedCourseIds) return true
        val course = CourseCatalog.courseById(courseId)
        if (current.credits < course.unlockCost) return false
        persistCareer(
            current.copy(
                credits = current.credits - course.unlockCost,
                unlockedCourseIds = current.unlockedCourseIds + courseId
            )
        )
        return true
    }

    suspend fun updateSettings(settings: GameSettings) {
        settingsStore.save(settings)
    }

    suspend fun syncWithCloud(): Result<CareerState> {
        val local = getCareerOnce()
        val result = cloudSync.syncAndMerge(local)
        result.getOrNull()?.let { merged ->
            persistCareer(merged)
            val entities = merged.personalBests.map { (k, pb) ->
                PersonalBestEntity(
                    recordKey = k,
                    courseId = pb.courseId,
                    assistLevel = pb.assistLevel.name,
                    bestTimeMs = pb.bestTimeMs,
                    topSpeedKmh = pb.topSpeedKmh,
                    longestAirMs = pb.longestAirMs,
                    recoveries = pb.recoveries,
                    recordedAtEpochMs = pb.recordedAtEpochMs
                )
            }
            dao.savePersonalBests(entities)
        }
        return result
    }
}
