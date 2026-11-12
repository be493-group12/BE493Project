package com.group12.vela

import com.group12.vela.guidance.GuidanceConfig
import com.group12.vela.imaging.FrameAnalyzer
import com.group12.vela.imaging.SimContact
import com.group12.vela.imaging.SimMotion
import com.group12.vela.imaging.TissueSimulator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameAnalyzerTest {

    private fun gray(v: Int): Int = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test
    fun uniformImageHasExactStatistics() {
        val w = 64
        val h = 48
        val pixels = IntArray(w * h) { gray(100) }
        val m = FrameAnalyzer().analyze(pixels, w, h)
        assertEquals(w, m.width)
        assertEquals(h, m.height)
        assertEquals(100, m.min)
        assertEquals(100, m.max)
        assertEquals(100.0, m.mean, 1e-9)
        assertEquals(0.0, m.std, 1e-9)
        assertEquals(0.0, m.darkFraction, 1e-9)
        assertEquals(1.0, m.contact, 1e-9)
        assertEquals(w * h, m.histogram[100])
    }

    @Test
    fun halfBlackHalfWhiteImage() {
        val w = 64
        val h = 48
        val pixels = IntArray(w * h) { i -> if ((i % w) < w / 2) gray(0) else gray(255) }
        val m = FrameAnalyzer().analyze(pixels, w, h)
        assertEquals(0, m.min)
        assertEquals(255, m.max)
        assertEquals(127.5, m.mean, 1e-9)
        assertEquals(127.5, m.std, 1e-9)
        assertEquals(0.5, m.darkFraction, 1e-9)
        assertEquals(0.5, m.contact, 1e-9)
    }

    @Test
    fun motionIsMinusOneFirstThenZeroForIdenticalFrames() {
        val w = 64
        val h = 48
        val pixels = IntArray(w * h) { i -> gray((i * 7) % 200) }
        val analyzer = FrameAnalyzer()
        assertEquals(-1.0, analyzer.analyze(pixels, w, h).motion, 1e-9)
        assertEquals(0.0, analyzer.analyze(pixels, w, h).motion, 1e-9)
        analyzer.reset()
        assertEquals(-1.0, analyzer.analyze(pixels, w, h).motion, 1e-9)
    }

    @Test
    fun subsamplingKeepsTheAverage() {
        val w = 320
        val h = 240
        val pixels = IntArray(w * h) { i -> gray((i / w) % 256) }
        val full = FrameAnalyzer().analyze(pixels, w, h, 1)
        val sampled = FrameAnalyzer().analyze(pixels, w, h, 2)
        assertEquals(full.mean, sampled.mean, 1.0)
    }

    /** Average contact and motion of the simulated probe in one condition. */
    private fun simulate(contact: SimContact, motion: SimMotion, depthIndex: Int = 1): Pair<Double, Double> {
        val w = 480
        val h = 480
        val sim = TissueSimulator()
        val analyzer = FrameAnalyzer()
        val pixels = IntArray(w * h)
        var position = 20.0
        var contactSum = 0.0
        var motionSum = 0.0
        var motionCount = 0
        val frames = 30
        for (f in 0 until frames) {
            sim.render(pixels, w, h, position, TissueSimulator.DEPTHS_MM[depthIndex], 80, 70, 2, false, contact, f.toLong())
            val m = analyzer.analyze(pixels, w, h)
            contactSum += m.contact
            if (m.motion >= 0) {
                motionSum += m.motion
                motionCount++
            }
            position += motion.mmPerSecond / 20.0
        }
        return Pair(contactSum / frames, motionSum / motionCount)
    }

    @Test
    fun defaultThresholdsSeparateTheSimulatedConditions() {
        val config = GuidanceConfig()
        for (depthIndex in 1..3) {
            val air = simulate(SimContact.AIR, SimMotion.STEADY, depthIndex)
            val partial = simulate(SimContact.PARTIAL, SimMotion.STEADY, depthIndex)
            val still = simulate(SimContact.GOOD, SimMotion.STILL, depthIndex)
            val slow = simulate(SimContact.GOOD, SimMotion.SLOW, depthIndex)
            val steady = simulate(SimContact.GOOD, SimMotion.STEADY, depthIndex)
            val fast = simulate(SimContact.GOOD, SimMotion.FAST, depthIndex)

            assertTrue("air must read as no contact", air.first < config.contactGood)
            assertTrue("partial contact must read as poor contact", partial.first < config.contactGood)
            assertTrue("good contact must read as contact", steady.first >= config.contactGood)

            assertTrue("a still probe must read as not moving", still.second < config.motionStill)
            assertTrue("a slow sweep must count as moving", slow.second > config.motionStill)
            assertTrue("a steady sweep must be inside the good band", steady.second < config.motionFast)
            assertTrue("a fast sweep must read as too fast", fast.second > config.motionFast)
        }
    }
}
