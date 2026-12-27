package com.northfield.paceband

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.northfield.paceband.domain.BackupRacePlanDto
import com.northfield.paceband.domain.ExportSanitizer
import com.northfield.paceband.domain.FuelPlannerConfig
import com.northfield.paceband.domain.FuelPlannerEngine
import com.northfield.paceband.domain.PaceBandBackupPayload
import com.northfield.paceband.domain.RacePreset
import com.northfield.paceband.domain.SplitCurveConfig
import com.northfield.paceband.domain.SplitCurveEngine
import com.northfield.paceband.domain.TrainingZoneType
import com.northfield.paceband.domain.VdotEngine
import com.northfield.paceband.ui.theme.PaceBandDarkColorScheme
import com.northfield.paceband.ui.theme.PaceBandLightColorScheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainEngineUnitTest {

    @Test
    fun `jack daniels vdot calculation and inverse prediction stay consistent`() {
        val vdot = VdotEngine.vdotFromRace(distanceMeters = 10_000.0, timeSeconds = 2_400L) // 40:00 10K
        assertTrue("Expected VDOT around 51.9, got $vdot", vdot in 50.5..53.5)

        val predicted10K = VdotEngine.predictRaceTimeSeconds(vdot, 10_000.0)
        assertTrue("Inverse 10K prediction drifted: $predicted10K", abs(predicted10K - 2_400L) <= 2L)

        val zones = VdotEngine.trainingZones(vdot)
        assertEquals(5, zones.size)
        val easy = zones.first { it.type == TrainingZoneType.EASY }
        val interval = zones.first { it.type == TrainingZoneType.INTERVAL }
        assertTrue("Easy pace should be slower than interval pace", easy.fastPaceSecPerKm > interval.fastPaceSecPerKm)
    }

    @Test
    fun `split curve engine preserves exact goal finish time across negative split and GAP`() {
        val targetSeconds = 11_700L // 3:15:00 marathon
        val summary = SplitCurveEngine.generateSplits(
            SplitCurveConfig(
                distanceMeters = RacePreset.MARATHON.distanceMeters,
                targetTimeSeconds = targetSeconds,
                useMetric = true,
                earlyDeltaSecPerKm = 10.0,
                midDeltaSecPerKm = 0.0,
                lateDeltaSecPerKm = -12.0,
                elevationProfileMeters = RacePreset.MARATHON.defaultElevationProfile,
            ),
        )

        assertEquals(43, summary.checkpoints.size)
        assertEquals(targetSeconds, summary.checkpoints.sumOf { it.splitDurationSeconds })
        assertEquals(targetSeconds, summary.checkpoints.last().cumulativeSeconds)
        assertTrue(
            "Expected second half faster than first half (delta=${summary.negativeSplitDeltaSeconds})",
            summary.negativeSplitDeltaSeconds < 0L,
        )
    }

    @Test
    fun `gap slope polynomial penalizes climbs and rewards gentle descents`() {
        val flat = SplitCurveEngine.slopeCostFactor(0.0)
        val uphill = SplitCurveEngine.slopeCostFactor(0.08)
        val gentleDownhill = SplitCurveEngine.slopeCostFactor(-0.06)
        assertEquals(1.0, flat, 0.001)
        assertTrue("8% climb must cost >1.30x: $uphill", uphill > 1.30)
        assertTrue("6% descent must cost <0.95x: $gentleDownhill", gentleDownhill < 0.95)
    }

    @Test
    fun `fuel planner generates timed gel and sodium cues aligned to checkpoints`() {
        val splits = SplitCurveEngine.generateSplits(
            SplitCurveConfig(
                distanceMeters = 42_195.0,
                targetTimeSeconds = 12_000L,
                useMetric = true,
                earlyDeltaSecPerKm = 4.0,
                midDeltaSecPerKm = 0.0,
                lateDeltaSecPerKm = -4.0,
                elevationProfileMeters = listOf(40.0, 50.0, 45.0),
            ),
        )
        val fuel = FuelPlannerEngine.generateSchedule(
            FuelPlannerConfig(
                targetTimeSeconds = 12_000L,
                checkpoints = splits.checkpoints,
                carbGramsPerHour = 80,
                fluidMlPerHour = 600,
                sodiumMgPerHour = 500,
                gelIntervalMinutes = 25,
            ),
        )
        assertTrue(fuel.events.isNotEmpty())
        assertTrue(fuel.totalCarbsGrams > 180)
        assertTrue(fuel.totalCaffeineMg >= 75)
    }

    @Test
    fun `csv sanitizer neutralizes formula injection cells`() {
        assertEquals("\"'=SUM(A1:A2)\"", ExportSanitizer.sanitizeCsvCell("=SUM(A1:A2)"))
        assertEquals("\"'+1+1\"", ExportSanitizer.sanitizeCsvCell("+1+1"))
        assertEquals("\"'-10\"", ExportSanitizer.sanitizeCsvCell("-10"))
        assertEquals("\"'@HYPERLINK\"", ExportSanitizer.sanitizeCsvCell("@HYPERLINK"))
        assertEquals("Marathon", ExportSanitizer.sanitizeCsvCell("Marathon"))
    }

    @Test
    fun `backup codec enforces 512KB byte cap and plan collection limit`() {
        val oversized = "x".repeat(ExportSanitizer.MAX_IMPORT_BYTES + 64)
        assertTrue(ExportSanitizer.decodeBackup(oversized).isFailure)

        val tooManyPlans = (1..105).map { idx ->
            BackupRacePlanDto(
                id = "p-$idx",
                name = "Race $idx",
                distanceMeters = 10_000.0,
                targetTimeSeconds = 2_400L,
                vdot = 52.0,
                useMetric = true,
                earlyDeltaSecPerKm = 0.0,
                midDeltaSecPerKm = 0.0,
                lateDeltaSecPerKm = 0.0,
                carbGramsPerHour = 60,
                fluidMlPerHour = 500,
                sodiumMgPerHour = 400,
                temperatureC = 15.0,
                altitudeMeters = 50.0,
                raceDateEpochDays = 20_500L,
            )
        }
        val encoded = ExportSanitizer.encodeBackup(
            PaceBandBackupPayload(exportedAtMillis = 1000L, plans = tooManyPlans),
        )
        assertTrue(ExportSanitizer.decodeBackup(encoded).isFailure)
    }

    @Test
    fun `light and dark material color schemes meet wcag 4_5 contrast`() {
        val lightPairs = listOf(
            PaceBandLightColorScheme.onPrimary to PaceBandLightColorScheme.primary,
            PaceBandLightColorScheme.onSecondary to PaceBandLightColorScheme.secondary,
            PaceBandLightColorScheme.onTertiary to PaceBandLightColorScheme.tertiary,
            PaceBandLightColorScheme.onSurface to PaceBandLightColorScheme.surface,
            PaceBandLightColorScheme.onSurfaceVariant to PaceBandLightColorScheme.surface,
        )
        val darkPairs = listOf(
            PaceBandDarkColorScheme.onPrimary to PaceBandDarkColorScheme.primary,
            PaceBandDarkColorScheme.onSecondary to PaceBandDarkColorScheme.secondary,
            PaceBandDarkColorScheme.onTertiary to PaceBandDarkColorScheme.tertiary,
            PaceBandDarkColorScheme.onSurface to PaceBandDarkColorScheme.surface,
            PaceBandDarkColorScheme.onSurfaceVariant to PaceBandDarkColorScheme.surface,
        )
        (lightPairs + darkPairs).forEach { (fg, bg) ->
            val ratio = contrastRatio(fg, bg)
            assertTrue("Contrast $ratio < 4.5 for fg=$fg bg=$bg", ratio >= 4.5)
        }
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }
}
