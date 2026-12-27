package com.northfield.paceband.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.northfield.paceband.PaceBandApp
import com.northfield.paceband.data.RacePlanRepository
import com.northfield.paceband.data.local.RacePlanEntity
import com.northfield.paceband.data.local.ThemeMode
import com.northfield.paceband.data.local.UserPreferences
import com.northfield.paceband.data.local.VdotBenchmarkEntity
import com.northfield.paceband.domain.DeratedPaceResult
import com.northfield.paceband.domain.ExportSanitizer
import com.northfield.paceband.domain.FuelPlanSummary
import com.northfield.paceband.domain.FuelPlannerConfig
import com.northfield.paceband.domain.FuelPlannerEngine
import com.northfield.paceband.domain.RacePreset
import com.northfield.paceband.domain.ShareStrategyInput
import com.northfield.paceband.domain.SplitCurveConfig
import com.northfield.paceband.domain.SplitCurveEngine
import com.northfield.paceband.domain.SplitPlanSummary
import com.northfield.paceband.domain.SplitStrategyType
import com.northfield.paceband.domain.TrainingPaceZone
import com.northfield.paceband.domain.VdotEngine
import com.northfield.paceband.platform.AiCourseFuelAnalysis
import com.northfield.paceband.platform.CloudSyncState
import com.northfield.paceband.platform.EntitlementState
import com.northfield.paceband.widget.PaceBandGlanceWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WorkspacePane(val label: String) {
    SPLITS("Pace Splits"),
    FUEL("Fuel Timeline"),
    VDOT("VDOT Zones"),
    AI("AI Course"),
}

data class PaceBandUiState(
    val isLoading: Boolean = true,
    val activePane: WorkspacePane = WorkspacePane.SPLITS,
    val plans: List<RacePlanEntity> = emptyList(),
    val activePlan: RacePlanEntity? = null,
    val elevationProfile: List<Double> = RacePreset.MARATHON.defaultElevationProfile,
    val splitSummary: SplitPlanSummary? = null,
    val fuelSummary: FuelPlanSummary? = null,
    val benchmarks: List<VdotBenchmarkEntity> = emptyList(),
    val vdotInputDistanceMeters: Double = 10_000.0,
    val vdotInputTimeSeconds: Long = 2_520L,
    val computedVdot: Double = 49.6,
    val trainingZones: List<TrainingPaceZone> = VdotEngine.trainingZones(49.6),
    val deratedPaceResult: DeratedPaceResult = VdotEngine.deratePaceForEnvironment(277.0, 14.0, 80.0),
    val aiAnalysis: AiCourseFuelAnalysis? = null,
    val aiBusy: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val entitlement: EntitlementState = EntitlementState(),
    val cloudSync: CloudSyncState = CloudSyncState(),
    val showNewPlanDialog: Boolean = false,
    val showPaywallSheet: Boolean = false,
    val showExportSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val statusMessage: String? = null,
)

class PaceBandViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val app = application as PaceBandApp
    private val repo: RacePlanRepository = app.racePlanRepository
    private val prefs = app.preferencesRepository
    private val entitlementRepo = app.entitlementRepository
    private val aiParser = app.courseAiParser
    private val cloudSyncRepo = app.cloudSyncRepository

    private val initialPane = savedStateHandle.get<String>(KEY_ACTIVE_PANE)
        ?.let { name -> WorkspacePane.entries.find { it.name == name } }
        ?: WorkspacePane.SPLITS

    private val _uiState = MutableStateFlow(
        PaceBandUiState(
            activePane = initialPane,
            vdotInputDistanceMeters = savedStateHandle.get<Double>(KEY_VDOT_DIST) ?: 10_000.0,
            vdotInputTimeSeconds = savedStateHandle.get<Long>(KEY_VDOT_TIME) ?: 2_520L,
        ),
    )
    val uiState: StateFlow<PaceBandUiState> = _uiState.asStateFlow()

    private var persistJob: Job? = null

    @Volatile
    private var hasPendingLocalPlanEdit = false

    init {
        viewModelScope.launch {
            repo.ensureSeeded()
            combine(
                repo.observePlans(),
                repo.observeBenchmarks(),
                prefs.preferencesFlow,
                entitlementRepo.state,
                cloudSyncRepo.state,
            ) { plans, benchmarks, userPrefs, entitlement, cloud ->
                WorkspaceSources(plans, benchmarks, userPrefs, entitlement, cloud)
            }.collect { src ->
                val plans = src.plans
                val benchmarks = src.benchmarks
                val userPrefs = src.preferences
                val entitlement = src.entitlement
                val cloud = src.cloud
                val currentActive = _uiState.value.activePlan
                val dbPlan = plans.find { it.id == userPrefs.activePlanId }
                    ?: currentActive?.let { cur -> plans.find { it.id == cur.id } }
                    ?: plans.firstOrNull()
                val resolvedPlan = if (
                    hasPendingLocalPlanEdit && currentActive != null && dbPlan?.id == currentActive.id
                ) {
                    currentActive
                } else {
                    dbPlan
                }

                val profile = resolvedPlan?.let { repo.decodeElevationProfile(it.elevationProfileJson) }
                    ?: RacePreset.MARATHON.defaultElevationProfile

                val splits = resolvedPlan?.let { computeSplits(it, profile, userPrefs.useMetric) }
                val fuel = if (resolvedPlan != null && splits != null) {
                    computeFuel(resolvedPlan, splits)
                } else {
                    null
                }

                val activeVdot = resolvedPlan?.vdot ?: userPrefs.lastVdot
                val avgPace = splits?.averagePaceSecPerKm ?: 277.0
                val derated = VdotEngine.deratePaceForEnvironment(
                    basePaceSecPerKm = avgPace,
                    temperatureC = resolvedPlan?.temperatureC ?: 15.0,
                    altitudeMeters = resolvedPlan?.altitudeMeters ?: 100.0,
                )

                _uiState.update { prev ->
                    prev.copy(
                        isLoading = false,
                        plans = plans,
                        activePlan = resolvedPlan,
                        elevationProfile = profile,
                        splitSummary = splits,
                        fuelSummary = fuel,
                        benchmarks = benchmarks,
                        computedVdot = activeVdot,
                        trainingZones = VdotEngine.trainingZones(activeVdot),
                        deratedPaceResult = derated,
                        preferences = userPrefs,
                        entitlement = entitlement,
                        cloudSync = cloud,
                    )
                }
            }
        }
    }

    fun selectPane(pane: WorkspacePane) {
        savedStateHandle[KEY_ACTIVE_PANE] = pane.name
        _uiState.update { it.copy(activePane = pane) }
    }

    fun selectPlan(planId: String) {
        viewModelScope.launch {
            prefs.setActivePlanId(planId)
            PaceBandGlanceWidget.refreshAll(app)
        }
    }

    fun toggleMetricUnit() {
        val current = _uiState.value.preferences.useMetric
        val next = !current
        viewModelScope.launch {
            prefs.setUseMetric(next)
            val active = _uiState.value.activePlan
            if (active != null) {
                savePlanImmediate(active.copy(useMetric = next))
            }
        }
    }

    fun applyDistancePreset(preset: RacePreset) {
        val active = _uiState.value.activePlan ?: return
        val predictedSeconds = VdotEngine.predictRaceTimeSeconds(active.vdot, preset.distanceMeters)
        val updated = active.copy(
            name = "${preset.label} Strategy",
            distanceMeters = preset.distanceMeters,
            targetTimeSeconds = predictedSeconds,
        )
        updatePlanWithElevation(updated, preset.defaultElevationProfile)
    }

    fun updateTargetTime(deltaSeconds: Long) {
        val active = _uiState.value.activePlan ?: return
        val nextSeconds = (active.targetTimeSeconds + deltaSeconds).coerceIn(300L, 180_000L)
        val nextVdot = VdotEngine.vdotFromRace(active.distanceMeters, nextSeconds)
        val updated = active.copy(targetTimeSeconds = nextSeconds, vdot = nextVdot)
        updatePlanDebounced(updated)
    }

    fun setTargetTimeExact(targetSeconds: Long) {
        val active = _uiState.value.activePlan ?: return
        val clamped = targetSeconds.coerceIn(300L, 180_000L)
        val nextVdot = VdotEngine.vdotFromRace(active.distanceMeters, clamped)
        val updated = active.copy(targetTimeSeconds = clamped, vdot = nextVdot)
        updatePlanWithElevation(updated, _uiState.value.elevationProfile)
    }

    fun updateSplitHandles(earlyDelta: Double, midDelta: Double, lateDelta: Double) {
        val active = _uiState.value.activePlan ?: return
        val updated = active.copy(
            splitStrategyType = SplitStrategyType.CUSTOM_RIBBON.name,
            earlyDeltaSecPerKm = earlyDelta.coerceIn(-25.0, 25.0),
            midDeltaSecPerKm = midDelta.coerceIn(-20.0, 20.0),
            lateDeltaSecPerKm = lateDelta.coerceIn(-25.0, 25.0),
        )
        updatePlanDebounced(updated)
    }

    fun applySplitStrategyPreset(strategy: SplitStrategyType) {
        val (e, m, l) = when (strategy) {
            SplitStrategyType.EVEN -> Triple(0.0, 0.0, 0.0)
            SplitStrategyType.NEGATIVE_3 -> Triple(8.0, 0.0, -10.0)
            SplitStrategyType.CONSERVATIVE_ULTRA -> Triple(14.0, 2.0, -12.0)
            SplitStrategyType.CUSTOM_RIBBON -> Triple(6.0, 0.0, -8.0)
        }
        updateSplitHandles(e, m, l)
    }

    fun updateFuelTargets(
        carbsPerHr: Int,
        fluidPerHr: Int,
        sodiumPerHr: Int,
        gelIntervalMin: Int,
    ) {
        val active = _uiState.value.activePlan ?: return
        val updated = active.copy(
            carbGramsPerHour = carbsPerHr.coerceIn(20, 120),
            fluidMlPerHour = fluidPerHr.coerceIn(150, 1_200),
            sodiumMgPerHour = sodiumPerHr.coerceIn(100, 1_500),
            gelIntervalMinutes = gelIntervalMin.coerceIn(15, 60),
        )
        updatePlanDebounced(updated)
    }

    fun updateEnvironment(temperatureC: Double, altitudeMeters: Double) {
        val active = _uiState.value.activePlan ?: return
        val updated = active.copy(
            temperatureC = temperatureC.coerceIn(-10.0, 45.0),
            altitudeMeters = altitudeMeters.coerceIn(0.0, 4500.0),
        )
        updatePlanDebounced(updated)
    }

    fun calculateVdot(distanceMeters: Double, timeSeconds: Long, applyToActivePlan: Boolean) {
        val safeDist = distanceMeters.coerceIn(400.0, 250_000.0)
        val safeTime = timeSeconds.coerceIn(45L, 360_000L)
        savedStateHandle[KEY_VDOT_DIST] = safeDist
        savedStateHandle[KEY_VDOT_TIME] = safeTime
        val vdot = VdotEngine.vdotFromRace(safeDist, safeTime)
        val zones = VdotEngine.trainingZones(vdot)
        _uiState.update {
            it.copy(
                vdotInputDistanceMeters = safeDist,
                vdotInputTimeSeconds = safeTime,
                computedVdot = vdot,
                trainingZones = zones,
            )
        }
        viewModelScope.launch {
            prefs.setLastVdot(vdot)
            if (applyToActivePlan) {
                val active = _uiState.value.activePlan
                if (active != null) {
                    val goalTime = VdotEngine.predictRaceTimeSeconds(vdot, active.distanceMeters)
                    savePlanImmediate(active.copy(vdot = vdot, targetTimeSeconds = goalTime))
                    postMessage("Synced VDOT ${"%.1f".format(vdot)} to ${active.name}")
                }
            }
            PaceBandGlanceWidget.refreshAll(app)
        }
    }

    fun logVdotBenchmark(label: String, distanceMeters: Double, finishSeconds: Long) {
        viewModelScope.launch {
            val saved = repo.addBenchmark(label, distanceMeters, finishSeconds)
            postMessage("Logged benchmark: ${saved.label} (VDOT ${"%.1f".format(saved.computedVdot)})")
        }
    }

    fun createNewPlan(name: String, preset: RacePreset) {
        val state = _uiState.value
        viewModelScope.launch {
            val res = repo.createPlan(
                name = name,
                preset = preset,
                useMetric = state.preferences.useMetric,
                isPro = state.entitlement.isPro,
            )
            res.onSuccess {
                _uiState.update { it.copy(showNewPlanDialog = false) }
                PaceBandGlanceWidget.refreshAll(app)
                postMessage("Created ${it.name}")
            }.onFailure { err ->
                _uiState.update { it.copy(showNewPlanDialog = false, showPaywallSheet = true) }
                postMessage(err.message ?: "Upgrade to Pro for unlimited race plans.")
            }
        }
    }

    fun deleteActivePlan() {
        val active = _uiState.value.activePlan ?: return
        if (_uiState.value.plans.size <= 1) {
            postMessage("Keep at least one active race plan.")
            return
        }
        viewModelScope.launch {
            repo.deletePlan(active.id)
            PaceBandGlanceWidget.refreshAll(app)
            postMessage("Deleted ${active.name}")
        }
    }

    fun runAiCourseScan(bytes: ByteArray?, mimeType: String?, notes: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(aiBusy = true) }
            val result = aiParser.analyzeCourseAndGel(bytes, mimeType, notes)
            result.onSuccess { analysis ->
                _uiState.update {
                    it.copy(
                        aiBusy = false,
                        aiAnalysis = analysis,
                        statusMessage = if (analysis.isOfflinePreview) {
                            "Parsed with offline Gemini preview model."
                        } else {
                            "Parsed live via Gemini 2.5 Flash."
                        },
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(aiBusy = false, statusMessage = err.message ?: "AI analysis failed.")
                }
            }
        }
    }

    fun applyAiAnalysisToActivePlan() {
        val analysis = _uiState.value.aiAnalysis ?: return
        val active = _uiState.value.activePlan ?: return
        val predicted = VdotEngine.predictRaceTimeSeconds(active.vdot, analysis.distanceMeters)
        val updated = active.copy(
            name = analysis.courseTitle.take(60),
            distanceMeters = analysis.distanceMeters.coerceIn(400.0, 250_000.0),
            targetTimeSeconds = predicted,
            earlyDeltaSecPerKm = analysis.recommendedEarlyDeltaSecPerKm.coerceIn(-25.0, 25.0),
            midDeltaSecPerKm = analysis.recommendedMidDeltaSecPerKm.coerceIn(-20.0, 20.0),
            lateDeltaSecPerKm = analysis.recommendedLateDeltaSecPerKm.coerceIn(-25.0, 25.0),
            carbGramsPerHour = analysis.carbGramsPerHour.coerceIn(20, 120),
            fluidMlPerHour = analysis.fluidMlPerHour.coerceIn(150, 1_200),
            sodiumMgPerHour = analysis.sodiumMgPerHour.coerceIn(100, 1_500),
        )
        val profile = analysis.elevationSamplesMeters.ifEmpty { _uiState.value.elevationProfile }
        updatePlanWithElevation(updated, profile)
        _uiState.update { it.copy(activePane = WorkspacePane.SPLITS) }
        postMessage("Applied AI course & fuel schedule to ${updated.name}")
    }

    fun exportCsvString(): String {
        val state = _uiState.value
        val plan = state.activePlan
        val splits = state.splitSummary
        val fuel = state.fuelSummary
        return if (plan == null || splits == null || fuel == null) {
            ""
        } else {
            ExportSanitizer.exportSplitsCsv(
                planName = plan.name,
                useMetric = state.preferences.useMetric,
                checkpoints = splits.checkpoints,
                fuelEvents = fuel.events,
            )
        }
    }

    fun exportShareText(): String {
        val state = _uiState.value
        val plan = state.activePlan
        val splits = state.splitSummary
        val fuel = state.fuelSummary
        return if (plan == null || splits == null || fuel == null) {
            ""
        } else {
            ExportSanitizer.exportShareSummary(
                ShareStrategyInput(
                    planName = plan.name,
                    vdot = plan.vdot,
                    targetTimeSeconds = plan.targetTimeSeconds,
                    useMetric = state.preferences.useMetric,
                    splitSummary = splits,
                    fuelSummary = fuel,
                ),
            )
        }
    }

    suspend fun exportBackupJson(): String = repo.exportBackupJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            repo.importBackupJson(rawJson)
                .onSuccess { count -> postMessage("Imported $count race plan(s) cleanly.") }
                .onFailure { err -> postMessage("Import blocked: ${err.message}") }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefs.setDynamicColor(enabled) }
    }

    fun setProPreviewEnabled(enabled: Boolean) {
        entitlementRepo.setProPreviewEnabled(enabled)
    }

    fun purchasePro(activity: Activity, sku: com.northfield.paceband.platform.BillingSku) {
        entitlementRepo.launchPurchase(activity, sku)
    }

    fun restorePurchases() {
        entitlementRepo.restorePurchases()
    }

    fun onResume() {
        entitlementRepo.refreshPurchases()
        cloudSyncRepo.refreshAuthState()
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            cloudSyncRepo.signInWithGoogle(activity)
        }
    }

    fun syncCloudNow() {
        if (!_uiState.value.entitlement.isPro) {
            _uiState.update { it.copy(showPaywallSheet = true) }
            return
        }
        viewModelScope.launch {
            cloudSyncRepo.syncNow()
        }
    }

    fun signOutCloud() {
        cloudSyncRepo.signOut()
    }

    fun setShowNewPlanDialog(show: Boolean) {
        _uiState.update { it.copy(showNewPlanDialog = show) }
    }

    fun setShowPaywallSheet(show: Boolean) {
        _uiState.update { it.copy(showPaywallSheet = show) }
    }

    fun setShowExportSheet(show: Boolean) {
        _uiState.update { it.copy(showExportSheet = show) }
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
        entitlementRepo.clearStatusMessage()
    }

    fun postMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun updatePlanDebounced(updatedPlan: RacePlanEntity) {
        hasPendingLocalPlanEdit = true
        val profile = _uiState.value.elevationProfile
        val splits = computeSplits(updatedPlan, profile, _uiState.value.preferences.useMetric)
        val fuel = computeFuel(updatedPlan, splits)
        val derated = VdotEngine.deratePaceForEnvironment(
            splits.averagePaceSecPerKm,
            updatedPlan.temperatureC,
            updatedPlan.altitudeMeters,
        )
        _uiState.update {
            it.copy(
                activePlan = updatedPlan,
                splitSummary = splits,
                fuelSummary = fuel,
                computedVdot = updatedPlan.vdot,
                trainingZones = VdotEngine.trainingZones(updatedPlan.vdot),
                deratedPaceResult = derated,
            )
        }
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(250L)
            repo.saveComputedPlan(updatedPlan, profile)
            hasPendingLocalPlanEdit = false
            PaceBandGlanceWidget.refreshAll(app)
        }
    }

    private fun updatePlanWithElevation(updatedPlan: RacePlanEntity, profile: List<Double>) {
        persistJob?.cancel()
        hasPendingLocalPlanEdit = false
        viewModelScope.launch {
            repo.saveComputedPlan(updatedPlan, profile)
            PaceBandGlanceWidget.refreshAll(app)
        }
    }

    private suspend fun savePlanImmediate(plan: RacePlanEntity) {
        persistJob?.cancel()
        hasPendingLocalPlanEdit = false
        repo.saveComputedPlan(plan, _uiState.value.elevationProfile)
        PaceBandGlanceWidget.refreshAll(app)
    }

    private fun computeSplits(
        plan: RacePlanEntity,
        profile: List<Double>,
        useMetric: Boolean,
    ): SplitPlanSummary = SplitCurveEngine.generateSplits(
        SplitCurveConfig(
            distanceMeters = plan.distanceMeters,
            targetTimeSeconds = plan.targetTimeSeconds,
            useMetric = useMetric,
            earlyDeltaSecPerKm = plan.earlyDeltaSecPerKm,
            midDeltaSecPerKm = plan.midDeltaSecPerKm,
            lateDeltaSecPerKm = plan.lateDeltaSecPerKm,
            elevationProfileMeters = profile,
        ),
    )

    companion object {
        private const val KEY_ACTIVE_PANE = "active_pane"
        private const val KEY_VDOT_DIST = "vdot_dist"
        private const val KEY_VDOT_TIME = "vdot_time"
    }

    private fun computeFuel(plan: RacePlanEntity, splits: SplitPlanSummary): FuelPlanSummary =
        FuelPlannerEngine.generateSchedule(
            FuelPlannerConfig(
                targetTimeSeconds = plan.targetTimeSeconds,
                checkpoints = splits.checkpoints,
                carbGramsPerHour = plan.carbGramsPerHour,
                fluidMlPerHour = plan.fluidMlPerHour,
                sodiumMgPerHour = plan.sodiumMgPerHour,
                gelIntervalMinutes = plan.gelIntervalMinutes,
            ),
        )
}

private data class WorkspaceSources(
    val plans: List<RacePlanEntity>,
    val benchmarks: List<VdotBenchmarkEntity>,
    val preferences: UserPreferences,
    val entitlement: EntitlementState,
    val cloud: CloudSyncState,
)
