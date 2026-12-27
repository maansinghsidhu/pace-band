package com.northfield.paceband.domain

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

enum class RacePreset(
    val label: String,
    val distanceMeters: Double,
    val defaultTargetSeconds: Long,
    val defaultElevationProfile: List<Double>,
) {
    FIVE_K(
        label = "5K",
        distanceMeters = 5_000.0,
        defaultTargetSeconds = 1_200L, // 20:00
        defaultElevationProfile = listOf(12.0, 18.0, 15.0, 22.0, 14.0),
    ),
    TEN_K(
        label = "10K",
        distanceMeters = 10_000.0,
        defaultTargetSeconds = 2_520L, // 42:00
        defaultElevationProfile = listOf(20.0, 28.0, 34.0, 29.0, 24.0, 38.0, 31.0, 22.0, 18.0, 15.0),
    ),
    HALF_MARATHON(
        label = "Half",
        distanceMeters = 21_097.5,
        defaultTargetSeconds = 5_520L, // 1:32:00
        defaultElevationProfile = listOf(
            30.0, 36.0, 42.0, 38.0, 34.0, 48.0, 56.0, 51.0, 44.0, 40.0, 46.0,
            52.0, 47.0, 41.0, 35.0, 44.0, 50.0, 43.0, 36.0, 31.0, 28.0, 25.0,
        ),
    ),
    MARATHON(
        label = "Marathon",
        distanceMeters = 42_195.0,
        defaultTargetSeconds = 11_700L, // 3:15:00
        defaultElevationProfile = listOf(
            45.0, 52.0, 60.0, 58.0, 48.0, 42.0, 50.0, 64.0, 72.0, 68.0, 55.0,
            49.0, 44.0, 53.0, 61.0, 70.0, 78.0, 74.0, 65.0, 58.0, 52.0, 60.0,
            69.0, 75.0, 82.0, 88.0, 80.0, 72.0, 66.0, 74.0, 84.0, 92.0, 85.0,
            76.0, 68.0, 62.0, 58.0, 54.0, 49.0, 46.0, 43.0, 40.0, 38.0,
        ),
    ),
    FIFTY_K(
        label = "50K Trail",
        distanceMeters = 50_000.0,
        defaultTargetSeconds = 18_000L, // 5:00:00
        defaultElevationProfile = listOf(
            240.0, 285.0, 340.0, 410.0, 495.0, 530.0, 480.0, 420.0, 390.0, 450.0,
            540.0, 630.0, 720.0, 790.0, 740.0, 660.0, 590.0, 520.0, 480.0, 550.0,
            640.0, 750.0, 860.0, 920.0, 880.0, 810.0, 720.0, 650.0, 610.0, 690.0,
            770.0, 840.0, 790.0, 700.0, 620.0, 560.0, 510.0, 470.0, 440.0, 490.0,
            550.0, 510.0, 450.0, 400.0, 360.0, 330.0, 300.0, 280.0, 260.0, 250.0,
        ),
    ),
}

enum class TrainingZoneType(
    val code: String,
    val title: String,
    val minFractionVo2: Double,
    val maxFractionVo2: Double,
    val purpose: String,
) {
    EASY("E", "Easy / Recovery", 0.59, 0.74, "Aerobic capillaries, mitochondrial density"),
    MARATHON("M", "Marathon Pace", 0.75, 0.84, "Goal aerobic economy & glycogen sparing"),
    THRESHOLD("T", "Lactate Threshold", 0.83, 0.88, "Cruise intervals & lactate clearance"),
    INTERVAL("I", "VO2max Interval", 0.95, 1.00, "Maximal aerobic power (3–5 min reps)"),
    REPETITION("R", "Repetition Speed", 1.05, 1.20, "Running economy & neuromuscular speed"),
}

data class TrainingPaceZone(
    val type: TrainingZoneType,
    val fastPaceSecPerKm: Double,
    val slowPaceSecPerKm: Double,
)

data class DeratedPaceResult(
    val basePaceSecPerKm: Double,
    val adjustedPaceSecPerKm: Double,
    val heatPenaltyPercent: Double,
    val altitudePenaltyPercent: Double,
    val totalPenaltyPercent: Double,
    val recommendedFluidBumpMlPerHr: Int,
)

object VdotEngine {
    const val METERS_PER_MILE = 1609.344
    const val MIN_VDOT = 20.0
    const val MAX_VDOT = 85.0

    /**
     * Oxygen cost VO2 (mL/kg/min) at velocity v (meters/min).
     * Jack Daniels & Gilbert (1979): VO2 = -4.60 + 0.182258*v + 0.000104*v^2.
     */
    fun vo2AtVelocity(velocityMetersPerMin: Double): Double {
        val v = velocityMetersPerMin.coerceAtLeast(30.0)
        return -4.60 + 0.182258 * v + 0.000104 * v * v
    }

    /**
     * Fraction of VO2max sustainable for race duration tMinutes.
     * %VO2max = 0.8 + 0.1894393*e^(-0.012778*t) + 0.2989558*e^(-0.1932605*t).
     */
    fun percentVo2Max(timeMinutes: Double): Double {
        val t = timeMinutes.coerceAtLeast(1.0)
        return 0.8 + 0.1894393 * exp(-0.012778 * t) + 0.2989558 * exp(-0.1932605 * t)
    }

    /**
     * Calculates VDOT from any race distance (meters) and finish time (seconds).
     */
    fun vdotFromRace(distanceMeters: Double, timeSeconds: Long): Double {
        val safeDistance = distanceMeters.coerceIn(400.0, 250_000.0)
        val safeSeconds = timeSeconds.coerceIn(45L, 360_000L)
        val tMinutes = safeSeconds / 60.0
        val velocity = safeDistance / tMinutes
        val raw = vo2AtVelocity(velocity) / percentVo2Max(tMinutes)
        return raw.coerceIn(MIN_VDOT, MAX_VDOT)
    }

    /**
     * Solves quadratic VO2(v) = targetVo2 for positive velocity v (meters/min).
     */
    fun velocityForVo2(targetVo2: Double): Double {
        val a = 0.000104
        val b = 0.182258
        val c = -(4.60 + targetVo2.coerceAtLeast(5.0))
        val discriminant = max(0.0, b * b - 4.0 * a * c)
        return (-b + sqrt(discriminant)) / (2.0 * a)
    }

    fun paceSecPerKmForIntensity(vdot: Double, fractionVo2Max: Double): Double {
        val clampedVdot = vdot.coerceIn(MIN_VDOT, MAX_VDOT)
        val targetVo2 = clampedVdot * fractionVo2Max.coerceIn(0.45, 1.35)
        val velocity = velocityForVo2(targetVo2).coerceAtLeast(60.0)
        return (1000.0 / velocity) * 60.0
    }

    fun trainingZones(vdot: Double): List<TrainingPaceZone> =
        TrainingZoneType.entries.map { zone ->
            TrainingPaceZone(
                type = zone,
                fastPaceSecPerKm = paceSecPerKmForIntensity(vdot, zone.maxFractionVo2),
                slowPaceSecPerKm = paceSecPerKmForIntensity(vdot, zone.minFractionVo2),
            )
        }

    /**
     * Inverts vdotFromRace via binary search to predict race finish time (seconds).
     */
    fun predictRaceTimeSeconds(vdot: Double, distanceMeters: Double): Long {
        val targetVdot = vdot.coerceIn(MIN_VDOT, MAX_VDOT)
        val safeDistance = distanceMeters.coerceIn(400.0, 250_000.0)
        var low = 45.0
        var high = 360_000.0
        repeat(60) {
            val mid = (low + high) * 0.5
            val tMin = mid / 60.0
            val v = safeDistance / tMin
            val midVdot = vo2AtVelocity(v) / percentVo2Max(tMin)
            if (midVdot > targetVdot) {
                low = mid
            } else {
                high = mid
            }
        }
        return ((low + high) * 0.5).toLong()
    }

    /**
     * Computes heat (>15 C) and altitude (>1000 m) pace derating for race-day conditions.
     */
    fun deratePaceForEnvironment(
        basePaceSecPerKm: Double,
        temperatureC: Double,
        altitudeMeters: Double,
    ): DeratedPaceResult {
        val heatExcess = max(0.0, temperatureC - 15.0).coerceAtMost(25.0)
        val heatPenaltyPct = heatExcess * 0.35 + max(0.0, heatExcess - 10.0) * 0.20

        val altitudeExcessMeters = max(0.0, altitudeMeters - 1000.0).coerceAtMost(3500.0)
        val altitudePenaltyPct = (altitudeExcessMeters / 500.0) * 1.85

        val totalPenaltyPct = heatPenaltyPct + altitudePenaltyPct
        val adjustedPace = basePaceSecPerKm * (1.0 + totalPenaltyPct / 100.0)
        val fluidBump = (heatExcess * 18.0 + (altitudeExcessMeters / 500.0) * 35.0).toInt()

        return DeratedPaceResult(
            basePaceSecPerKm = basePaceSecPerKm,
            adjustedPaceSecPerKm = adjustedPace,
            heatPenaltyPercent = heatPenaltyPct,
            altitudePenaltyPercent = altitudePenaltyPct,
            totalPenaltyPercent = totalPenaltyPct,
            recommendedFluidBumpMlPerHr = fluidBump,
        )
    }
}
