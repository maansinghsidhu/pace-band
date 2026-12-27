package com.northfield.paceband.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "race_plans")
data class RacePlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val distanceMeters: Double,
    val targetTimeSeconds: Long,
    val vdot: Double,
    val useMetric: Boolean,
    val splitStrategyType: String,
    val earlyDeltaSecPerKm: Double,
    val midDeltaSecPerKm: Double,
    val lateDeltaSecPerKm: Double,
    val carbGramsPerHour: Int,
    val fluidMlPerHour: Int,
    val sodiumMgPerHour: Int,
    val gelIntervalMinutes: Int,
    val temperatureC: Double,
    val altitudeMeters: Double,
    val raceDateEpochDays: Long,
    val elevationProfileJson: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "split_checkpoints",
    foreignKeys = [
        ForeignKey(
            entity = RacePlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("planId")],
)
data class SplitCheckpointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planId: String,
    val indexOrder: Int,
    val distanceMarkerMeters: Double,
    val elevationMeters: Double,
    val elevationGainMeters: Double,
    val gradePercent: Double,
    val targetPaceSecPerKm: Double,
    val gapPaceSecPerKm: Double,
    val splitDurationSeconds: Long,
    val cumulativeSeconds: Long,
)

@Entity(
    tableName = "fuel_items",
    foreignKeys = [
        ForeignKey(
            entity = RacePlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("planId")],
)
data class FuelItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planId: String,
    val triggerMinute: Int,
    val distanceMarkerMeters: Double,
    val itemType: String,
    val label: String,
    val carbsGrams: Int,
    val fluidMl: Int,
    val sodiumMg: Int,
    val caffeineMg: Int,
    val notes: String,
)

@Entity(tableName = "vdot_benchmarks")
data class VdotBenchmarkEntity(
    @PrimaryKey val id: String,
    val label: String,
    val distanceMeters: Double,
    val finishTimeSeconds: Long,
    val computedVdot: Double,
    val recordedAtMillis: Long,
)
