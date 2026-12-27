package com.northfield.paceband

import com.northfield.paceband.domain.VdotEngine
import com.northfield.paceband.platform.AppTier
import com.northfield.paceband.platform.BillingSku
import com.northfield.paceband.platform.CourseAiParser
import com.northfield.paceband.platform.EntitlementState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PlatformAndAiUnitTest {

    @Test
    fun `course ai parser falls back deterministically when unprovisioned`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val parser = CourseAiParser(context)

        val trailRes = parser.analyzeCourseAndGel(null, null, "Mountain 50K trail ultra")
        assertTrue(trailRes.isSuccess)
        val trail = trailRes.getOrThrow()
        assertTrue(trail.isOfflinePreview)
        assertEquals(50_000.0, trail.distanceMeters, 1.0)
        assertTrue(trail.aidStations.isNotEmpty())
        assertTrue(trail.elevationSamplesMeters.size >= 10)

        val marathonRes = parser.analyzeCourseAndGel(null, null, "Fast city marathon")
        assertTrue(marathonRes.isSuccess)
        val city = marathonRes.getOrThrow()
        assertEquals(42_195.0, city.distanceMeters, 1.0)
    }

    @Test
    fun `heat and altitude derating increases pace and fluid recommendation`() {
        val basePace = 280.0
        val coolSeaLevel = VdotEngine.deratePaceForEnvironment(basePace, temperatureC = 12.0, altitudeMeters = 50.0)
        assertEquals(0.0, coolSeaLevel.totalPenaltyPercent, 0.001)
        assertEquals(basePace, coolSeaLevel.adjustedPaceSecPerKm, 0.001)

        val hotHigh = VdotEngine.deratePaceForEnvironment(basePace, temperatureC = 30.0, altitudeMeters = 2000.0)
        assertTrue(hotHigh.heatPenaltyPercent > 4.0)
        assertTrue(hotHigh.altitudePenaltyPercent > 3.0)
        assertTrue(hotHigh.adjustedPaceSecPerKm > basePace * 1.07)
        assertTrue(hotHigh.recommendedFluidBumpMlPerHr >= 250)
    }

    @Test
    fun `entitlement skus and tier state match commercial catalog`() {
        assertEquals(
            setOf("paceband_pro_monthly", "paceband_pro_yearly", "paceband_pro_lifetime"),
            BillingSku.entries.map { it.productId }.toSet(),
        )
        val free = EntitlementState(tier = AppTier.FREE)
        assertFalse(free.isPro)
        val pro = EntitlementState(tier = AppTier.PRO, isProPreviewEnabled = true)
        assertTrue(pro.isPro)
    }
}
