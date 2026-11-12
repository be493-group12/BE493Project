package com.group12.vela.imaging

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** How well the simulated probe is coupled to the skin. */
enum class SimContact(val label: String) {
    AIR("In the air"),
    PARTIAL("Partial contact"),
    GOOD("Good contact"),
}

/** How fast the simulated probe is being swept. */
enum class SimMotion(val label: String, val mmPerSecond: Double) {
    STILL("Held still", 0.0),
    SLOW("Very slow", 1.5),
    STEADY("Steady sweep", 10.0),
    FAST("Too fast", 60.0),
}

/**
 * Makes B-mode-looking frames without any hardware, so the whole app (guided scan, frame
 * analysis, recording) can be exercised in the Android Studio emulator.
 *
 * It is NOT a physical model. It paints a strip of fake breast anatomy once (skin, fat with
 * Cooper's ligaments, glandular tissue with a few dark "masses", chest muscle, ribs), covers it
 * in speckle, and each frame shows the slice of that strip under the simulated probe. Pure
 * Kotlin: no Android classes.
 */
class TissueSimulator(seed: Int = 7) {

    companion object {
        const val FIELD_W = 1536
        const val FIELD_H = 384

        /** Length of the simulated sweep path that the strip represents. */
        const val FIELD_MM_W = 240.0

        /** Depth the strip represents. */
        const val FIELD_MM_H = 60.0

        /** Width of the simulated linear array. */
        const val APERTURE_MM = 40.0

        /** Depth (mm) for SDK-style depth index 0..3. */
        val DEPTHS_MM = floatArrayOf(20f, 30f, 40f, 60f)
    }

    private val field = ByteArray(FIELD_W * FIELD_H)
    private val lut = IntArray(256)
    private var noiseState = 0x2545F491

    init {
        build(seed)
    }

    // ------------------------------------------------------------------ anatomy strip

    private fun build(seed: Int) {
        var s = seed * 7919 + 17
        // Lesions: centre (fraction of strip, fraction of depth), radii in strip pixels, echo level.
        val lesions = arrayOf(
            doubleArrayOf(0.22, 0.42, 58.0, 30.0, 0.07),
            doubleArrayOf(0.58, 0.36, 36.0, 34.0, 0.02),
            doubleArrayOf(0.84, 0.50, 46.0, 26.0, 0.10),
        )
        for (y in 0 until FIELD_H) {
            val d = y.toDouble() / FIELD_H
            for (x in 0 until FIELD_W) {
                val u = x.toDouble() / FIELD_W
                var echo = layerEcho(u, d)
                for (l in lesions) {
                    val dx = (x - l[0] * FIELD_W) / l[2]
                    val dy = (y - l[1] * FIELD_H) / l[3]
                    val r2 = dx * dx + dy * dy
                    if (r2 < 1.0) {
                        echo = l[4]
                    } else if (abs(dx) < 0.8 && dy > 0.0 && dy < 3.0 && l[4] < 0.05) {
                        echo *= 1.35 // posterior enhancement behind the cyst-like one
                    }
                }
                // xorshift random number -> Rayleigh-distributed speckle with mean 1.
                s = s xor (s shl 13)
                s = s xor (s ushr 17)
                s = s xor (s shl 5)
                val uniform = ((s ushr 8) and 0xFFFF) / 65536.0
                val speckle = sqrt(-ln(1.0 - uniform * 0.999)) / 0.886
                val v = echo * speckle * 150.0
                field[y * FIELD_W + x] = v.coerceIn(0.0, 255.0).toInt().toByte()
            }
        }
    }

    /** Base brightness (0..1) of the tissue layer at strip position [u] and depth fraction [d]. */
    private fun layerEcho(u: Double, d: Double): Double {
        val fatEnd = 0.30 + 0.05 * sin(2 * PI * u * 3.0)
        val glandEnd = 0.62 + 0.04 * sin(2 * PI * u * 2.0 + 1.0)
        return when {
            d < 0.035 -> 0.95 // skin line
            d < fatEnd -> {
                // fat lobules with thin bright curved septa
                val septa = abs(sin(2 * PI * (u * 9.0 + d * 4.0)))
                if (septa > 0.985) 0.85 else 0.30
            }
            d < glandEnd -> 0.62 + 0.16 * sin(2 * PI * (u * 5.0 + d * 3.0)) * sin(2 * PI * u * 1.7)
            d < glandEnd + 0.05 -> 0.26 // retromammary fat
            d < 0.82 -> 0.36 + 0.12 * sin(2 * PI * (d * 60.0 + u * 6.0)) // pectoral muscle fibres
            d < 0.845 -> if ((u * 8.0) % 1.0 < 0.55) 1.0 else 0.35 // rib surfaces / pleura
            else -> if ((u * 8.0) % 1.0 < 0.55) 0.03 else 0.16 // rib shadows
        }
    }

    // ------------------------------------------------------------------ rendering

    /**
     * Paint one frame into [out] (packed ARGB, [width] x [height]).
     *
     * @param positionMm   where along the sweep path the probe is
     * @param depthMm      imaging depth shown top-to-bottom
     * @param gain         30..105 (same range as the SonoStar SDK)
     * @param dynamicRange 40..110
     */
    fun render(
        out: IntArray,
        width: Int,
        height: Int,
        positionMm: Double,
        depthMm: Float,
        gain: Int,
        dynamicRange: Int,
        enhance: Int,
        harmonic: Boolean,
        contact: SimContact,
        frameIndex: Long,
    ) {
        // Brightness / contrast lookup table from the imaging settings.
        val gainFactor = 2.0.pow((gain - 80) / 22.0)
        val gamma = 70.0 / dynamicRange.coerceIn(40, 110)
        val contrast = 1.0 + 0.06 * enhance + (if (harmonic) 0.10 else 0.0)
        for (i in 0..255) {
            var v = (i / 255.0).pow(gamma) * 255.0 * gainFactor
            v = (v - 110.0) * contrast + 110.0
            lut[i] = v.coerceIn(0.0, 255.0).toInt()
        }

        val aperturePx = APERTURE_MM / FIELD_MM_W * FIELD_W
        val startPx = positionMm / FIELD_MM_W * FIELD_W
        val depthPx = depthMm / FIELD_MM_H * FIELD_H
        var n = noiseState xor (frameIndex.toInt() * 1103515245)
        if (n == 0) n = 0x1234567

        for (y in 0 until height) {
            val depthFraction = y.toDouble() / height
            val mm = depthFraction * depthMm
            val fy = (depthFraction * depthPx).toInt().coerceIn(0, FIELD_H - 1)
            val attenuation = exp(-0.012 * mm)
            // What a probe in the air shows: a few bright reverberation bands, then nothing.
            val airValue = if (mm < 11.0 && (mm % 2.2) < 0.55) (230.0 * exp(-mm / 4.5)) else 4.0
            val rowBase = y * width
            for (x in 0 until width) {
                val fx = Math.floorMod((startPx + x * aperturePx / width).toInt(), FIELD_W)
                var v = (field[fy * FIELD_W + fx].toInt() and 0xFF) * attenuation
                when (contact) {
                    SimContact.GOOD -> Unit
                    SimContact.AIR -> v = airValue
                    SimContact.PARTIAL -> if (x < width * 0.75) v = airValue
                }
                n = n xor (n shl 13)
                n = n xor (n ushr 17)
                n = n xor (n shl 5)
                val noise = ((n ushr 9) and 0xF) - 7 // electronic noise, about +/-7 gray levels
                val gray = (lut[v.toInt().coerceIn(0, 255)] + noise).coerceIn(0, 255)
                out[rowBase + x] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
            }
        }
        noiseState = n
    }
}
