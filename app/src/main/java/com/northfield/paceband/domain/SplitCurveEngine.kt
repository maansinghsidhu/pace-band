package com.northfield.paceband.domain

import kotlin.math.ceil
import kotlin.math.roundToLong

enum class SplitStrategyType(
    val label: String,
    val earlyDeltaSecPerKm: Double,
    val midDeltaSecPerKm: Double,
    val lateDeltaSecPerKm: Double,
) {
    CUSTOM_RIBBON("Custom Ribbon", 6.0, 0.0, -8.0),
    EVEN("Even Effort", 0.0, 0.0, 0.0),
    NEGATIVE_3("3% Negative", 8.0, 0.0, -10.0),
    CONSERVATIVE_ULTRA("Conservative Ultra", 14.0, 2.0, -12.0),
}

data class SplitCurveConfig(
    val distanceMeters: Double,
    val targetTimeSeconds: Long,
    val useMetric: Boolean,
    val earlyDeltaSecPerKm: Double,
    val midDeltaSecPerKm: Double,
    val lateDeltaSecPerKm: Double,
    val elevationProfileMeters: List<Double>,
)

data class ComputedSplitCheckpoint(
    val indexOrder: Int,
    val segmentDistanceMeters: Double,
    val cumulativeDistanceMeters: Double,
    val elevationMeters: Double,
    val elevationGainMeters: Double,
    val gradePercent: Double,
    val gapPaceSecPerKm: Double,
    val targetPaceSecPerKm: Double,
    val splitDurationSeconds: Long,
    val cumulativeSeconds: Long,
)

data class SplitPlanSummary(
    val checkpoints: List<ComputedSplitCheckpoint>,
    val averagePaceSecPerKm: Double,
    val firstHalfSeconds: Long,
    val secondHalfSeconds: Long,
    val negativeSplitDeltaSeconds: Long,
    val totalElevationGainMeters: Double,
)

object SplitCurveEngine {
    /**
     * Grade-Adjusted Pace (GAP) metabolic slope cost polynomial.
     * Evaluates grade fraction g in [-0.35, 0.35]. Positive grade increases cost;
     * gentle downhill lowers cost until eccentric braking raises cost past -12%.
     */
    fun slopeCostFactor(gradeFraction: Double): Double {
        val g = gradeFraction.coerceIn(-0.35, 0.35)
        val raw = 1.0 + 3.4 * g + 18.0 * g * g - 25.0 * g * g * g
        return raw.coerceIn(0.75, 2.60)
    }

    /**
     * Piecewise quadratic interpolation across progress u in [0.0, 1.0]
     * anchored by early (u=0), mid (u=0.5), and late (u=1.0) pace delta sec/km.
     */
    fun curveDeltaSecPerKm(
        progress: Double,
        earlyDelta: Double,
        midDelta: Double,
        lateDelta: Double,
    ): Double {
        val u = progress.coerceIn(0.0, 1.0)
        val oneMinusU = 1.0 - u
        return oneMinusU * oneMinusU * earlyDelta +
            2.0 * oneMinusU * u * midDelta +
            u * u * lateDelta
    }

    fun generateSplits(config: SplitCurveConfig): SplitPlanSummary {
        val totalDistance = config.distanceMeters.coerceIn(400.0, 250_000.0)
        val targetSeconds = config.targetTimeSeconds.coerceIn(45L, 360_000L)
        val unitMeters = if (config.useMetric) 1_000.0 else VdotEngine.METERS_PER_MILE
        val rawCount = ceil(totalDistance / unitMeters).toInt().coerceIn(1, 500)
        val profile = normalizeElevationProfile(config.elevationProfileMeters, rawCount + 1)

        val prep = prepareSegmentInputs(config, totalDistance, unitMeters, rawCount, profile)
        val basePaceSecPerKm = solveBasePace(targetSeconds, prep)
        val build = buildCheckpoints(totalDistance, targetSeconds, profile, prep, basePaceSecPerKm)

        val secondHalfSec = (targetSeconds - build.firstHalfSec).coerceAtLeast(0L)
        return SplitPlanSummary(
            checkpoints = build.checkpoints,
            averagePaceSecPerKm = targetSeconds / (totalDistance / 1000.0),
            firstHalfSeconds = build.firstHalfSec,
            secondHalfSeconds = secondHalfSec,
            negativeSplitDeltaSeconds = secondHalfSec - build.firstHalfSec,
            totalElevationGainMeters = prep.totalGain,
        )
    }

    private fun prepareSegmentInputs(
        config: SplitCurveConfig,
        totalDistance: Double,
        unitMeters: Double,
        rawCount: Int,
        profile: List<Double>,
    ): SegmentInputs {
        val distances = DoubleArray(rawCount)
        val grades = DoubleArray(rawCount)
        val gapMults = DoubleArray(rawCount)
        val curveDeltas = DoubleArray(rawCount)
        val elevGains = DoubleArray(rawCount)
        var covered = 0.0
        var totalGain = 0.0

        for (i in 0 until rawCount) {
            val segDist = if (i == rawCount - 1) (totalDistance - covered).coerceAtLeast(1.0) else unitMeters
            covered += segDist
            distances[i] = segDist
            val elevDelta = profile[i + 1] - profile[i]
            if (elevDelta > 0.0) totalGain += elevDelta
            elevGains[i] = elevDelta
            val gradeFrac = (elevDelta / segDist).coerceIn(-0.35, 0.35)
            grades[i] = gradeFrac * 100.0
            gapMults[i] = slopeCostFactor(gradeFrac)
            val progress = (covered - segDist * 0.5) / totalDistance
            curveDeltas[i] = curveDeltaSecPerKm(
                progress,
                config.earlyDeltaSecPerKm,
                config.midDeltaSecPerKm,
                config.lateDeltaSecPerKm,
            )
        }
        return SegmentInputs(distances, grades, gapMults, curveDeltas, elevGains, totalGain)
    }

    private fun solveBasePace(targetSeconds: Long, prep: SegmentInputs): Double {
        var weightedKmSum = 0.0
        var curveOffsetSeconds = 0.0
        for (i in prep.distances.indices) {
            val km = prep.distances[i] / 1000.0
            weightedKmSum += km * prep.gapMults[i]
            curveOffsetSeconds += km * prep.curveDeltas[i] * prep.gapMults[i]
        }
        return ((targetSeconds.toDouble() - curveOffsetSeconds) / weightedKmSum).coerceIn(130.0, 900.0)
    }

    private fun buildCheckpoints(
        totalDistance: Double,
        targetSeconds: Long,
        profile: List<Double>,
        prep: SegmentInputs,
        basePaceSecPerKm: Double,
    ): BuiltCheckpoints {
        val rawCount = prep.distances.size
        val checkpoints = ArrayList<ComputedSplitCheckpoint>(rawCount)
        var cumDistance = 0.0
        var cumSeconds = 0L
        var firstHalfSec = 0L
        val halfDistance = totalDistance * 0.5

        for (i in 0 until rawCount) {
            val segDist = prep.distances[i]
            val gapPace = (basePaceSecPerKm + prep.curveDeltas[i]).coerceIn(120.0, 960.0)
            val targetPace = (gapPace * prep.gapMults[i]).coerceIn(120.0, 1_400.0)
            val rawDuration = (segDist / 1000.0) * targetPace

            val prevCum = cumSeconds
            val nextCum = if (i == rawCount - 1) {
                targetSeconds
            } else {
                (cumSeconds + rawDuration.roundToLong()).coerceAtLeast(cumSeconds + 1L)
            }
            val splitSec = (nextCum - prevCum).coerceAtLeast(1L)
            val prevDist = cumDistance
            cumDistance += segDist
            cumSeconds = nextCum

            if (cumDistance <= halfDistance) {
                firstHalfSec += splitSec
            } else if (prevDist < halfDistance) {
                val fracInFirst = ((halfDistance - prevDist) / segDist).coerceIn(0.0, 1.0)
                firstHalfSec += (splitSec * fracInFirst).roundToLong()
            }

            checkpoints += ComputedSplitCheckpoint(
                indexOrder = i + 1,
                segmentDistanceMeters = segDist,
                cumulativeDistanceMeters = cumDistance,
                elevationMeters = profile[i + 1],
                elevationGainMeters = prep.elevGains[i],
                gradePercent = prep.grades[i],
                gapPaceSecPerKm = gapPace,
                targetPaceSecPerKm = targetPace,
                splitDurationSeconds = splitSec,
                cumulativeSeconds = cumSeconds,
            )
        }
        return BuiltCheckpoints(checkpoints, firstHalfSec)
    }

    fun normalizeElevationProfile(raw: List<Double>, targetSize: Int): List<Double> {
        val result = when {
            targetSize <= 1 -> listOf(raw.firstOrNull() ?: 50.0)
            raw.isEmpty() -> List(targetSize) { 50.0 }
            raw.size == 1 -> List(targetSize) { raw.first() }
            raw.size == targetSize -> raw
            else -> List(targetSize) { idx ->
                val pos = idx.toDouble() / (targetSize - 1) * (raw.size - 1)
                val low = pos.toInt().coerceIn(0, raw.size - 1)
                val high = (low + 1).coerceIn(0, raw.size - 1)
                val frac = pos - low
                raw[low] * (1.0 - frac) + raw[high] * frac
            }
        }
        return result
    }

    private class SegmentInputs(
        val distances: DoubleArray,
        val grades: DoubleArray,
        val gapMults: DoubleArray,
        val curveDeltas: DoubleArray,
        val elevGains: DoubleArray,
        val totalGain: Double,
    )

    private class BuiltCheckpoints(
        val checkpoints: List<ComputedSplitCheckpoint>,
        val firstHalfSec: Long,
    )
}
