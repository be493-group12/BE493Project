package com.group12.vela.guidance

/** Thresholds for the prompts. All of them can be tuned live in Developer options. */
data class GuidanceConfig(
    /** Contact score (0..1) at or above which the probe counts as coupled to the skin. */
    val contactGood: Double = 0.35,
    /** Motion index (% change per frame) below which the probe counts as "not moving". */
    val motionStill: Double = 1.2,
    /** Motion index above which the probe counts as "moving too fast". */
    val motionFast: Double = 14.0,
    /** Largest tilt away from flat, in degrees, before "keep the probe flat" (needs an IMU). */
    val tiltMaxDeg: Double = 30.0,
    /** No frame for this long means the probe has stopped sending images. */
    val staleMs: Long = 1500,
    /** Multiplies every region's required time. 0.3 makes a quick demo, 1.0 is the real protocol. */
    val timeScale: Double = 1.0,
)

/** What the patient is told. [ok] = the scan is progressing. */
enum class Prompt(val headline: String, val detail: String, val ok: Boolean) {
    WAITING("Waiting for the probe", "Make sure the probe is switched on and connected.", false),
    PLACE_PROBE("Place the probe on your skin", "Add gel and rest the probe flat with light pressure.", false),
    SLOW_DOWN("Slow down", "Glide more slowly so nothing is missed.", false),
    KEEP_MOVING("Keep gliding", "Move slowly along the line toward the nipple.", false),
    KEEP_FLAT("Keep the probe flat", "Hold the probe level against your skin.", false),
    GOOD("Good - keep going", "Steady speed and good contact.", true),
    PAUSED("Paused", "Tap resume when you are ready.", false),
    COMPLETE("All areas covered", "You can finish your scan.", true),
}

/** The two image-derived signals the engine needs for one frame. */
class FrameSignal(val timeMs: Long, val contact: Double, val motion: Double)

/** Immutable picture of the scan for the UI. */
data class GuidanceSnapshot(
    /** Region being scanned now, or -1 when everything is done. */
    val currentIndex: Int,
    val prompt: Prompt,
    /** Progress 0..1 of every region. */
    val fractions: List<Float>,
    val done: List<Boolean>,
    val skipped: List<Boolean>,
    /** Average contact score while each region was being scanned (0 when not started). */
    val meanContact: List<Float>,
    /** Overall coverage 0..1. */
    val coverage: Float,
    val contact: Double,
    val motion: Double,
    val allDone: Boolean,
)

/**
 * Turns the live image signals into prompts and coverage. Pure Kotlin, unit-tested.
 *
 * IMPORTANT (current prototype): there is no position tracking yet, so the engine cannot know
 * WHERE the probe is. It asks for one region at a time and gives that region credit for every
 * moment the image shows good skin contact at a sensible sweep speed. "Coverage" is therefore
 * guided scan time, not measured area. When the IMU is integrated, [tick] already accepts the
 * probe tilt and the region check can be tightened using orientation and position.
 */
class GuidanceEngine(
    val regions: List<ScanRegion>,
    var config: GuidanceConfig = GuidanceConfig(),
) {
    private val validMs = LongArray(regions.size)
    private val skipped = BooleanArray(regions.size)
    private val contactSum = DoubleArray(regions.size)
    private val contactSamples = IntArray(regions.size)
    private var current = if (regions.isEmpty()) -1 else 0
    private var lastTickMs = -1L

    private fun requiredMs(i: Int): Long =
        (regions[i].requiredMs * config.timeScale).toLong().coerceAtLeast(200L)

    private fun isDone(i: Int): Boolean = validMs[i] >= requiredMs(i)

    /** Next region that still needs scanning, searching forward from [from] and wrapping. */
    private fun nextOpen(from: Int, includeSkipped: Boolean): Int {
        if (regions.isEmpty()) return -1
        for (k in regions.indices) {
            val i = Math.floorMod(from + k, regions.size)
            if (!isDone(i) && (includeSkipped || !skipped[i])) return i
        }
        return -1
    }

    private fun advance(from: Int) {
        // Prefer regions not yet attempted; come back to skipped ones at the end.
        var next = nextOpen(from, includeSkipped = false)
        if (next == -1) {
            next = nextOpen(from, includeSkipped = true)
            if (next != -1) skipped[next] = false
        }
        current = next
    }

    /** "Skip for now": move on, and return to this region after the others. */
    fun skipCurrent() {
        val i = current
        if (i < 0) return
        skipped[i] = true
        advance(i + 1)
    }

    /** Jump straight to a region (tapping it in the list). */
    fun goTo(index: Int) {
        if (index in regions.indices && !isDone(index)) {
            skipped[index] = false
            current = index
        }
    }

    /**
     * Call about ten times a second.
     *
     * @param signal  latest frame analysis, or null if no frame has arrived yet
     * @param tiltDeg probe tilt away from flat from the IMU, or null when no IMU is connected
     */
    fun tick(nowMs: Long, signal: FrameSignal?, tiltDeg: Double?, paused: Boolean): GuidanceSnapshot {
        val dt = if (lastTickMs < 0) 0L else (nowMs - lastTickMs).coerceIn(0L, 500L)
        lastTickMs = nowMs

        if (current >= 0 && isDone(current)) advance(current + 1)
        val i = current

        val prompt: Prompt = when {
            i < 0 -> Prompt.COMPLETE
            paused -> Prompt.PAUSED
            signal == null || nowMs - signal.timeMs > config.staleMs -> Prompt.WAITING
            signal.contact < config.contactGood -> Prompt.PLACE_PROBE
            signal.motion >= 0 && signal.motion > config.motionFast -> Prompt.SLOW_DOWN
            // Behind the nipple the probe is meant to be angled, so the tilt check is skipped.
            tiltDeg != null && tiltDeg > config.tiltMaxDeg &&
                regions[i].kind != RegionKind.RETROAREOLAR -> Prompt.KEEP_FLAT
            // Rocking in place is the technique behind the nipple, so "still" is fine there.
            signal.motion >= 0 && signal.motion < config.motionStill &&
                regions[i].kind != RegionKind.RETROAREOLAR -> Prompt.KEEP_MOVING
            else -> Prompt.GOOD
        }

        if (i >= 0 && signal != null && prompt != Prompt.PAUSED && prompt != Prompt.WAITING) {
            contactSum[i] += signal.contact
            contactSamples[i]++
        }
        if (i >= 0 && prompt == Prompt.GOOD) {
            validMs[i] = validMs[i] + dt
            if (isDone(i)) advance(i + 1)
        }

        return snapshot(prompt, signal)
    }

    private fun snapshot(prompt: Prompt, signal: FrameSignal?): GuidanceSnapshot {
        var total = 0.0
        var got = 0.0
        val fractions = ArrayList<Float>(regions.size)
        val done = ArrayList<Boolean>(regions.size)
        val skip = ArrayList<Boolean>(regions.size)
        val contact = ArrayList<Float>(regions.size)
        for (k in regions.indices) {
            val required = requiredMs(k).toDouble()
            val valid = validMs[k].toDouble().coerceAtMost(required)
            total += required
            got += valid
            fractions += (valid / required).toFloat()
            done += isDone(k)
            skip += (skipped[k] && !isDone(k))
            contact += if (contactSamples[k] > 0) (contactSum[k] / contactSamples[k]).toFloat() else 0f
        }
        val allDone = regions.isNotEmpty() && done.all { it }
        return GuidanceSnapshot(
            currentIndex = if (allDone) -1 else current,
            prompt = if (allDone) Prompt.COMPLETE else prompt,
            fractions = fractions,
            done = done,
            skipped = skip,
            meanContact = contact,
            coverage = if (total > 0) (got / total).toFloat() else 0f,
            contact = signal?.contact ?: 0.0,
            motion = signal?.motion ?: -1.0,
            allDone = allDone,
        )
    }
}
