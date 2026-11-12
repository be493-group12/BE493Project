package com.group12.vela.imaging

import android.os.SystemClock
import com.group12.vela.core.DevSettings
import com.group12.vela.core.EventLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * A stand-in probe that needs no hardware. It produces B-mode-looking frames from
 * [TissueSimulator] about 20 times a second and obeys the same settings as the real probe, so
 * every screen can be tried in the emulator. Contact and sweep speed are chosen in
 * Developer options > Guidance.
 */
class SimulatedProbe(
    private val scope: CoroutineScope,
    private val settings: StateFlow<DevSettings>,
) : UltrasoundProbe {

    override val kind = ProbeKind.SIMULATED

    private val _state = MutableStateFlow<ProbeState>(ProbeState.Disconnected)
    override val state: StateFlow<ProbeState> = _state.asStateFlow()

    private val _frame = MutableStateFlow<UsFrame?>(null)
    override val frame: StateFlow<UsFrame?> = _frame.asStateFlow()

    private val _params = MutableStateFlow(
        ProbeParams(depthMm = TissueSimulator.DEPTHS_MM[1], examPreset = "SIMULATED_BREAST"),
    )
    override val params: StateFlow<ProbeParams> = _params.asStateFlow()

    private val _info = MutableStateFlow(
        ProbeInfo(name = "Vela One probe (simulated)", detail = "Practice mode", batteryPercent = 86, signal = "Excellent"),
    )
    override val info: StateFlow<ProbeInfo> = _info.asStateFlow()

    private val simulator = TissueSimulator()
    private val ring = FrameRing()
    private var job: Job? = null

    /** Set while the app is in the background so the simulator does not waste battery. */
    @Volatile
    var suspended: Boolean = false

    override fun activate() {
        if (job != null) return
        _state.value = ProbeState.Connected(live = true)
        EventLog.add("SIM", "Simulated probe started")
        job = scope.launch(Dispatchers.Default) {
            val pixels = IntArray(WIDTH * HEIGHT)
            var seq = 0L
            var positionMm = 20.0
            var lastNanos = SystemClock.elapsedRealtimeNanos()
            while (isActive) {
                val now = SystemClock.elapsedRealtimeNanos()
                val dt = (now - lastNanos) / 1e9
                lastNanos = now
                if (_state.value.isLive && !suspended) {
                    val s = settings.value
                    val p = _params.value
                    positionMm += s.simMotion.mmPerSecond * dt
                    simulator.render(
                        out = pixels,
                        width = WIDTH,
                        height = HEIGHT,
                        positionMm = positionMm,
                        depthMm = p.depthMm,
                        gain = p.gain,
                        dynamicRange = p.dynamicRange,
                        enhance = p.enhance,
                        harmonic = p.harmonic,
                        contact = s.simContact,
                        frameIndex = seq,
                    )
                    val bitmap = ring.obtain(WIDTH, HEIGHT)
                    bitmap.setPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
                    seq++
                    _frame.value = UsFrame(
                        seq = seq,
                        timeNanos = now,
                        wallClockMs = System.currentTimeMillis(),
                        bitmap = bitmap,
                        mmPerPixel = p.depthMm / HEIGHT,
                        source = FrameSource.SIMULATED,
                    )
                }
                delay(FRAME_INTERVAL_MS)
            }
        }
    }

    override fun deactivate() {
        if (job == null) return
        job?.cancel()
        job = null
        _state.value = ProbeState.Disconnected
        _frame.value = null
        EventLog.add("SIM", "Simulated probe stopped")
    }

    override fun setLive(live: Boolean) {
        if (_state.value.isConnected) _state.value = ProbeState.Connected(live)
    }

    override fun setGain(value: Int) {
        _params.update { it.copy(gain = value.coerceIn(ParamRanges.GAIN.first, ParamRanges.GAIN.last)) }
    }

    override fun setDepthIndex(index: Int) {
        val i = index.coerceIn(ParamRanges.DEPTH_INDEX.first, ParamRanges.DEPTH_INDEX.last)
        _params.update { it.copy(depthIndex = i, depthMm = TissueSimulator.DEPTHS_MM[i]) }
    }

    override fun setDynamicRange(value: Int) {
        _params.update { it.copy(dynamicRange = value.coerceIn(40, 110)) }
    }

    override fun setEnhance(level: Int) {
        _params.update { it.copy(enhance = level.coerceIn(ParamRanges.ENHANCE.first, ParamRanges.ENHANCE.last)) }
    }

    override fun setFocus(index: Int) {
        _params.update { it.copy(focus = index.coerceIn(ParamRanges.FOCUS.first, ParamRanges.FOCUS.last)) }
    }

    override fun setHarmonic(on: Boolean) {
        _params.update { it.copy(harmonic = on) }
    }

    override fun setMode(mode: String) {
        // The simulator only draws B-mode; remember the choice so the control behaves normally.
        _params.update { it.copy(mode = mode) }
    }

    override fun refreshParams() = Unit

    private companion object {
        const val WIDTH = 480
        const val HEIGHT = 480
        const val FRAME_INTERVAL_MS = 50L
    }
}
