package com.northfield.paceband.ui.panes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.northfield.paceband.R
import com.northfield.paceband.data.local.RacePlanEntity
import com.northfield.paceband.data.local.VdotBenchmarkEntity
import com.northfield.paceband.domain.DeratedPaceResult
import com.northfield.paceband.domain.RacePreset
import com.northfield.paceband.domain.TrainingPaceZone
import com.northfield.paceband.domain.UnitFormatters
import com.northfield.paceband.ui.theme.PaceBandPalette
import kotlin.math.abs

@Composable
fun VdotPane(
    computedVdot: Double,
    zones: List<TrainingPaceZone>,
    benchmarks: List<VdotBenchmarkEntity>,
    activePlan: RacePlanEntity?,
    deratedPace: DeratedPaceResult,
    useMetric: Boolean,
    isPro: Boolean,
    onComputeVdot: (distanceMeters: Double, timeSeconds: Long, applyToPlan: Boolean) -> Unit,
    onLogBenchmark: (label: String, distanceMeters: Double, timeSeconds: Long) -> Unit,
    onUpdateEnvironment: (tempC: Double, altitudeM: Double) -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedDist by rememberSaveable { mutableDoubleStateOf(10_000.0) }
    var minutesInput by rememberSaveable { mutableStateOf("42") }
    var secondsInput by rememberSaveable { mutableStateOf("00") }

    val parsedSeconds = ((minutesInput.toLongOrNull() ?: 0L) * 60L + (secondsInput.toLongOrNull() ?: 0L))
        .coerceIn(60L, 180_000L)
    val presetMatch = RacePreset.entries.find { abs(it.distanceMeters - selectedDist) < 120.0 }
    val benchmarkLabel = stringResource(R.string.vdot_time_trial_fmt, presetMatch?.label ?: "Race")

    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("vdot_zones_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            VdotCalculatorCard(
                computedVdot = computedVdot,
                selectedDist = selectedDist,
                minutesInput = minutesInput,
                secondsInput = secondsInput,
                onSelectDist = { selectedDist = it },
                onMinutesChange = { minutesInput = it.filter(Char::isDigit).take(3) },
                onSecondsChange = { secondsInput = it.filter(Char::isDigit).take(2) },
                onCompute = { apply -> onComputeVdot(selectedDist, parsedSeconds, apply) },
                onLogBenchmark = { onLogBenchmark(benchmarkLabel, selectedDist, parsedSeconds) },
            )
        }
        items(zones, key = { it.type.code }) { zone ->
            TrainingZoneRowCard(zone = zone, useMetric = useMetric)
        }
        item {
            VdotProgressionCard(benchmarks = benchmarks, isPro = isPro, onOpenPaywall = onOpenPaywall)
        }
        item {
            EnvironmentDeratingCard(
                plan = activePlan,
                derated = deratedPace,
                useMetric = useMetric,
                isPro = isPro,
                onUpdateEnvironment = onUpdateEnvironment,
                onOpenPaywall = onOpenPaywall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VdotCalculatorCard(
    computedVdot: Double,
    selectedDist: Double,
    minutesInput: String,
    secondsInput: String,
    onSelectDist: (Double) -> Unit,
    onMinutesChange: (String) -> Unit,
    onSecondsChange: (String) -> Unit,
    onCompute: (applyToPlan: Boolean) -> Unit,
    onLogBenchmark: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VdotScoreHeader(computedVdot = computedVdot, onLogBenchmark = onLogBenchmark)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val presets = listOf(RacePreset.FIVE_K, RacePreset.TEN_K, RacePreset.HALF_MARATHON, RacePreset.MARATHON)
            presets.forEach { preset ->
                FilterChip(
                    selected = abs(selectedDist - preset.distanceMeters) < 120.0,
                    onClick = { onSelectDist(preset.distanceMeters) },
                    label = { Text(preset.label) },
                    modifier = Modifier.testTag("vdot_dist_${preset.name.lowercase()}"),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = minutesInput,
                onValueChange = onMinutesChange,
                label = { Text(stringResource(R.string.vdot_total_min)) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("vdot_minutes_input"),
            )
            OutlinedTextField(
                value = secondsInput,
                onValueChange = onSecondsChange,
                label = { Text(stringResource(R.string.vdot_sec)) },
                singleLine = true,
                modifier = Modifier.weight(0.7f).testTag("vdot_seconds_input"),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = { onCompute(false) },
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("vdot_calculate_button"),
            ) {
                Text(stringResource(R.string.vdot_calculate_zones))
            }
            FilledTonalButton(
                onClick = { onCompute(true) },
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("vdot_sync_plan_button"),
            ) {
                Text(stringResource(R.string.vdot_apply_goal))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VdotScoreHeader(
    computedVdot: Double,
    onLogBenchmark: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column {
            Text(
                text = stringResource(R.string.vdot_jack_daniels_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = UnitFormatters.formatDecimal(computedVdot, 1),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("vdot_score_text"),
            )
        }
        OutlinedButton(
            onClick = onLogBenchmark,
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("vdot_log_benchmark_button"),
        ) {
            Text(stringResource(R.string.vdot_save_benchmark))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainingZoneRowCard(zone: TrainingPaceZone, useMetric: Boolean) {
    val fast = UnitFormatters.formatPaceShort(zone.fastPaceSecPerKm, useMetric)
    val slow = UnitFormatters.formatPace(zone.slowPaceSecPerKm, useMetric)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(modifier = Modifier.padding(end = 8.dp)) {
            Text(
                text = "${zone.type.code} · ${zone.type.title}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = zone.type.purpose,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "$fast – $slow",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun VdotProgressionCard(
    benchmarks: List<VdotBenchmarkEntity>,
    isPro: Boolean,
    onOpenPaywall: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vdot_progression_header),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (!isPro) {
                FilledTonalButton(
                    onClick = onOpenPaywall,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.tier_pro))
                }
            }
        }
        if (!isPro) {
            Text(
                text = stringResource(R.string.vdot_progression_locked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (benchmarks.size >= 2) {
            VdotProgressionChart(benchmarks = benchmarks)
        } else {
            Text(
                text = stringResource(R.string.vdot_progression_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VdotProgressionChart(benchmarks: List<VdotBenchmarkEntity>) {
    val lineColor = PaceBandPalette.BrandRibbonOrange
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small)
            .border(1.dp, gridColor, MaterialTheme.shapes.small),
    ) {
        val pad = 16.dp.toPx()
        val minV = (benchmarks.minOf { it.computedVdot } - 2.0).coerceAtLeast(20.0)
        val maxV = (benchmarks.maxOf { it.computedVdot } + 2.0).coerceAtMost(85.0)
        val span = (maxV - minV).coerceAtLeast(2.0)
        val path = Path()
        benchmarks.forEachIndexed { idx, item ->
            val x = pad + (size.width - pad * 2) * (idx.toFloat() / (benchmarks.size - 1))
            val norm = ((item.computedVdot - minV) / span).toFloat()
            val y = size.height - pad - norm * (size.height - pad * 2)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(lineColor, radius = 4.5.dp.toPx(), center = Offset(x, y))
        }
        drawPath(path, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
    }
    benchmarks.takeLast(3).forEach { b ->
        val vdotTxt = UnitFormatters.formatDecimal(b.computedVdot, 1)
        val timeTxt = UnitFormatters.formatDuration(b.finishTimeSeconds)
        Text(
            text = stringResource(R.string.vdot_benchmark_row_fmt, b.label, vdotTxt, timeTxt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnvironmentDeratingCard(
    plan: RacePlanEntity?,
    derated: DeratedPaceResult,
    useMetric: Boolean,
    isPro: Boolean,
    onUpdateEnvironment: (tempC: Double, altitudeM: Double) -> Unit,
    onOpenPaywall: () -> Unit,
) {
    val temp = plan?.temperatureC ?: 15.0
    val alt = plan?.altitudeMeters ?: 100.0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vdot_derating_header),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (!isPro) {
                FilledTonalButton(
                    onClick = onOpenPaywall,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.tier_pro))
                }
            }
        }
        if (!isPro) {
            Text(
                text = stringResource(R.string.vdot_derating_locked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val adjPace = UnitFormatters.formatPace(derated.adjustedPaceSecPerKm, useMetric)
            val penTxt = UnitFormatters.formatDecimal(derated.totalPenaltyPercent, 1)
            val bump = derated.recommendedFluidBumpMlPerHr
            Text(
                text = stringResource(R.string.vdot_derated_result_fmt, adjPace, penTxt, bump),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledTonalButton(
                    onClick = { onUpdateEnvironment(temp - 3.0, alt) },
                    modifier = Modifier.sizeIn(minHeight = 44.dp),
                ) { Text("${temp.toInt()}°C -3") }
                FilledTonalButton(
                    onClick = { onUpdateEnvironment(temp + 3.0, alt) },
                    modifier = Modifier.sizeIn(minHeight = 44.dp),
                ) { Text("${temp.toInt()}°C +3") }
                FilledTonalButton(
                    onClick = { onUpdateEnvironment(temp, (alt - 500.0).coerceAtLeast(0.0)) },
                    modifier = Modifier.sizeIn(minHeight = 44.dp),
                ) { Text("${alt.toInt()}m -500") }
                FilledTonalButton(
                    onClick = { onUpdateEnvironment(temp, alt + 500.0) },
                    modifier = Modifier.sizeIn(minHeight = 44.dp),
                ) { Text("${alt.toInt()}m +500") }
            }
        }
    }
}
