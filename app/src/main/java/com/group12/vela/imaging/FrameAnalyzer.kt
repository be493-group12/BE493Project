package com.group12.vela.imaging

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Numbers describing one grayscale ultrasound frame.
 *
 * This is the Kotlin port of the team's Python "grayscale analysis" (image width/height,
 * min, max and average intensity) plus two extra numbers the guidance prompts need:
 *
 *  - [contact]  0..1  how much of the image is filled with tissue signal. Low when the probe
 *                     is in the air or has no gel, high when it is coupled to skin.
 *  - [motion]   how much the image changed since the previous frame, as a percentage of the
 *                     average brightness (so it does not depend on the gain setting). Below 1
 *                     when the probe is held still, tens when it is swept quickly. -1 for the
 *                     very first frame (nothing to compare against yet).
 */
class FrameMetrics(
    val width: Int,
    val height: Int,
    val min: Int,
    val max: Int,
    val mean: Double,
    val std: Double,
    val darkFraction: Double,
    val contact: Double,
    val motion: Double,
    /** 256 bins, index = gray level. Counts are of sampled pixels (see [FrameAnalyzer.analyze]). */
    val histogram: IntArray,
)

/**
 * Pure Kotlin frame analysis (no Android classes, so it is unit-tested on the laptop).
 *
 * The image is also reduced to a coarse [gridW] x [gridH] grid of average brightness. The grid
 * is what [FrameMetrics.contact] and [FrameMetrics.motion] are computed from, which keeps them
 * cheap and insensitive to speckle noise.
 */
class FrameAnalyzer(
    private val gridW: Int = 32,
    private val gridH: Int = 24,
) {
    /** A pixel at or below this gray level counts as "black" for [FrameMetrics.darkFraction]. */
    var darkLevel: Int = 12

    /** A grid cell brighter than this counts as tissue signal for [FrameMetrics.contact]. */
    var tissueLevel: Double = 22.0

    /** Grid rows skipped at the top of the image (skin line and near-field reverberation). */
    var nearFieldRows: Int = 3

    private var previousGrid: DoubleArray? = null

    /** Forget the previous frame (call when the probe or image size changes). */
    fun reset() {
        previousGrid = null
    }

    /**
     * @param argb   pixels as packed ARGB ints, row by row (what Bitmap.getPixels returns)
     * @param step   analyse every [step]-th pixel in x and y; use 2 or 3 for very large frames
     */
    fun analyze(argb: IntArray, width: Int, height: Int, step: Int = 1): FrameMetrics {
        require(width > 0 && height > 0) { "empty frame" }
        require(argb.size >= width * height) { "pixel buffer is smaller than width * height" }
        val stride = if (step < 1) 1 else step

        val histogram = IntArray(256)
        val cellSum = DoubleArray(gridW * gridH)
        val cellCount = IntArray(gridW * gridH)

        var min = 255
        var max = 0
        var sum = 0.0
        var sumSq = 0.0
        var dark = 0
        var count = 0

        var y = 0
        while (y < height) {
            val gy = y * gridH / height
            val row = y * width
            var x = 0
            while (x < width) {
                val p = argb[row + x]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                // Standard luma weights (same result as OpenCV's BGR2GRAY to within rounding).
                val gray = (77 * r + 150 * g + 29 * b) shr 8

                histogram[gray]++
                if (gray < min) min = gray
                if (gray > max) max = gray
                if (gray <= darkLevel) dark++
                sum += gray
                sumSq += gray.toDouble() * gray
                count++

                val cell = gy * gridW + x * gridW / width
                cellSum[cell] += gray.toDouble()
                cellCount[cell]++
                x += stride
            }
            y += stride
        }

        val mean = sum / count
        val variance = (sumSq / count - mean * mean).coerceAtLeast(0.0)

        // Coarse grid of mean brightness.
        val grid = DoubleArray(gridW * gridH)
        for (i in grid.indices) {
            grid[i] = if (cellCount[i] > 0) cellSum[i] / cellCount[i] else 0.0
        }

        // Contact: fraction of grid cells below the near field that contain tissue signal.
        var tissueCells = 0
        var consideredCells = 0
        for (gy in nearFieldRows until gridH) {
            for (gx in 0 until gridW) {
                consideredCells++
                if (grid[gy * gridW + gx] >= tissueLevel) tissueCells++
            }
        }
        val contact = if (consideredCells > 0) tissueCells.toDouble() / consideredCells else 0.0

        // Motion: mean absolute change of the grid since the previous frame, as a percentage of
        // the average brightness.
        val prev = previousGrid
        val motion = if (prev != null && prev.size == grid.size) {
            var diff = 0.0
            for (i in grid.indices) diff += abs(grid[i] - prev[i])
            100.0 * (diff / grid.size) / mean.coerceAtLeast(8.0)
        } else {
            -1.0
        }
        previousGrid = grid

        return FrameMetrics(
            width = width,
            height = height,
            min = min,
            max = max,
            mean = mean,
            std = sqrt(variance),
            darkFraction = dark.toDouble() / count,
            contact = contact,
            motion = motion,
            histogram = histogram,
        )
    }
}
