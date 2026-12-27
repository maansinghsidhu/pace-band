package com.northfield.paceband.domain

import kotlin.math.ceil
import kotlin.math.roundToLong

enum class SplitStrategyType(val label: String) {
    CUSTOM_RIBBON("Custom Ribbon"),
    EVEN("Even Effort"),
    NEGATIVE_3("3% Negative"),
    CONSERVATIVE_ULTRA("Conservative Ultra"),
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

        val segmentDistances = DoubleArray(rawCount)
        val grades = DoubleArray(rawCount)
        val gapMultipliers = DoubleArray(rawCount)
        val curveDeltas = DoubleArray(rawCount)
        val elevGains = DoubleArray(rawCount)

        var covered = 0.0
        var totalGain = 0.0
        for (i in 0 until rawCount) {
            val segDist = if (i == rawCount - 1) {
                (totalDistance - covered).coerceAtLeast(1.0)
            } else {
                unitMeters
            }
            covered += segDist
            segmentDistances[i] = segDist

            val elevStart = profile[i]
            val elevEnd = profile[i + 1]
            val elevDelta = elevEnd - elevStart
            if (elevDelta > 0.0) totalGain += elevDelta
            elevGains[i] = elevDelta

            val gradeFrac = (elevDelta / segDist).coerceIn(-0.35, 0.35)
            grades[i] = gradeFrac * 100.0
            gapMultipliers[i] = slopeCostFactor(gradeFrac)

            val progress = (covered - segDist * 0.5) / totalDistance
            curveDeltas[i] = curveDeltaSecPerKm(
                progress = progress,
                earlyDelta = config.earlyDeltaSecPerKm,
                midDelta = config.midDeltaSecPerKm,
                lateDelta = config.lateDeltaSecPerKm,
            )
        }

        // Solve base flat-equivalent pace so sum(segmentDuration) == targetSeconds.
        // duration_i = (segDist_i / 1000.0) * ((basePace + curveDelta_i) * gapMult_i)
        var weightedKmSum = 0.0
        var curveOffsetSeconds = 0.0
        for (i in 0 until rawCount) {
            val km = segmentDistances[i] / 1000.0
            weightedKmSum += km * gapMultipliers[i]
            curveOffsetSeconds += km * curveDeltas[i] * gapMultipliers[i]
        }

        val basePaceSecPerKm = ((targetSeconds.toDouble() - curveOffsetSeconds) / weightedKmSum)
            .coerceIn(130.0, 900.0)

        val checkpoints = ArrayList<ComputedSplitCheckpoint>(rawCount)
        var cumDistance = 0.0
        var cumSeconds = 0L
        var firstHalfSec = 0L
        val halfDistance = totalDistance * 0.5

        for (i in 0 until rawCount) {
            val segDist = segmentDistances[i]
            val gapPace = (basePaceSecPerKm + curveDeltas[i]).coerceIn(120.0, 960.0)
            val targetPace = (gapPace * gapMultipliers[i]).coerceIn(120.0, 1_400.0)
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
                elevationGainMeters = elevGains[i],
                gradePercent = grades[i],
                gapPaceSecPerKm = gapPace,
                targetPaceSecPerKm = targetPace,
                splitDurationSeconds = splitSec,
                cumulativeSeconds = cumSeconds,
            )
        }

        val secondHalfSec = (targetSeconds - firstHalfSec).coerceAtLeast(0L)
        return SplitPlanSummary(
            checkpoints = checkpoints,
            averagePaceSecPerKm = targetSeconds / (totalDistance / 1000.0),
            firstHalfSeconds = firstHalfSec,
            secondHalfSeconds = secondHalfSec,
            negativeSplitDeltaSeconds = secondHalfSec - firstHalfSec,
            totalElevationGainMeters = totalGain,
        )
    }

    fun normalizeElevationProfile(raw: List<Double>, targetSize: Int): List<Double> {
        if (targetSize <= 1) return listOf(raw.firstOrNull() ?: 50.0)
        if (raw.isEmpty()) return List(targetSize) { 50.0 }
        if (raw.size == 1) return List(targetSize) { raw.first() }
        if (raw.size == targetSize) return raw

        return List(targetSize) { idx ->
            val pos = idx.toDouble() / (targetSize - 1) * (raw.size - 1)
            val low = pos.toInt().coerceIn(0, raw.size - 1)
            val high = (low + 1).coerceIn(0, raw.size - 1)
            val frac = pos - low
            raw[low] * (1.0 - frac) + raw[high] * frac
        }
    }
}
