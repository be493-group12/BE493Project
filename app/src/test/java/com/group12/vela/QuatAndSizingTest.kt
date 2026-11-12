package com.group12.vela

import com.group12.vela.data.BraSizing
import com.group12.vela.imu.Quat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuatAndSizingTest {

    @Test
    fun identityQuaternionIsTheIdentityMatrix() {
        val m = Quat.IDENTITY.toMatrix()
        val expected = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        for (i in 0 until 9) assertEquals(expected[i], m[i], 1e-12)
        assertEquals(0.0, Quat.IDENTITY.tiltDeg(), 1e-9)
    }

    @Test
    fun ninetyDegreesAboutZTurnsXIntoY() {
        val m = Quat.fromAxisAngle(0.0, 0.0, 1.0, 90.0).toMatrix()
        // First column = where the sensor's X axis ends up.
        assertEquals(0.0, m[0], 1e-9)
        assertEquals(1.0, m[3], 1e-9)
        assertEquals(0.0, m[6], 1e-9)
        val (roll, pitch, yaw) = Quat.fromAxisAngle(0.0, 0.0, 1.0, 90.0).toEulerDeg()
        assertEquals(0.0, roll, 1e-6)
        assertEquals(0.0, pitch, 1e-6)
        assertEquals(90.0, yaw, 1e-6)
    }

    @Test
    fun rollAboutXTiltsTheProbe() {
        val q = Quat.fromAxisAngle(1.0, 0.0, 0.0, 40.0)
        assertEquals(40.0, q.toEulerDeg().first, 1e-6)
        assertEquals(40.0, q.tiltDeg(), 1e-6)
    }

    @Test
    fun tareMakesTheCurrentPoseZero() {
        val reference = Quat.fromAxisAngle(0.3, 0.5, 0.8, 70.0)
        val tared = reference.conjugate() * reference
        assertEquals(0.0, tared.x, 1e-9)
        assertEquals(0.0, tared.y, 1e-9)
        assertEquals(0.0, tared.z, 1e-9)
        assertEquals(1.0, tared.w, 1e-9)
        // A further 25 degree roll after the tare reads as exactly 25 degrees of tilt.
        val later = reference * Quat.fromAxisAngle(1.0, 0.0, 0.0, 25.0)
        assertEquals(25.0, (reference.conjugate() * later).tiltDeg(), 1e-6)
    }

    @Test
    fun quaternionProductMatchesMatrixProduct() {
        val a = Quat.fromAxisAngle(1.0, 2.0, 3.0, 33.0)
        val b = Quat.fromAxisAngle(-2.0, 0.5, 1.0, 71.0)
        val ma = a.toMatrix()
        val mb = b.toMatrix()
        val mab = (a * b).toMatrix()
        for (r in 0 until 3) for (c in 0 until 3) {
            var sum = 0.0
            for (k in 0 until 3) sum += ma[r * 3 + k] * mb[k * 3 + c]
            assertEquals(sum, mab[r * 3 + c], 1e-9)
        }
    }

    @Test
    fun braSizeMatchesTheFigmaExample() {
        assertEquals("34C", BraSizing.suggest(32.0, 35.0))
        assertEquals("36B", BraSizing.suggest(33.0, 35.0))
        assertEquals("34C", BraSizing.suggest(BraSizing.cmToInches(81.3), BraSizing.cmToInches(88.9)))
        assertNull(BraSizing.suggest(35.0, 32.0))
        assertNull(BraSizing.suggest(5.0, 8.0))
    }

    @Test
    fun cupSizeSetsTheStartingDepth() {
        assertEquals(3, BraSizing.cupIndex("34C"))
        assertEquals(5, BraSizing.cupIndex("36 dd"))
        assertEquals(5, BraSizing.cupIndex("36E"))
        assertNull(BraSizing.cupIndex("large"))
        assertEquals(35, BraSizing.suggestedDepthMm("32A"))
        assertEquals(45, BraSizing.suggestedDepthMm("34C"))
        assertEquals(60, BraSizing.suggestedDepthMm("38G"))
        assertEquals(45, BraSizing.suggestedDepthMm(null))
    }
}
