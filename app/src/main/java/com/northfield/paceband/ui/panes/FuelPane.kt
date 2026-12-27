package com.northfield.paceband.ui.panes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.northfield.paceband.data.local.RacePlanEntity
import com.northfield.paceband.domain.ComputedFuelEvent
import com.northfield.paceband.domain.FuelPlanSummary
import com.northfield.paceband.domain.UnitFormatters

@Composable
fun FuelPane(
    plan: RacePlanEntity?,
    fuelSummary: FuelPlanSummary?,
    useMetric: Boolean,
    onUpdateFuelTargets: (carbsHr: Int, fluidHr: Int, sodiumHr: Int, intervalMin: Int) -> Unit,
    onCopyCsv: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (plan == null || fuelSummary == null) {
        Column(modifier = modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = "Select a race plan to build your carbohydrate, fluid, and sodium gel timeline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("fuel_timeline_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FuelControlsCard(
                plan = plan,
                summary = fuelSummary,
                onUpdateFuelTargets = onUpdateFuelTargets,
                onCopyCsv = onCopyCsv,
            )
        }
        items(fuelSummary.events, key = { it.triggerMinute }) { event ->
            FuelTimelineItemCard(event = event, useMetric = useMetric)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuelControlsCard(
    plan: RacePlanEntity,
    summary: FuelPlanSummary,
    onUpdateFuelTargets: (carbsHr: Int, fluidHr: Int, sodiumHr: Int, intervalMin: Int) -> Unit,
    onCopyCsv: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FuelControlsHeader(summary = summary, onCopyCsv = onCopyCsv)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FuelStepperBox(
                label = "Carbs/hr",
                valueText = "${plan.carbGramsPerHour}g",
                tagPrefix = "fuel_carbs",
                onMinus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour - 5,
                        plan.fluidMlPerHour,
                        plan.sodiumMgPerHour,
                        plan.gelIntervalMinutes,
                    )
                },
                onPlus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour + 5,
                        plan.fluidMlPerHour,
                        plan.sodiumMgPerHour,
                        plan.gelIntervalMinutes,
                    )
                },
            )
            FuelStepperBox(
                label = "Fluid/hr",
                valueText = "${plan.fluidMlPerHour}mL",
                tagPrefix = "fuel_fluid",
                onMinus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour,
                        plan.fluidMlPerHour - 50,
                        plan.sodiumMgPerHour,
                        plan.gelIntervalMinutes,
                    )
                },
                onPlus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour,
                        plan.fluidMlPerHour + 50,
                        plan.sodiumMgPerHour,
                        plan.gelIntervalMinutes,
                    )
                },
            )
            FuelStepperBox(
                label = "Sodium/hr",
                valueText = "${plan.sodiumMgPerHour}mg",
                tagPrefix = "fuel_sodium",
                onMinus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour,
                        plan.fluidMlPerHour,
                        plan.sodiumMgPerHour - 50,
                        plan.gelIntervalMinutes,
                    )
                },
                onPlus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour,
                        plan.fluidMlPerHour,
                        plan.sodiumMgPerHour + 50,
                        plan.gelIntervalMinutes,
                    )
                },
            )
            FuelStepperBox(
                label = "Interval",
                valueText = "${plan.gelIntervalMinutes}m",
                tagPrefix = "fuel_interval",
                onMinus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour,
                        plan.fluidMlPerHour,
                        plan.sodiumMgPerHour,
                        plan.gelIntervalMinutes - 5,
                    )
                },
                onPlus = {
                    onUpdateFuelTargets(
                        plan.carbGramsPerHour,
                        plan.fluidMlPerHour,
                        plan.sodiumMgPerHour,
                        plan.gelIntervalMinutes + 5,
                    )
                },
            )
        }
    }
}

@Composable
private fun FuelControlsHeader(
    summary: FuelPlanSummary,
    onCopyCsv: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "HOURLY FUEL TARGETS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${summary.totalCarbsGrams}g Carbs · ${summary.totalFluidMl}mL · ${summary.totalSodiumMg}mg Na",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("fuel_totals_summary"),
            )
            Text(
                text = "${summary.gelCount} intake cues · ${summary.totalCaffeineMg}mg total caffeine",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        FilledTonalButton(
            onClick = onCopyCsv,
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("fuel_copy_csv_button"),
        ) {
            Text("Copy CSV")
        }
    }
}

@Composable
private fun FuelStepperBox(
    label: String,
    valueText: String,
    tagPrefix: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        FilledTonalButton(
            onClick = onMinus,
            modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp).testTag("${tagPrefix}_minus"),
            contentPadding = PaddingValues(0.dp),
        ) {
            Text("-", style = MaterialTheme.typography.titleMedium)
        }
        FilledTonalButton(
            onClick = onPlus,
            modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp).testTag("${tagPrefix}_plus"),
            contentPadding = PaddingValues(0.dp),
        ) {
            Text("+", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun FuelTimelineItemCard(
    event: ComputedFuelEvent,
    useMetric: Boolean,
) {
    val timeTxt = UnitFormatters.formatDuration(event.triggerMinute * 60L)
    val distTxt = UnitFormatters.formatDistance(event.distanceMarkerMeters, useMetric)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "+$timeTxt · $distTxt",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(event.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = event.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${event.carbsGrams}g CHO",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = "${event.fluidMl}mL · ${event.sodiumMg}mg",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
