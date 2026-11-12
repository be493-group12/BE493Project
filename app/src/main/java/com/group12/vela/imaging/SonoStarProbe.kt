package com.group12.vela.imaging

import android.graphics.Bitmap
import android.os.SystemClock
import com.group12.vela.core.AnalysisSource
import com.group12.vela.core.DevSettings
import com.group12.vela.core.EventLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The real SonoStar wireless probe, driven through [SonoStarSdk].
 *
 * How the SDK works (from the vendor demo): you register a USCallback, add the SDK's USFragment
 * to the screen, and join the probe's Wi-Fi hotspot. The fragment then connects by itself and
 * the callback starts receiving `onProbeConnected`, `onProbeLive` and a Bitmap for every frame.
 *
 * The USFragment itself is kept in the activity by [SdkStage]. This class is the part with no
 * UI: it receives the callbacks and exposes them as an [UltrasoundProbe].
 */
class SonoStarProbe(
    private val scope: CoroutineScope,
    private val settings: StateFlow<DevSettings>,
) : UltrasoundProbe {

    override val kind = ProbeKind.SONOSTAR

    private val _state = MutableStateFlow<ProbeState>(initialState())
    override val state: StateFlow<ProbeState> = _state.asStateFlow()

    private val _frame = MutableStateFlow<UsFrame?>(null)
    override val frame: StateFlow<UsFrame?> = _frame.asStateFlow()

    private val _params = MutableStateFlow(ProbeParams())
    override val params: StateFlow<ProbeParams> = _params.asStateFlow()

    private val _info = MutableStateFlow(ProbeInfo(name = "SonoStar wireless probe", detail = "Not connected"))
    override val info: StateFlow<ProbeInfo> = _info.asStateFlow()

    /** Frames per second arriving on each of the SDK's two image callbacks (for Developer options). */
    private val _callbackRates = MutableStateFlow(Pair(0f, 0f))
    val callbackRates: StateFlow<Pair<Float, Float>> = _callbackRates.asStateFlow()

    private val displayRing = FrameRing()
    private val rawRing = FrameRing()

    private var callbackRegistered = false

    /** True once USSetting.registerCallback has succeeded (shown in Developer options > SDK). */
    val isCallbackRegistered: Boolean get() = callbackRegistered

    @Volatile private var seq = 0L
    @Volatile private var lastPublishNanos = 0L
    @Volatile private var lastRawNanos = 0L

    /** True once the SDK has told us live/frozen itself (onProbeLive), so we stop guessing. */
    @Volatile private var liveReported = false
    private var displayCount = 0
    private var rawCount = 0
    private var rateWindowStart = 0L

    private fun initialState(): ProbeState =
        if (SonoStarSdk.isPresent) {
            ProbeState.Disconnected
        } else {
            ProbeState.Unavailable("SonoStar SDK not found. Copy its .aar into app/libs and rebuild.")
        }

    override fun activate() {
        _state.value = initialState()
        EventLog.add("SDK", if (SonoStarSdk.isPresent) "SonoStar SDK selected" else "SonoStar SDK selected but the library is missing")
    }

    override fun deactivate() {
        _state.value = initialState()
        _frame.value = null
        _info.update { it.copy(detail = "Not connected") }
    }

    /**
     * Step 1 of the vendor demo's onCreate: register the callback and choose which of the SDK's
     * own controls are visible. Must run on the main thread BEFORE the USFragment is added.
     */
    fun prepare(): Boolean {
        if (!SonoStarSdk.isPresent) return false
        if (!callbackRegistered) {
            val result = SonoStarSdk.registerCallback { method, args -> onSdkCallback(method, args) }
            callbackRegistered = result.ok
            EventLog.add("SDK", "registerCallback -> $result")
        }
        applyOverlaySettings()
        return callbackRegistered
    }

    /** USSetting.showUSButton / visibleInformation from the current developer settings. */
    fun applyOverlaySettings() {
        val s = settings.value
        SonoStarSdk.callSetting("showUSButton", s.sdkShowButtons)
        SonoStarSdk.callSetting("visibleInformation", s.sdkShowInfo)
    }

    /** Called when the USFragment has been removed from the screen. */
    fun onHostRemoved() {
        _state.value = initialState()
        _frame.value = null
    }

    // ------------------------------------------------------------------ callbacks from the SDK

    private fun onSdkCallback(method: String, args: Array<out Any?>) {
        when (method) {
            "onRealTimeImage" -> onImage(args, FrameSource.SDK_DISPLAY)
            "onRawBModeCapture" -> onImage(args, FrameSource.SDK_RAW_B)
            "onProbeConnected" -> onProbeConnected(args.getOrNull(0) as? Boolean ?: false)
            "onProbeLive" -> {
                val live = args.getOrNull(0) as? Boolean ?: false
                liveReported = true
                _state.value = ProbeState.Connected(live)
                EventLog.add("SDK", "onProbeLive($live)")
            }
            "onSaveImage", "onSaveVideo", "onSaveReport", "onSaveDcm" ->
                EventLog.add("SDK", "$method: ${args.getOrNull(0)}  patient=${args.getOrNull(1)}")
            else -> EventLog.add("SDK", "$method(${args.joinToString { it.toString() }})")
        }
    }

    private fun onProbeConnected(connected: Boolean) {
        EventLog.add("SDK", "onProbeConnected($connected)")
        liveReported = false
        if (!connected) {
            _state.value = ProbeState.Disconnected
            _info.update { it.copy(detail = "Not connected") }
            return
        }
        _state.value = ProbeState.Connected(live = false)
        // The SDK calls us on its own thread; talk back to it from the main thread.
        scope.launch(Dispatchers.Main) {
            val probeType = SonoStarSdk.callUtil("getProbeType").value?.toString() ?: "unknown"
            _info.update { it.copy(detail = "Connected - probe type: $probeType") }
            EventLog.add("SDK", "Probe type: $probeType")
            if (settings.value.autoExamPreset) selectDefaultExam(probeType)
            delay(300)
            refreshParams()
        }
    }

    /**
     * Breast imaging uses the "small parts" preset on a linear probe. The vendor demo picks a
     * preset right after connecting, so we do the same.
     */
    private fun selectDefaultExam(probeType: String) {
        val presets = SonoStarSdk.examPresets()
        if (presets.isEmpty()) return
        val isLinear = !probeType.contains("Not", ignoreCase = true)
        val wanted = if (isLinear) {
            listOf("LINE_EXAM_BREAST", "LINE_EXAM_SMALL_PARTS", "LINE_EXAM_THYROID", "LINE_EXAM_CAROTID")
        } else {
            listOf("NOT_LINE_EXAM_BREAST", "NOT_LINE_EXAM_CARDIAC")
        }
        val choice = wanted.firstNotNullOfOrNull { name -> presets.firstOrNull { it.first == name } }
            ?: presets.firstOrNull { it.first.startsWith(if (isLinear) "LINE_EXAM" else "NOT_LINE_EXAM") }
            ?: return
        selectExamination(choice.first, choice.second)
    }

    /** USSetting.selectExamination(value) where [value] is one of the SDK's EXAM constants. */
    fun selectExamination(name: String, value: Any?) {
        val result = SonoStarSdk.callSetting("selectExamination", value)
        EventLog.add("SDK", "selectExamination($name) -> $result")
        if (result.ok) _params.update { it.copy(examPreset = name) }
        refreshSoon()
    }

    private fun onImage(args: Array<out Any?>, source: FrameSource) {
        val bitmap = args.firstOrNull { it is Bitmap } as? Bitmap ?: return
        val now = SystemClock.elapsedRealtimeNanos()
        countForRates(source, now)
        if (source == FrameSource.SDK_RAW_B) lastRawNanos = now

        // Which callback feeds the rest of the app?
        val rawIsFlowing = now - lastRawNanos < 1_000_000_000L
        val wanted = when (settings.value.analysisSource) {
            AnalysisSource.DISPLAY -> source == FrameSource.SDK_DISPLAY
            AnalysisSource.RAW_B -> source == FrameSource.SDK_RAW_B
            AnalysisSource.AUTO ->
                if (rawIsFlowing) source == FrameSource.SDK_RAW_B else source == FrameSource.SDK_DISPLAY
        }
        if (!wanted) return

        // Frame-rate cap so copying never falls behind the probe.
        val minInterval = 1_000_000_000L / settings.value.maxFrameRate.coerceIn(1, 60)
        if (now - lastPublishNanos < minInterval) return
        lastPublishNanos = now

        // The SDK owns [bitmap]; copy it before this callback returns.
        val ring = if (source == FrameSource.SDK_RAW_B) rawRing else displayRing
        val copy = ring.copyOf(bitmap) ?: return
        // Both callbacks pass the scale (mm per pixel) as their first float argument.
        val scale = (args.firstOrNull { it is Float } as? Float) ?: 0f
        seq++
        _frame.value = UsFrame(
            seq = seq,
            timeNanos = now,
            wallClockMs = System.currentTimeMillis(),
            bitmap = copy,
            mmPerPixel = if (scale.isFinite() && scale > 0f) scale else 0f,
            source = source,
        )
        // A frame means a probe is connected. Until the SDK reports live/frozen itself, assume
        // frames mean "live".
        val current = _state.value
        if (!current.isConnected || (!liveReported && !current.isLive)) {
            _state.value = ProbeState.Connected(live = true)
        }
    }

    @Synchronized
    private fun countForRates(source: FrameSource, now: Long) {
        if (rateWindowStart == 0L) rateWindowStart = now
        if (source == FrameSource.SDK_RAW_B) rawCount++ else displayCount++
        val elapsed = now - rateWindowStart
        if (elapsed >= 1_000_000_000L) {
            val seconds = elapsed / 1e9f
            _callbackRates.value = Pair(displayCount / seconds, rawCount / seconds)
            displayCount = 0
            rawCount = 0
            rateWindowStart = now
        }
    }

    // ------------------------------------------------------------------ controls

    override fun setLive(live: Boolean) {
        // The SDK only has a toggle, so toggle when the current state is not the wanted one.
        val current = _state.value
        if (current is ProbeState.Connected && current.live != live) {
            val result = SonoStarSdk.callSetting("toggleLive")
            EventLog.add("SDK", "toggleLive() -> $result")
        }
    }

    /** USSetting.toggleLive() regardless of what we believe the state is. */
    fun toggleLive() {
        EventLog.add("SDK", "toggleLive() -> ${SonoStarSdk.callSetting("toggleLive")}")
    }

    override fun setGain(value: Int) {
        val v = value.coerceIn(ParamRanges.GAIN.first, ParamRanges.GAIN.last)
        if (applySetting("setGain", v)) _params.update { it.copy(gain = v) }
    }

    override fun setDepthIndex(index: Int) {
        val i = index.coerceIn(ParamRanges.DEPTH_INDEX.first, ParamRanges.DEPTH_INDEX.last)
        if (applySetting("setDepth", i)) _params.update { it.copy(depthIndex = i) }
        refreshSoon()
    }

    override fun setDynamicRange(value: Int) {
        val v = value.coerceIn(40, 110)
        if (applySetting("setDR", v)) _params.update { it.copy(dynamicRange = v) }
    }

    override fun setEnhance(level: Int) {
        val v = level.coerceIn(ParamRanges.ENHANCE.first, ParamRanges.ENHANCE.last)
        if (applySetting("setEnhanceLevel", v)) _params.update { it.copy(enhance = v) }
    }

    override fun setFocus(index: Int) {
        val v = index.coerceIn(ParamRanges.FOCUS.first, ParamRanges.FOCUS.last)
        if (applySetting("setFocus", v)) _params.update { it.copy(focus = v) }
    }

    override fun setHarmonic(on: Boolean) {
        if (applySetting("setHarmonic", on)) _params.update { it.copy(harmonic = on) }
    }

    override fun setMode(mode: String) {
        // The String is matched to the USSetting.USMode enum constant of the same name.
        if (applySetting("setUSMode", mode)) _params.update { it.copy(mode = mode) }
    }

    private fun applySetting(method: String, value: Any): Boolean {
        val result = SonoStarSdk.callSetting(method, value)
        if (!result.ok) EventLog.add("SDK", "$method($value) -> $result")
        return result.ok
    }

    private fun refreshSoon() {
        scope.launch(Dispatchers.Main) {
            delay(250)
            refreshParams()
        }
    }

    /** Read the settings back from the SDK (getGain, getDepth ...). */
    override fun refreshParams() {
        if (!SonoStarSdk.isPresent) return
        fun number(method: String): Float? {
            val result = SonoStarSdk.callSetting(method)
            return if (result.ok) result.value?.toString()?.toFloatOrNull() else null
        }
        val gain = number("getGain")
        val depthMm = number("getDepth")
        val dynamicRange = number("getDR")
        val enhance = number("getEnhanceLevel")
        val focus = number("getFocus")
        val harmonic = SonoStarSdk.callSetting("getHarmonic").value as? Boolean
        _params.update {
            it.copy(
                gain = gain?.roundToInt() ?: it.gain,
                depthMm = depthMm ?: it.depthMm,
                dynamicRange = dynamicRange?.roundToInt() ?: it.dynamicRange,
                enhance = enhance?.roundToInt() ?: it.enhance,
                focus = focus?.roundToInt() ?: it.focus,
                harmonic = harmonic ?: it.harmonic,
            )
        }
    }

    /**
     * Step through depth index 0..3 and read back the depth in millimetres for each, then
     * restore the original index. Used by Developer options and by auto-depth.
     */
    suspend fun readDepthTable(): List<Pair<Int, Float>> {
        val original = _params.value.depthIndex
        val table = ArrayList<Pair<Int, Float>>()
        for (index in ParamRanges.DEPTH_INDEX) {
            if (!SonoStarSdk.callSetting("setDepth", index).ok) continue
            delay(350)
            val mm = SonoStarSdk.callSetting("getDepth").value?.toString()?.toFloatOrNull() ?: continue
            table += Pair(index, mm)
        }
        SonoStarSdk.callSetting("setDepth", original)
        delay(250)
        refreshParams()
        EventLog.add("SDK", "Depth table: " + table.joinToString { "${it.first} = ${it.second} mm" })
        return table
    }
}
