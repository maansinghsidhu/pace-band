package com.northfield.paceband.domain

import kotlin.math.roundToInt

enum class FuelItemType(val label: String) {
    GEL("Energy Gel"),
    CAFFEINE_GEL("Caffeine Gel"),
    HYDRATION_MIX("Electrolyte Cup"),
    SALT_TAB("Sodium Cap"),
}

data class FuelPlannerConfig(
    val targetTimeSeconds: Long,
    val checkpoints: List<ComputedSplitCheckpoint>,
    val carbGramsPerHour: Int,
    val fluidMlPerHour: Int,
    val sodiumMgPerHour: Int,
    val gelIntervalMinutes: Int = 25,
)

data class ComputedFuelEvent(
    val triggerMinute: Int,
    val distanceMarkerMeters: Double,
    val itemType: FuelItemType,
    val label: String,
    val carbsGrams: Int,
    val fluidMl: Int,
    val sodiumMg: Int,
    val caffeineMg: Int,
    val notes: String,
)

data class FuelPlanSummary(
    val events: List<ComputedFuelEvent>,
    val totalCarbsGrams: Int,
    val totalFluidMl: Int,
    val totalSodiumMg: Int,
    val totalCaffeineMg: Int,
    val gelCount: Int,
)

object FuelPlannerEngine {
    fun generateSchedule(config: FuelPlannerConfig): FuelPlanSummary {
        val totalMinutes = (config.targetTimeSeconds / 60L).toInt().coerceIn(15, 2_400)
        val interval = config.gelIntervalMinutes.coerceIn(15, 60)
        val safeCarbsHr = config.carbGramsPerHour.coerceIn(20, 120)
        val safeFluidHr = config.fluidMlPerHour.coerceIn(150, 1_200)
        val safeSodiumHr = config.sodiumMgPerHour.coerceIn(100, 1_500)

        val events = mutableListOf<ComputedFuelEvent>()
        val stepCount = (totalMinutes - 5) / interval

        if (stepCount <= 0) {
            val singleDist = interpolateDistanceAtSeconds(config.checkpoints, (totalMinutes * 30L))
            val carbs = (safeCarbsHr * (totalMinutes / 60.0)).roundToInt().coerceAtLeast(20)
            val fluid = (safeFluidHr * (totalMinutes / 60.0)).roundToInt().coerceAtLeast(150)
            val sodium = (safeSodiumHr * (totalMinutes / 60.0)).roundToInt().coerceAtLeast(100)
            events += ComputedFuelEvent(
                triggerMinute = (totalMinutes / 2).coerceAtLeast(10),
                distanceMarkerMeters = singleDist,
                itemType = FuelItemType.HYDRATION_MIX,
                label = "Mid-Race Hydration + Carb Sip",
                carbsGrams = carbs,
                fluidMl = fluid,
                sodiumMg = sodium,
                caffeineMg = 0,
                notes = "Single maintenance intake for short race",
            )
        } else {
            val perStopCarbs = (safeCarbsHr * (interval / 60.0)).roundToInt().coerceIn(15, 50)
            val perStopFluid = (safeFluidHr * (interval / 60.0)).roundToInt().coerceIn(100, 450)
            val perStopSodium = (safeSodiumHr * (interval / 60.0)).roundToInt().coerceIn(75, 500)

            for (i in 1..stepCount) {
                val minute = i * interval
                val isLateKick = minute >= (totalMinutes * 0.65)
                val isCaffeineSlot = isLateKick && (i % 2 == 0 || i == stepCount)
                val distanceMeters = interpolateDistanceAtSeconds(config.checkpoints, minute * 60L)

                val itemType = when {
                    isCaffeineSlot -> FuelItemType.CAFFEINE_GEL
                    i % 3 == 0 -> FuelItemType.SALT_TAB
                    else -> FuelItemType.GEL
                }
                val caffeine = if (isCaffeineSlot) 75 else 0
                val label = when (itemType) {
                    FuelItemType.CAFFEINE_GEL -> "Gel + 75mg Caffeine"
                    FuelItemType.SALT_TAB -> "Gel + Sodium Tab + Water"
                    FuelItemType.GEL -> "Isotonic Gel + Water"
                    FuelItemType.HYDRATION_MIX -> "Electrolyte Flask"
                }

                events += ComputedFuelEvent(
                    triggerMinute = minute,
                    distanceMarkerMeters = distanceMeters,
                    itemType = itemType,
                    label = label,
                    carbsGrams = perStopCarbs,
                    fluidMl = perStopFluid,
                    sodiumMg = perStopSodium,
                    caffeineMg = caffeine,
                    notes = if (isCaffeineSlot) "Final-third cognitive surge cue" else "Steady gut absorption window",
                )
            }
        }

        return FuelPlanSummary(
            events = events,
            totalCarbsGrams = events.sumOf { it.carbsGrams },
            totalFluidMl = events.sumOf { it.fluidMl },
            totalSodiumMg = events.sumOf { it.sodiumMg },
            totalCaffeineMg = events.sumOf { it.caffeineMg },
            gelCount = events.size,
        )
    }

    fun interpolateDistanceAtSeconds(
        checkpoints: List<ComputedSplitCheckpoint>,
        targetSeconds: Long,
    ): Double {
        if (checkpoints.isEmpty() || targetSeconds <= 0L) return 0.0

        var prevDist = 0.0
        var prevSec = 0L
        var resolved: Double? = null
        for (cp in checkpoints) {
            if (targetSeconds <= cp.cumulativeSeconds) {
                val segTime = (cp.cumulativeSeconds - prevSec).coerceAtLeast(1L)
                val frac = (targetSeconds - prevSec).toDouble() / segTime.toDouble()
                resolved = prevDist + (cp.cumulativeDistanceMeters - prevDist) * frac
                break
            }
            prevDist = cp.cumulativeDistanceMeters
            prevSec = cp.cumulativeSeconds
        }
        return resolved ?: checkpoints.last().cumulativeDistanceMeters
    }
}
