package com.northfield.paceband.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.northfield.paceband.R
import com.northfield.paceband.domain.SplitCurveEngine
import com.northfield.paceband.domain.SplitPlanSummary
import com.northfield.paceband.domain.UnitFormatters
import com.northfield.paceband.ui.theme.PaceBandPalette
import kotlin.math.abs
import kotlin.math.roundToInt

private class CanvasPlotBounds(
    val padX: Float,
    val padY: Float,
    val plotW: Float,
    val plotH: Float,
    val midY: Float,
)

private class RibbonStyle(
    val ribbonColor: Color,
    val handleCore: Color,
    val surfaceColor: Color,
    val activeHandle: Int,
)

@Composable
fun SplitCurveRibbonCard(
    elevationProfile: List<Double>,
    earlyDeltaSecPerKm: Double,
    midDeltaSecPerKm: Double,
    lateDeltaSecPerKm: Double,
    splitSummary: SplitPlanSummary?,
    useMetric: Boolean,
    onHandlesChanged: (early: Double, mid: Double, late: Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var activeHandle by remember { mutableIntStateOf(-1) }
    var lastHapticStep by remember { mutableIntStateOf(0) }
    val curEarly by rememberUpdatedState(earlyDeltaSecPerKm)
    val curMid by rememberUpdatedState(midDeltaSecPerKm)
    val curLate by rememberUpdatedState(lateDeltaSecPerKm)
    val curCallback by rememberUpdatedState(onHandlesChanged)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
    ) {
        RibbonTelemetryHeader(splitSummary = splitSummary, useMetric = useMetric)
        Spacer(modifier = Modifier.height(8.dp))
        SplitRibbonCanvas(
            elevationProfile = elevationProfile,
            earlyDelta = earlyDeltaSecPerKm,
            midDelta = midDeltaSecPerKm,
            lateDelta = lateDeltaSecPerKm,
            activeHandle = activeHandle,
            onDragStart = { xFrac ->
                activeHandle = when {
                    xFrac < 0.30f -> 0
                    xFrac > 0.70f -> 2
                    else -> 1
                }
                lastHapticStep = (listOf(curEarly, curMid, curLate)[activeHandle] / 2.0).roundToInt()
            },
            onDragDeltaY = { deltaY, canvasHeight ->
                val secDelta = (deltaY / (canvasHeight * 0.4f)) * 25.0
                val nextE = if (activeHandle == 0) (curEarly + secDelta).coerceIn(-25.0, 25.0) else curEarly
                val nextM = if (activeHandle == 1) (curMid + secDelta).coerceIn(-20.0, 20.0) else curMid
                val nextL = if (activeHandle == 2) (curLate + secDelta).coerceIn(-25.0, 25.0) else curLate
                val step = (listOf(nextE, nextM, nextL)[activeHandle] / 2.0).roundToInt()
                if (step != lastHapticStep) {
                    lastHapticStep = step
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                curCallback(nextE, nextM, nextL)
            },
            onDragEnd = { activeHandle = -1 },
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))
        HandleSteppersRow(earlyDeltaSecPerKm, midDeltaSecPerKm, lateDeltaSecPerKm, onHandlesChanged)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HandleSteppersRow(
    earlyDeltaSecPerKm: Double,
    midDeltaSecPerKm: Double,
    lateDeltaSecPerKm: Double,
    onHandlesChanged: (early: Double, mid: Double, late: Double) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HandleStepperChip(
            label = stringResource(R.string.handle_start),
            deltaSec = earlyDeltaSecPerKm,
            tagPrefix = "handle_start",
        ) { d ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onHandlesChanged((earlyDeltaSecPerKm + d).coerceIn(-25.0, 25.0), midDeltaSecPerKm, lateDeltaSecPerKm)
        }
        HandleStepperChip(
            label = stringResource(R.string.handle_mid),
            deltaSec = midDeltaSecPerKm,
            tagPrefix = "handle_mid",
        ) { d ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onHandlesChanged(earlyDeltaSecPerKm, (midDeltaSecPerKm + d).coerceIn(-20.0, 20.0), lateDeltaSecPerKm)
        }
        HandleStepperChip(
            label = stringResource(R.string.handle_finish),
            deltaSec = lateDeltaSecPerKm,
            tagPrefix = "handle_finish",
        ) { d ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onHandlesChanged(earlyDeltaSecPerKm, midDeltaSecPerKm, (lateDeltaSecPerKm + d).coerceIn(-25.0, 25.0))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RibbonTelemetryHeader(
    splitSummary: SplitPlanSummary?,
    useMetric: Boolean,
) {
    val firstHalf = splitSummary?.let { UnitFormatters.formatDuration(it.firstHalfSeconds) } ?: "--:--"
    val secondHalf = splitSummary?.let { UnitFormatters.formatDuration(it.secondHalfSeconds) } ?: "--:--"
    val deltaStr = splitSummary?.let { UnitFormatters.formatSignedDuration(it.negativeSplitDeltaSeconds) } ?: "00:00"
    val avgPace = splitSummary?.let { UnitFormatters.formatPace(it.averagePaceSecPerKm, useMetric) } ?: "--:--"

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column {
            Text(
                text = stringResource(R.string.split_curve_band_header),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.split_half_comparison_fmt, firstHalf, secondHalf),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("half_split_readout"),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.split_avg_pace_fmt, avgPace),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = stringResource(R.string.split_delta_fmt, deltaStr),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("split_delta_readout"),
            )
        }
    }
}

@Composable
private fun SplitRibbonCanvas(
    elevationProfile: List<Double>,
    earlyDelta: Double,
    midDelta: Double,
    lateDelta: Double,
    activeHandle: Int,
    onDragStart: (xFrac: Float) -> Unit,
    onDragDeltaY: (deltaY: Float, height: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val slateColor = PaceBandPalette.BrandSlate
    val ribbonColor = PaceBandPalette.BrandRibbonOrange
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val handleCore = MaterialTheme.colorScheme.onSurface
    var dragStarted by remember { mutableStateOf(false) }

    val ribbonDesc = stringResource(R.string.split_curve_cd)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(116.dp)
            .background(surfaceColor, MaterialTheme.shapes.small)
            .border(1.dp, gridColor, MaterialTheme.shapes.small)
            .testTag("split_curve_canvas")
            .semantics {
                contentDescription = ribbonDesc
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        dragStarted = true
                        onDragStart(offset.x / size.width.toFloat().coerceAtLeast(1f))
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (dragStarted) {
                            onDragDeltaY(dragAmount.y, size.height.toFloat().coerceAtLeast(1f))
                        }
                    },
                    onDragEnd = {
                        dragStarted = false
                        onDragEnd()
                    },
                    onDragCancel = {
                        dragStarted = false
                        onDragEnd()
                    },
                )
            },
    ) {
        val padX = 18.dp.toPx()
        val padY = 16.dp.toPx()
        val plotW = (size.width - padX * 2).coerceAtLeast(10f)
        val plotH = (size.height - padY * 2).coerceAtLeast(10f)
        val bounds = CanvasPlotBounds(padX, padY, plotW, plotH, padY + plotH * 0.5f)
        val style = RibbonStyle(ribbonColor, handleCore, surfaceColor, activeHandle)

        drawGridAndBaseline(bounds, gridColor)
        drawElevationArea(elevationProfile, bounds, slateColor)
        drawStrategyRibbon(earlyDelta, midDelta, lateDelta, bounds, style)
    }
}

private fun DrawScope.drawGridAndBaseline(bounds: CanvasPlotBounds, gridColor: Color) {
    for (i in 1..3) {
        val x = bounds.padX + bounds.plotW * (i / 4f)
        drawLine(
            color = gridColor.copy(alpha = 0.6f),
            start = Offset(x, bounds.padY),
            end = Offset(x, bounds.padY + bounds.plotH),
            strokeWidth = 1.dp.toPx(),
        )
    }
    drawLine(
        color = gridColor,
        start = Offset(bounds.padX, bounds.midY),
        end = Offset(bounds.padX + bounds.plotW, bounds.midY),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
    )
}

private fun DrawScope.drawElevationArea(
    profile: List<Double>,
    bounds: CanvasPlotBounds,
    slateColor: Color,
) {
    if (profile.size < 2) return
    val minElev = profile.minOrNull() ?: 0.0
    val maxElev = profile.maxOrNull() ?: 100.0
    val span = (maxElev - minElev).coerceAtLeast(10.0)
    val bottomY = bounds.padY + bounds.plotH

    val areaPath = Path().apply {
        moveTo(bounds.padX, bottomY)
        profile.forEachIndexed { idx, elev ->
            val x = bounds.padX + bounds.plotW * (idx.toFloat() / (profile.size - 1))
            val norm = ((elev - minElev) / span).toFloat()
            val y = bottomY - norm * (bounds.plotH * 0.45f)
            lineTo(x, y)
        }
        lineTo(bounds.padX + bounds.plotW, bottomY)
        close()
    }
    drawPath(areaPath, color = slateColor.copy(alpha = 0.22f))
}

private fun DrawScope.drawStrategyRibbon(
    earlyDelta: Double,
    midDelta: Double,
    lateDelta: Double,
    bounds: CanvasPlotBounds,
    style: RibbonStyle,
) {
    fun deltaToY(deltaSec: Double): Float {
        val norm = (deltaSec / 25.0).toFloat().coerceIn(-1f, 1f)
        return bounds.midY + norm * (bounds.plotH * 0.40f)
    }

    val curvePath = Path()
    val samples = 36
    for (i in 0..samples) {
        val u = i.toDouble() / samples
        val d = SplitCurveEngine.curveDeltaSecPerKm(u, earlyDelta, midDelta, lateDelta)
        val x = bounds.padX + bounds.plotW * u.toFloat()
        val y = deltaToY(d)
        if (i == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
    }
    drawPath(
        path = curvePath,
        color = style.ribbonColor,
        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
    )

    val handles = listOf(
        Offset(bounds.padX, deltaToY(earlyDelta)),
        Offset(bounds.padX + bounds.plotW * 0.5f, deltaToY(midDelta)),
        Offset(bounds.padX + bounds.plotW, deltaToY(lateDelta)),
    )
    handles.forEachIndexed { idx, pt ->
        val radius = if (idx == style.activeHandle) 9.dp.toPx() else 7.dp.toPx()
        drawCircle(color = style.surfaceColor, radius = radius + 2.dp.toPx(), center = pt)
        drawCircle(color = style.ribbonColor, radius = radius, center = pt)
        drawCircle(color = style.handleCore, radius = 2.5.dp.toPx(), center = pt)
    }
}

@Composable
private fun HandleStepperChip(
    label: String,
    deltaSec: Double,
    tagPrefix: String,
    onAdjust: (Double) -> Unit,
) {
    val sign = when {
        deltaSec > 0.4 -> "+"
        deltaSec < -0.4 -> "-"
        else -> ""
    }
    val valueText = "$sign${abs(deltaSec).roundToInt()}s"

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = "$label $valueText",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FilledTonalButton(
            onClick = { onAdjust(-2.0) },
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("${tagPrefix}_faster"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        ) {
            Text("-2s", style = MaterialTheme.typography.labelSmall)
        }
        FilledTonalButton(
            onClick = { onAdjust(2.0) },
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("${tagPrefix}_slower"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        ) {
            Text("+2s", style = MaterialTheme.typography.labelSmall)
        }
    }
}
