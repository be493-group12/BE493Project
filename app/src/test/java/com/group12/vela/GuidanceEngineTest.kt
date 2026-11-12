package com.group12.vela

import com.group12.vela.guidance.BreastSide
import com.group12.vela.guidance.FrameSignal
import com.group12.vela.guidance.GuidanceConfig
import com.group12.vela.guidance.GuidanceEngine
import com.group12.vela.guidance.GuidanceSnapshot
import com.group12.vela.guidance.Prompt
import com.group12.vela.guidance.RegionKind
import com.group12.vela.guidance.ScanPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidanceEngineTest {

    private val goodContact = 0.8
    private val goodMotion = 6.0

    /** Feed the engine [ms] of identical frames at 10 Hz and return the last snapshot. */
    private fun run(
        engine: GuidanceEngine,
        startMs: Long,
        ms: Long,
        contact: Double = goodContact,
        motion: Double = goodMotion,
        tilt: Double? = null,
        paused: Boolean = false,
    ): GuidanceSnapshot {
        var t = startMs
        var last = engine.tick(t, FrameSignal(t, contact, motion), tilt, paused)
        while (t < startMs + ms) {
            t += 100
            last = engine.tick(t, FrameSignal(t, contact, motion), tilt, paused)
        }
        return last
    }

    @Test
    fun planHasTwelveSweepsPlusTwoExtraRegions() {
        for (side in BreastSide.values()) {
            val regions = ScanPlan.regions(side)
            assertEquals(14, regions.size)
            assertEquals(12, regions.count { it.kind == RegionKind.RADIAL })
            assertEquals("clock-12", regions.first().id)
            assertEquals(RegionKind.AXILLARY_TAIL, regions.last().kind)
            assertEquals(regions.size, regions.map { it.id }.toSet().size)
        }
        assertTrue(ScanPlan.isUpperOuter(BreastSide.LEFT, 2))
        assertFalse(ScanPlan.isUpperOuter(BreastSide.LEFT, 10))
        assertTrue(ScanPlan.isUpperOuter(BreastSide.RIGHT, 10))
        assertEquals(-90f, ScanPlan.angleDegrees(12), 1e-6f)
        assertEquals(0f, ScanPlan.angleDegrees(3), 1e-6f)
        assertEquals(90f, ScanPlan.angleDegrees(6), 1e-6f)
    }

    @Test
    fun goodSignalCompletesTheFirstRegionAndMovesOn() {
        val engine = GuidanceEngine(ScanPlan.regions(BreastSide.LEFT))
        val mid = run(engine, 0, 2500)
        assertEquals(0, mid.currentIndex)
        assertEquals(Prompt.GOOD, mid.prompt)
        assertEquals(0.5f, mid.fractions[0], 0.05f)
        val after = run(engine, 2600, 3000)
        assertTrue(after.done[0])
        assertEquals(1, after.currentIndex)
    }

    @Test
    fun noCreditWithoutContactOrWhenTooFastOrStill() {
        val engine = GuidanceEngine(ScanPlan.regions(BreastSide.LEFT))
        assertEquals(Prompt.PLACE_PROBE, run(engine, 0, 3000, contact = 0.05).prompt)
        assertEquals(Prompt.SLOW_DOWN, run(engine, 3100, 3000, motion = 40.0).prompt)
        val still = run(engine, 6200, 3000, motion = 0.3)
        assertEquals(Prompt.KEEP_MOVING, still.prompt)
        assertEquals(0f, still.fractions[0], 1e-6f)
        assertEquals(0f, still.coverage, 1e-6f)
    }

    @Test
    fun staleFramesAndPauseGiveNoCredit() {
        val engine = GuidanceEngine(ScanPlan.regions(BreastSide.LEFT))
        // The last frame arrived at t=0; by t=5000 it is stale.
        val stale = engine.tick(5000, FrameSignal(0, goodContact, goodMotion), null, false)
        assertEquals(Prompt.WAITING, stale.prompt)
        assertEquals(Prompt.WAITING, engine.tick(5100, null, null, false).prompt)
        val paused = run(engine, 5200, 2000, paused = true)
        assertEquals(Prompt.PAUSED, paused.prompt)
        assertEquals(0f, paused.coverage, 1e-6f)
    }

    @Test
    fun tiltPromptNeedsAnImuAndIsSkippedBehindTheNipple() {
        val regions = ScanPlan.regions(BreastSide.RIGHT)
        val engine = GuidanceEngine(regions)
        assertEquals(Prompt.KEEP_FLAT, run(engine, 0, 1000, tilt = 55.0).prompt)
        assertEquals(Prompt.GOOD, run(engine, 1100, 500, tilt = 5.0).prompt)
        val retro = regions.indexOfFirst { it.kind == RegionKind.RETROAREOLAR }
        engine.goTo(retro)
        val snapshot = run(engine, 1700, 1000, motion = 0.2, tilt = 55.0)
        assertEquals(retro, snapshot.currentIndex)
        assertEquals(Prompt.GOOD, snapshot.prompt)
    }

    @Test
    fun skippedRegionsComeBackAtTheEndAndFullScanReachesFullCoverage() {
        val regions = ScanPlan.regions(BreastSide.LEFT)
        val engine = GuidanceEngine(regions, GuidanceConfig(timeScale = 0.2))
        engine.skipCurrent()
        var snapshot = run(engine, 0, 100)
        assertEquals(1, snapshot.currentIndex)
        assertTrue(snapshot.skipped[0])

        var t = 200L
        var guard = 0
        while (!snapshot.allDone && guard < 400) {
            snapshot = run(engine, t, 500)
            t += 600
            guard++
        }
        assertTrue("scan should finish", snapshot.allDone)
        assertEquals(-1, snapshot.currentIndex)
        assertEquals(Prompt.COMPLETE, snapshot.prompt)
        assertEquals(1f, snapshot.coverage, 1e-4f)
        assertTrue(snapshot.done.all { it })
        assertFalse(snapshot.skipped.any { it })
    }
}
