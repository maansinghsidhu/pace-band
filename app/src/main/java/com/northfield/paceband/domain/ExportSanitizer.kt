package com.northfield.paceband.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupRacePlanDto(
    val id: String,
    val name: String,
    val distanceMeters: Double,
    val targetTimeSeconds: Long,
    val vdot: Double,
    val useMetric: Boolean,
    val earlyDeltaSecPerKm: Double,
    val midDeltaSecPerKm: Double,
    val lateDeltaSecPerKm: Double,
    val carbGramsPerHour: Int,
    val fluidMlPerHour: Int,
    val sodiumMgPerHour: Int,
    val temperatureC: Double,
    val altitudeMeters: Double,
    val raceDateEpochDays: Long,
    val elevationProfile: List<Double> = emptyList(),
)

@Serializable
data class BackupBenchmarkDto(
    val id: String,
    val label: String,
    val distanceMeters: Double,
    val finishTimeSeconds: Long,
    val computedVdot: Double,
    val recordedAtMillis: Long,
)

@Serializable
data class PaceBandBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long,
    val plans: List<BackupRacePlanDto>,
    val benchmarks: List<BackupBenchmarkDto> = emptyList(),
)

data class ShareStrategyInput(
    val planName: String,
    val vdot: Double,
    val targetTimeSeconds: Long,
    val useMetric: Boolean,
    val splitSummary: SplitPlanSummary,
    val fuelSummary: FuelPlanSummary,
)

object ExportSanitizer {
    const val MAX_IMPORT_BYTES = 512 * 1024 // 512 KB cap
    const val MAX_PLANS_IMPORT = 100
    const val MAX_BENCHMARKS_IMPORT = 200
    const val MAX_ELEVATION_POINTS = 500

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    /**
     * Neutralizes spreadsheet formula injection (CWE-1236) on cells beginning with
     * =, +, -, @, \t, or \r, then applies standard RFC-4180 CSV quoting.
     */
    fun sanitizeCsvCell(raw: String): String {
        val trimmedLeadingCheck = raw.trimStart { it == ' ' }
        val neutralized = if (trimmedLeadingCheck.isNotEmpty() &&
            trimmedLeadingCheck[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')
        ) {
            "'$raw"
        } else {
            raw
        }
        val escapedQuotes = neutralized.replace("\"", "\"\"")
        val needsQuotes = escapedQuotes.any {
            it == ',' || it == '"' || it == '\n' || it == '\r' || it == '\''
        }
        return if (needsQuotes) "\"$escapedQuotes\"" else escapedQuotes
    }

    fun exportSplitsCsv(
        planName: String,
        useMetric: Boolean,
        checkpoints: List<ComputedSplitCheckpoint>,
        fuelEvents: List<ComputedFuelEvent>,
    ): String {
        val unitLabel = if (useMetric) "km" else "mi"
        val sb = StringBuilder()
        sb.appendLine("Plan,Marker ($unitLabel),Elevation (m),Grade (%),Target Pace,GAP Pace,Split,Elapsed,Fuel Cue")
        checkpoints.forEach { cp ->
            val distanceUnit = if (useMetric) {
                cp.cumulativeDistanceMeters / 1000.0
            } else {
                cp.cumulativeDistanceMeters / VdotEngine.METERS_PER_MILE
            }
            val nearbyFuel = fuelEvents.filter { fuel ->
                val diff = kotlin.math.abs(fuel.distanceMarkerMeters - cp.cumulativeDistanceMeters)
                diff <= (if (useMetric) 500.0 else 805.0)
            }.joinToString(" | ") { "${it.label} (${it.carbsGrams}g/${it.sodiumMg}mg)" }

            val row = listOf(
                planName,
                UnitFormatters.formatDecimal(distanceUnit, 2),
                UnitFormatters.formatDecimal(cp.elevationMeters, 0),
                UnitFormatters.formatSignedPercent(cp.gradePercent),
                UnitFormatters.formatPace(cp.targetPaceSecPerKm, useMetric),
                UnitFormatters.formatPace(cp.gapPaceSecPerKm, useMetric),
                UnitFormatters.formatDuration(cp.splitDurationSeconds),
                UnitFormatters.formatDuration(cp.cumulativeSeconds),
                nearbyFuel.ifEmpty { "-" },
            ).joinToString(",") { sanitizeCsvCell(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun exportShareSummary(input: ShareStrategyInput): String = buildString {
        val goalStr = UnitFormatters.formatDuration(input.targetTimeSeconds)
        val vdotStr = UnitFormatters.formatDecimal(input.vdot, 1)
        val avgStr = UnitFormatters.formatPace(input.splitSummary.averagePaceSecPerKm, input.useMetric)
        val deltaStr = UnitFormatters.formatSignedDuration(input.splitSummary.negativeSplitDeltaSeconds)
        val firstStr = UnitFormatters.formatDuration(input.splitSummary.firstHalfSeconds)
        val secondStr = UnitFormatters.formatDuration(input.splitSummary.secondHalfSeconds)
        val fuel = input.fuelSummary
        appendLine("PaceBand Strategy: ${input.planName}")
        appendLine("Goal: $goalStr | VDOT $vdotStr")
        appendLine("Avg Pace: $avgStr | Split Delta: $deltaStr")
        appendLine("1st Half: $firstStr -> 2nd Half: $secondStr")
        appendLine(
            "Fuel Totals: ${fuel.totalCarbsGrams}g carbs, " +
                "${fuel.totalFluidMl}mL fluid, ${fuel.totalSodiumMg}mg Na (${fuel.gelCount} stops)",
        )
    }

    fun encodeBackup(payload: PaceBandBackupPayload): String = json.encodeToString(payload)

    fun decodeBackup(rawJson: String): Result<PaceBandBackupPayload> = runCatching {
        require(rawJson.toByteArray(Charsets.UTF_8).size <= MAX_IMPORT_BYTES) {
            "Backup exceeds maximum 512 KB size limit."
        }
        val parsed = json.decodeFromString<PaceBandBackupPayload>(rawJson)
        require(parsed.plans.size <= MAX_PLANS_IMPORT) {
            "Backup exceeds maximum $MAX_PLANS_IMPORT race plans."
        }
        require(parsed.benchmarks.size <= MAX_BENCHMARKS_IMPORT) {
            "Backup exceeds maximum $MAX_BENCHMARKS_IMPORT VDOT benchmarks."
        }
        parsed.copy(
            plans = parsed.plans.map { plan ->
                plan.copy(
                    name = plan.name.take(80).ifBlank { "Imported Race" },
                    distanceMeters = plan.distanceMeters.coerceIn(400.0, 250_000.0),
                    targetTimeSeconds = plan.targetTimeSeconds.coerceIn(45L, 360_000L),
                    elevationProfile = plan.elevationProfile.take(MAX_ELEVATION_POINTS),
                )
            },
        )
    }
}
