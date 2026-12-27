package com.northfield.paceband.data

import com.northfield.paceband.data.local.FuelItemEntity
import com.northfield.paceband.data.local.PaceBandDao
import com.northfield.paceband.data.local.PreferencesRepository
import com.northfield.paceband.data.local.RacePlanEntity
import com.northfield.paceband.data.local.SplitCheckpointEntity
import com.northfield.paceband.data.local.VdotBenchmarkEntity
import com.northfield.paceband.domain.BackupBenchmarkDto
import com.northfield.paceband.domain.BackupRacePlanDto
import com.northfield.paceband.domain.ExportSanitizer
import com.northfield.paceband.domain.FuelPlanSummary
import com.northfield.paceband.domain.FuelPlannerConfig
import com.northfield.paceband.domain.FuelPlannerEngine
import com.northfield.paceband.domain.PaceBandBackupPayload
import com.northfield.paceband.domain.RacePreset
import com.northfield.paceband.domain.SplitCurveConfig
import com.northfield.paceband.domain.SplitCurveEngine
import com.northfield.paceband.domain.SplitPlanSummary
import com.northfield.paceband.domain.SplitStrategyType
import com.northfield.paceband.domain.VdotEngine
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RacePlanRepository(
    private val dao: PaceBandDao,
    private val prefs: PreferencesRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observePlans(): Flow<List<RacePlanEntity>> = dao.observeRacePlans()

    fun observeBenchmarks(): Flow<List<VdotBenchmarkEntity>> = dao.observeBenchmarks()

    fun observeCheckpoints(planId: String): Flow<List<SplitCheckpointEntity>> = dao.observeCheckpoints(planId)

    fun observeFuelItems(planId: String): Flow<List<FuelItemEntity>> = dao.observeFuelItems(planId)

    suspend fun ensureSeeded(): RacePlanEntity {
        val existing = dao.getAllRacePlans()
        if (existing.isNotEmpty()) {
            val activeId = prefs.getSnapshot().activePlanId
            val match = existing.find { it.id == activeId } ?: existing.first()
            if (activeId != match.id) prefs.setActivePlanId(match.id)
            return match
        }

        val now = System.currentTimeMillis()
        val preset = RacePreset.MARATHON
        val targetEpochDay = LocalDate.now().plusDays(42).toEpochDay()
        val vdot = VdotEngine.vdotFromRace(preset.distanceMeters, preset.defaultTargetSeconds)
        val defaultPlan = RacePlanEntity(
            id = "marathon-berlin-default",
            name = "Autumn Marathon 42.2K",
            distanceMeters = preset.distanceMeters,
            targetTimeSeconds = preset.defaultTargetSeconds,
            vdot = vdot,
            useMetric = true,
            splitStrategyType = SplitStrategyType.CUSTOM_RIBBON.name,
            earlyDeltaSecPerKm = 6.0,
            midDeltaSecPerKm = 0.0,
            lateDeltaSecPerKm = -8.0,
            carbGramsPerHour = 75,
            fluidMlPerHour = 550,
            sodiumMgPerHour = 500,
            gelIntervalMinutes = 25,
            temperatureC = 14.0,
            altitudeMeters = 80.0,
            raceDateEpochDays = targetEpochDay,
            elevationProfileJson = json.encodeToString(preset.defaultElevationProfile),
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        saveComputedPlan(defaultPlan, preset.defaultElevationProfile)

        val defaultBenchmarks = listOf(
            VdotBenchmarkEntity(
                id = "bench-spring-10k",
                label = "Spring 10K Tune-up",
                distanceMeters = 10_000.0,
                finishTimeSeconds = 2_670L, // 44:30
                computedVdot = VdotEngine.vdotFromRace(10_000.0, 2_670L),
                recordedAtMillis = now - 60L * 86_400_000L,
            ),
            VdotBenchmarkEntity(
                id = "bench-summer-hm",
                label = "Summer Half Marathon",
                distanceMeters = 21_097.5,
                finishTimeSeconds = 5_640L, // 1:34:00
                computedVdot = VdotEngine.vdotFromRace(21_097.5, 5_640L),
                recordedAtMillis = now - 25L * 86_400_000L,
            ),
            VdotBenchmarkEntity(
                id = "bench-recent-10k",
                label = "Track 10K Time Trial",
                distanceMeters = 10_000.0,
                finishTimeSeconds = 2_520L, // 42:00
                computedVdot = VdotEngine.vdotFromRace(10_000.0, 2_520L),
                recordedAtMillis = now - 5L * 86_400_000L,
            ),
        )
        dao.upsertBenchmarks(defaultBenchmarks)
        prefs.setActivePlanId(defaultPlan.id)
        prefs.setLastVdot(vdot)
        return defaultPlan
    }

    suspend fun saveComputedPlan(
        plan: RacePlanEntity,
        elevationProfile: List<Double> = decodeElevationProfile(plan.elevationProfileJson),
    ): Pair<SplitPlanSummary, FuelPlanSummary> {
        val splitSummary = SplitCurveEngine.generateSplits(
            SplitCurveConfig(
                distanceMeters = plan.distanceMeters,
                targetTimeSeconds = plan.targetTimeSeconds,
                useMetric = plan.useMetric,
                earlyDeltaSecPerKm = plan.earlyDeltaSecPerKm,
                midDeltaSecPerKm = plan.midDeltaSecPerKm,
                lateDeltaSecPerKm = plan.lateDeltaSecPerKm,
                elevationProfileMeters = elevationProfile,
            ),
        )
        val fuelSummary = FuelPlannerEngine.generateSchedule(
            FuelPlannerConfig(
                targetTimeSeconds = plan.targetTimeSeconds,
                checkpoints = splitSummary.checkpoints,
                carbGramsPerHour = plan.carbGramsPerHour,
                fluidMlPerHour = plan.fluidMlPerHour,
                sodiumMgPerHour = plan.sodiumMgPerHour,
                gelIntervalMinutes = plan.gelIntervalMinutes,
            ),
        )
        val updatedPlan = plan.copy(
            elevationProfileJson = json.encodeToString(elevationProfile),
            updatedAtMillis = System.currentTimeMillis(),
        )
        val checkpointEntities = splitSummary.checkpoints.map { cp ->
            SplitCheckpointEntity(
                planId = updatedPlan.id,
                indexOrder = cp.indexOrder,
                distanceMarkerMeters = cp.cumulativeDistanceMeters,
                elevationMeters = cp.elevationMeters,
                elevationGainMeters = cp.elevationGainMeters,
                gradePercent = cp.gradePercent,
                targetPaceSecPerKm = cp.targetPaceSecPerKm,
                gapPaceSecPerKm = cp.gapPaceSecPerKm,
                splitDurationSeconds = cp.splitDurationSeconds,
                cumulativeSeconds = cp.cumulativeSeconds,
            )
        }
        val fuelEntities = fuelSummary.events.map { ev ->
            FuelItemEntity(
                planId = updatedPlan.id,
                triggerMinute = ev.triggerMinute,
                distanceMarkerMeters = ev.distanceMarkerMeters,
                itemType = ev.itemType.name,
                label = ev.label,
                carbsGrams = ev.carbsGrams,
                fluidMl = ev.fluidMl,
                sodiumMg = ev.sodiumMg,
                caffeineMg = ev.caffeineMg,
                notes = ev.notes,
            )
        }
        dao.savePlanWithDetails(updatedPlan, checkpointEntities, fuelEntities)
        return splitSummary to fuelSummary
    }

    suspend fun createPlan(
        name: String,
        preset: RacePreset,
        useMetric: Boolean,
        isPro: Boolean,
    ): Result<RacePlanEntity> {
        val currentCount = dao.getRacePlanCount()
        if (!isPro && currentCount >= FREE_PLAN_LIMIT) {
            return Result.failure(
                IllegalStateException("Free tier allows up to $FREE_PLAN_LIMIT plans. Upgrade to Pro for unlimited."),
            )
        }
        val now = System.currentTimeMillis()
        val plan = RacePlanEntity(
            id = "plan-${UUID.randomUUID().toString().take(8)}",
            name = name.ifBlank { "${preset.label} Race Plan" },
            distanceMeters = preset.distanceMeters,
            targetTimeSeconds = preset.defaultTargetSeconds,
            vdot = VdotEngine.vdotFromRace(preset.distanceMeters, preset.defaultTargetSeconds),
            useMetric = useMetric,
            splitStrategyType = SplitStrategyType.CUSTOM_RIBBON.name,
            earlyDeltaSecPerKm = 6.0,
            midDeltaSecPerKm = 0.0,
            lateDeltaSecPerKm = -8.0,
            carbGramsPerHour = 70,
            fluidMlPerHour = 550,
            sodiumMgPerHour = 500,
            gelIntervalMinutes = 25,
            temperatureC = 15.0,
            altitudeMeters = 100.0,
            raceDateEpochDays = LocalDate.now().plusDays(30).toEpochDay(),
            elevationProfileJson = json.encodeToString(preset.defaultElevationProfile),
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        saveComputedPlan(plan, preset.defaultElevationProfile)
        prefs.setActivePlanId(plan.id)
        return Result.success(plan)
    }

    suspend fun deletePlan(planId: String) {
        val all = dao.getAllRacePlans()
        if (all.size <= 1) return
        dao.deleteRacePlan(planId)
        val remaining = dao.getAllRacePlans()
        remaining.firstOrNull()?.let { prefs.setActivePlanId(it.id) }
    }

    suspend fun addBenchmark(
        label: String,
        distanceMeters: Double,
        finishTimeSeconds: Long,
    ): VdotBenchmarkEntity {
        val vdot = VdotEngine.vdotFromRace(distanceMeters, finishTimeSeconds)
        val item = VdotBenchmarkEntity(
            id = "bench-${UUID.randomUUID().toString().take(8)}",
            label = label.ifBlank { "Race Benchmark" }.take(60),
            distanceMeters = distanceMeters,
            finishTimeSeconds = finishTimeSeconds,
            computedVdot = vdot,
            recordedAtMillis = System.currentTimeMillis(),
        )
        dao.upsertBenchmark(item)
        prefs.setLastVdot(vdot)
        return item
    }

    suspend fun exportBackupJson(): String {
        val plans = dao.getAllRacePlans().map { plan ->
            BackupRacePlanDto(
                id = plan.id,
                name = plan.name,
                distanceMeters = plan.distanceMeters,
                targetTimeSeconds = plan.targetTimeSeconds,
                vdot = plan.vdot,
                useMetric = plan.useMetric,
                earlyDeltaSecPerKm = plan.earlyDeltaSecPerKm,
                midDeltaSecPerKm = plan.midDeltaSecPerKm,
                lateDeltaSecPerKm = plan.lateDeltaSecPerKm,
                carbGramsPerHour = plan.carbGramsPerHour,
                fluidMlPerHour = plan.fluidMlPerHour,
                sodiumMgPerHour = plan.sodiumMgPerHour,
                temperatureC = plan.temperatureC,
                altitudeMeters = plan.altitudeMeters,
                raceDateEpochDays = plan.raceDateEpochDays,
                elevationProfile = decodeElevationProfile(plan.elevationProfileJson),
            )
        }
        val benchmarks = dao.getAllBenchmarks().map { b ->
            BackupBenchmarkDto(
                id = b.id,
                label = b.label,
                distanceMeters = b.distanceMeters,
                finishTimeSeconds = b.finishTimeSeconds,
                computedVdot = b.computedVdot,
                recordedAtMillis = b.recordedAtMillis,
            )
        }
        return ExportSanitizer.encodeBackup(
            PaceBandBackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                plans = plans,
                benchmarks = benchmarks,
            ),
        )
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> {
        val decoded = ExportSanitizer.decodeBackup(rawJson)
        if (decoded.isFailure) {
            return Result.failure(decoded.exceptionOrNull() ?: IllegalArgumentException("Invalid JSON"))
        }
        val payload = decoded.getOrThrow()
        val now = System.currentTimeMillis()
        payload.plans.forEach { dto ->
            val profile = dto.elevationProfile.ifEmpty { RacePreset.MARATHON.defaultElevationProfile }
            val entity = RacePlanEntity(
                id = dto.id.ifBlank { "plan-${UUID.randomUUID().toString().take(8)}" },
                name = dto.name,
                distanceMeters = dto.distanceMeters,
                targetTimeSeconds = dto.targetTimeSeconds,
                vdot = dto.vdot,
                useMetric = dto.useMetric,
                splitStrategyType = SplitStrategyType.CUSTOM_RIBBON.name,
                earlyDeltaSecPerKm = dto.earlyDeltaSecPerKm,
                midDeltaSecPerKm = dto.midDeltaSecPerKm,
                lateDeltaSecPerKm = dto.lateDeltaSecPerKm,
                carbGramsPerHour = dto.carbGramsPerHour,
                fluidMlPerHour = dto.fluidMlPerHour,
                sodiumMgPerHour = dto.sodiumMgPerHour,
                gelIntervalMinutes = 25,
                temperatureC = dto.temperatureC,
                altitudeMeters = dto.altitudeMeters,
                raceDateEpochDays = dto.raceDateEpochDays,
                elevationProfileJson = json.encodeToString(profile),
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            saveComputedPlan(entity, profile)
        }
        val benchmarks = payload.benchmarks.map { b ->
            VdotBenchmarkEntity(
                id = b.id.ifBlank { "bench-${UUID.randomUUID().toString().take(8)}" },
                label = b.label.take(60),
                distanceMeters = b.distanceMeters.coerceIn(400.0, 250_000.0),
                finishTimeSeconds = b.finishTimeSeconds.coerceIn(45L, 360_000L),
                computedVdot = b.computedVdot.coerceIn(VdotEngine.MIN_VDOT, VdotEngine.MAX_VDOT),
                recordedAtMillis = b.recordedAtMillis,
            )
        }
        if (benchmarks.isNotEmpty()) dao.upsertBenchmarks(benchmarks)
        return Result.success(payload.plans.size)
    }

    fun decodeElevationProfile(rawJson: String): List<Double> =
        runCatching { json.decodeFromString<List<Double>>(rawJson) }
            .getOrDefault(RacePreset.MARATHON.defaultElevationProfile)

    companion object {
        const val FREE_PLAN_LIMIT = 2
    }
}
