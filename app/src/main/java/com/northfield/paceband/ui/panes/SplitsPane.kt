package com.northfield.paceband.ui.panes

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.paceband.R
import com.northfield.paceband.data.local.RacePlanEntity
import com.northfield.paceband.domain.ComputedFuelEvent
import com.northfield.paceband.domain.ComputedSplitCheckpoint
import com.northfield.paceband.domain.FuelPlanSummary
import com.northfield.paceband.domain.RacePreset
import com.northfield.paceband.domain.SplitPlanSummary
import com.northfield.paceband.domain.SplitStrategyType
import com.northfield.paceband.domain.UnitFormatters
import com.northfield.paceband.domain.VdotEngine
import kotlin.math.abs

@Composable
fun SplitsPane(
    plan: RacePlanEntity?,
    splitSummary: SplitPlanSummary?,
    fuelSummary: FuelPlanSummary?,
    useMetric: Boolean,
    canDelete: Boolean,
    onSelectPreset: (RacePreset) -> Unit,
    onSelectStrategy: (SplitStrategyType) -> Unit,
    onAdjustTargetTime: (Long) -> Unit,
    onDeletePlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (plan == null || splitSummary == null) {
        Column(modifier = modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.splits_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val fuelEvents = fuelSummary?.events.orEmpty()
    val unitLabel = stringResource(if (useMetric) R.string.unit_km else R.string.unit_mi)

    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("splits_ledger_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TargetAndPresetsCard(
                plan = plan,
                totalGainMeters = splitSummary.totalElevationGainMeters,
                useMetric = useMetric,
                canDelete = canDelete,
                onSelectPreset = onSelectPreset,
                onSelectStrategy = onSelectStrategy,
                onAdjustTargetTime = onAdjustTargetTime,
                onDeletePlan = onDeletePlan,
            )
        }
        item { SplitLedgerHeaderRow(unitLabel = unitLabel) }
        items(splitSummary.checkpoints, key = { it.indexOrder }) { cp ->
            SplitLedgerRow(
                checkpoint = cp,
                useMetric = useMetric,
                fuelBadge = findNearestFuelCue(cp, fuelEvents, useMetric),
            )
        }
    }
}

@Composable
private fun TargetAndPresetsCard(
    plan: RacePlanEntity,
    totalGainMeters: Double,
    useMetric: Boolean,
    canDelete: Boolean,
    onSelectPreset: (RacePreset) -> Unit,
    onSelectStrategy: (SplitStrategyType) -> Unit,
    onAdjustTargetTime: (Long) -> Unit,
    onDeletePlan: () -> Unit,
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.splits_goal_finish_fmt,
                        UnitFormatters.formatDistance(plan.distanceMeters, useMetric),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = UnitFormatters.formatDuration(plan.targetTimeSeconds),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("goal_finish_time_text"),
                )
                Text(
                    text = stringResource(
                        R.string.splits_vdot_climb_fmt,
                        UnitFormatters.formatDecimal(plan.vdot, 1),
                        totalGainMeters.toInt(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            GoalAdjustButtons(onAdjustTargetTime = onAdjustTargetTime)
        }
        PresetAndStrategyChips(
            distanceMeters = plan.distanceMeters,
            earlyDelta = plan.earlyDeltaSecPerKm,
            lateDelta = plan.lateDeltaSecPerKm,
            onSelectPreset = onSelectPreset,
            onSelectStrategy = onSelectStrategy,
        )
        if (canDelete) {
            OutlinedButton(
                onClick = onDeletePlan,
                modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("delete_plan_button"),
            ) {
                Text(stringResource(R.string.action_delete_active_plan))
            }
        }
    }
}

@Composable
private fun GoalAdjustButtons(onAdjustTargetTime: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilledTonalButton(
            onClick = { onAdjustTargetTime(-60L) },
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("goal_minus_1m"),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text("-1m", style = MaterialTheme.typography.labelLarge)
        }
        FilledTonalButton(
            onClick = { onAdjustTargetTime(60L) },
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("goal_plus_1m"),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text("+1m", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetAndStrategyChips(
    distanceMeters: Double,
    earlyDelta: Double,
    lateDelta: Double,
    onSelectPreset: (RacePreset) -> Unit,
    onSelectStrategy: (SplitStrategyType) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RacePreset.entries.forEach { preset ->
            val selected = abs(distanceMeters - preset.distanceMeters) < 120.0
            FilterChip(
                selected = selected,
                onClick = { onSelectPreset(preset) },
                label = { Text(preset.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("preset_${preset.name.lowercase()}"),
            )
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            SplitStrategyType.EVEN,
            SplitStrategyType.NEGATIVE_3,
            SplitStrategyType.CONSERVATIVE_ULTRA,
        ).forEach { strategy ->
            val selected = abs(earlyDelta - strategy.earlyDeltaSecPerKm) < 0.5 &&
                abs(lateDelta - strategy.lateDeltaSecPerKm) < 0.5
            FilterChip(
                selected = selected,
                onClick = { onSelectStrategy(strategy) },
                label = { Text(strategy.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("strategy_${strategy.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun SplitLedgerHeaderRow(unitLabel: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = unitLabel,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.8f),
        )
        Text(
            text = stringResource(R.string.splits_col_grade),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.9f),
        )
        Text(
            text = stringResource(R.string.splits_col_pace_gap),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.6f),
        )
        Text(
            text = stringResource(R.string.splits_col_elapsed),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.3f),
        )
    }
}

@Composable
private fun SplitLedgerRow(
    checkpoint: ComputedSplitCheckpoint,
    useMetric: Boolean,
    fuelBadge: ComputedFuelEvent?,
) {
    val distValue = if (useMetric) {
        checkpoint.cumulativeDistanceMeters / 1000.0
    } else {
        checkpoint.cumulativeDistanceMeters / VdotEngine.METERS_PER_MILE
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = UnitFormatters.formatDecimal(distValue, 1),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.8f),
            )
            Text(
                text = UnitFormatters.formatSignedPercent(checkpoint.gradePercent),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (checkpoint.gradePercent > 2.0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.weight(0.9f),
            )
            Column(modifier = Modifier.weight(1.6f)) {
                Text(
                    text = UnitFormatters.formatPace(checkpoint.targetPaceSecPerKm, useMetric),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.splits_gap_fmt,
                        UnitFormatters.formatPaceShort(checkpoint.gapPaceSecPerKm, useMetric),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(modifier = Modifier.weight(1.3f), horizontalAlignment = Alignment.End) {
                Text(
                    text = UnitFormatters.formatDuration(checkpoint.cumulativeSeconds),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "+${UnitFormatters.formatDuration(checkpoint.splitDurationSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (fuelBadge != null) {
            SplitFuelCueRow(fuelBadge = fuelBadge)
        }
    }
}

@Composable
private fun SplitFuelCueRow(fuelBadge: ComputedFuelEvent) {
    Spacer(modifier = Modifier.height(6.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(4.dp))
    val cueText = stringResource(
        R.string.splits_fuel_cue_fmt,
        fuelBadge.triggerMinute,
        fuelBadge.label,
        fuelBadge.carbsGrams,
        fuelBadge.sodiumMg,
    )
    Text(
        text = cueText,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
    )
}

private fun findNearestFuelCue(
    cp: ComputedSplitCheckpoint,
    fuelEvents: List<ComputedFuelEvent>,
    useMetric: Boolean,
): ComputedFuelEvent? {
    val tolerance = if (useMetric) 500.0 else 804.67
    return fuelEvents.firstOrNull { abs(it.distanceMarkerMeters - cp.cumulativeDistanceMeters) <= tolerance }
}
