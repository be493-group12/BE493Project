package com.group12.vela.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import kotlinx.coroutines.flow.StateFlow

enum class ProbeKind(val label: String) {
    SIMULATED("Simulated probe"),
    SONOSTAR("SonoStar wireless probe"),
}

/** Where a frame came from. */
enum class FrameSource(val label: String) {
    SIMULATED("simulated"),
    /** USCallback.onRealTimeImage: what the SDK shows on screen. */
    SDK_DISPLAY("sdk-display"),
    /** USCallback.onRawBModeCapture: the B-mode image on its own. */
    SDK_RAW_B("sdk-raw-b"),
}

/** One ultrasound image plus when it arrived. */
class UsFrame(
    val seq: Long,
    /** SystemClock.elapsedRealtimeNanos() when the frame arrived (use for timing and sync). */
    val timeNanos: Long,
    /** System.currentTimeMillis() when the frame arrived (use for file names and logs). */
    val wallClockMs: Long,
    /**
     * The pixels. This bitmap belongs to a small reusable pool and is overwritten a few frames
     * later, so copy it (bitmap.copy) if you need to keep it.
     */
    val bitmap: Bitmap,
    /** Millimetres per pixel as reported by the SDK, or 0 when unknown. */
    val mmPerPixel: Float,
    val source: FrameSource,
)

sealed interface ProbeState {
    /** The probe cannot be used at all, e.g. the SDK library is not in the app. */
    data class Unavailable(val reason: String) : ProbeState

    data object Disconnected : ProbeState

    /** [live] = scanning; false = frozen. */
    data class Connected(val live: Boolean) : ProbeState
}

val ProbeState.isConnected: Boolean get() = this is ProbeState.Connected
val ProbeState.isLive: Boolean get() = this is ProbeState.Connected && this.live

/** Imaging settings. Ranges are the SonoStar SDK's (see [ParamRanges]). */
data class ProbeParams(
    val gain: Int = 80,
    val depthIndex: Int = 1,
    /** Depth in millimetres as reported by the probe, 0 when unknown. */
    val depthMm: Float = 0f,
    val dynamicRange: Int = 70,
    val enhance: Int = 2,
    val focus: Int = 1,
    val harmonic: Boolean = false,
    val mode: String = "B",
    val examPreset: String = "",
)

/** Value ranges from the vendor demo (WirelessUSDemo MainActivity.java). */
object ParamRanges {
    val GAIN = 30..105
    val DEPTH_INDEX = 0..3
    val DYNAMIC_RANGE = listOf(40, 50, 60, 70, 80, 90, 100, 110)
    val ENHANCE = 0..4
    val FOCUS = 0..3
    val MODES = listOf("B", "BM", "Color", "PDI", "PW")
}

/** Extra facts about the probe for the status card. Null = not known. */
data class ProbeInfo(
    val name: String,
    val detail: String,
    val batteryPercent: Int? = null,
    val signal: String? = null,
)

/**
 * The one interface the rest of the app talks to. There are two implementations:
 * [SimulatedProbe] (no hardware needed) and [SonoStarProbe] (the real probe through the SDK).
 * To support another probe later, write a third class that implements this.
 */
interface UltrasoundProbe {
    val kind: ProbeKind
    val state: StateFlow<ProbeState>

    /** Latest frame (null until the first one arrives). */
    val frame: StateFlow<UsFrame?>
    val params: StateFlow<ProbeParams>
    val info: StateFlow<ProbeInfo>

    /** Called when this probe becomes the one the app is using / stops being it. */
    fun activate()
    fun deactivate()

    /** true = scan, false = freeze. */
    fun setLive(live: Boolean)
    fun setGain(value: Int)
    fun setDepthIndex(index: Int)
    fun setDynamicRange(value: Int)
    fun setEnhance(level: Int)
    fun setFocus(index: Int)
    fun setHarmonic(on: Boolean)
    fun setMode(mode: String)

    /** Re-read the settings from the device. */
    fun refreshParams()
}

/**
 * A few bitmaps reused in rotation, so showing 20 frames a second does not allocate 20 new
 * megabyte-sized bitmaps a second.
 */
class FrameRing(private val slots: Int = 4) {
    private val bitmaps = arrayOfNulls<Bitmap>(slots)
    private var next = 0

    /** Next bitmap of the given size, ready to be written to. */
    @Synchronized
    fun obtain(width: Int, height: Int): Bitmap {
        var b = bitmaps[next]
        if (b == null || b.isRecycled || b.width != width || b.height != height) {
            b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmaps[next] = b
        }
        next = (next + 1) % slots
        return b
    }

    /**
     * Copy [source] (owned by the SDK, which may reuse or recycle it as soon as the callback
     * returns) into one of our own bitmaps. Returns null if it cannot be copied.
     */
    @Synchronized
    fun copyOf(source: Bitmap): Bitmap? {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
        return try {
            val target = obtain(source.width, source.height)
            target.eraseColor(0xFF000000.toInt())
            Canvas(target).drawBitmap(source, 0f, 0f, null)
            target
        } catch (t: Throwable) {
            // e.g. a hardware bitmap, which cannot be drawn into a software canvas
            try {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } catch (t2: Throwable) {
                null
            }
        }
    }
}
