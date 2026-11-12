package com.group12.vela.imaging

import android.os.SystemClock
import com.group12.vela.core.EventLog
import com.group12.vela.core.ProbeChoice
import com.group12.vela.core.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** A frame's analysis plus timing, published for every analysed frame. */
class LiveMetrics(
    val seq: Long,
    /** elapsedRealtimeNanos of the frame this belongs to. */
    val frameTimeNanos: Long,
    val metrics: FrameMetrics,
    val source: FrameSource,
    val mmPerPixel: Float,
    /** Frames per second reaching the analysis. */
    val fps: Float,
    /** Time spent analysing this frame. */
    val analysisMs: Float,
    /** Time from the frame arriving to its analysis being ready (the app's feedback delay). */
    val latencyMs: Float,
)

/**
 * Owns the two probes, decides which one is in use, and runs every frame of the active probe
 * through [FrameAnalyzer]. Screens read [active] and [metrics]; they never talk to the SDK.
 */
class ProbeManager(
    private val scope: CoroutineScope,
    private val settingsStore: SettingsStore,
) {
    val simulated = SimulatedProbe(scope, settingsStore.settings)
    val sonostar = SonoStarProbe(scope, settingsStore.settings)

    private val _active = MutableStateFlow<UltrasoundProbe>(simulated)
    val active: StateFlow<UltrasoundProbe> = _active.asStateFlow()

    private val _metrics = MutableStateFlow<LiveMetrics?>(null)
    val metrics: StateFlow<LiveMetrics?> = _metrics.asStateFlow()

    private val analyzer = FrameAnalyzer()
    private var pixels = IntArray(0)
    private var lastFrameNanos = 0L
    private var fps = 0f
    private var started = false

    /** Which probe a [ProbeChoice] means right now. */
    fun resolve(choice: ProbeChoice, demoMode: Boolean): ProbeKind = when {
        // Outside demo mode the app only ever uses the real probe. Without it there is no
        // picture and a scan cannot be started.
        !demoMode -> ProbeKind.SONOSTAR
        choice == ProbeChoice.SIMULATED -> ProbeKind.SIMULATED
        choice == ProbeChoice.SONOSTAR -> ProbeKind.SONOSTAR
        else -> if (SonoStarSdk.isPresent) ProbeKind.SONOSTAR else ProbeKind.SIMULATED
    }

    fun start() {
        if (started) return
        started = true

        // Follow the "probe source" setting.
        scope.launch(Dispatchers.Main) {
            settingsStore.settings
                .map { resolve(it.probeChoice, it.demoMode) }
                .distinctUntilChanged()
                .collect { kind -> switchTo(kind) }
        }
        // Keep the analyser's tunable level in step with the settings.
        scope.launch {
            settingsStore.settings
                .map { it.tissueLevel }
                .distinctUntilChanged()
                .collect { analyzer.tissueLevel = it.toDouble() }
        }
        // Push the SDK overlay switches whenever they change.
        scope.launch(Dispatchers.Main) {
            settingsStore.settings
                .map { Pair(it.sdkShowButtons, it.sdkShowInfo) }
                .distinctUntilChanged()
                .collect { if (_active.value.kind == ProbeKind.SONOSTAR) sonostar.applyOverlaySettings() }
        }
        // Analyse frames from whichever probe is active. StateFlow keeps only the newest frame,
        // so if analysis is slower than the probe, frames are skipped instead of queueing up.
        scope.launch(Dispatchers.Default) {
            active.collectLatest { probe ->
                analyzer.reset()
                _metrics.value = null
                probe.frame.collect { frame -> if (frame != null) analyze(frame) }
            }
        }
    }

    private fun switchTo(kind: ProbeKind) {
        val next: UltrasoundProbe = if (kind == ProbeKind.SONOSTAR) sonostar else simulated
        val previous = _active.value
        if (previous === next && previous.state.value !is ProbeState.Disconnected) return
        if (previous !== next) previous.deactivate()
        next.activate()
        _active.value = next
        EventLog.add("PROBE", "Using ${next.kind.label}")
    }

    private fun analyze(frame: UsFrame) {
        val bitmap = frame.bitmap
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return
        if (pixels.size != w * h) pixels = IntArray(w * h)
        try {
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        } catch (t: Throwable) {
            return
        }
        // Large display images are sampled every 2nd or 3rd pixel; the statistics barely change.
        val step = when {
            w * h > 1_500_000 -> 3
            w * h > 500_000 -> 2
            else -> 1
        }
        val t0 = SystemClock.elapsedRealtimeNanos()
        val result = analyzer.analyze(pixels, w, h, step)
        val t1 = SystemClock.elapsedRealtimeNanos()

        if (lastFrameNanos != 0L) {
            val dt = (frame.timeNanos - lastFrameNanos) / 1e9f
            if (dt > 0f) {
                val instant = 1f / dt
                fps = if (fps == 0f) instant else fps * 0.85f + instant * 0.15f
            }
        }
        lastFrameNanos = frame.timeNanos

        _metrics.value = LiveMetrics(
            seq = frame.seq,
            frameTimeNanos = frame.timeNanos,
            metrics = result,
            source = frame.source,
            mmPerPixel = frame.mmPerPixel,
            fps = fps,
            analysisMs = (t1 - t0) / 1e6f,
            latencyMs = (t1 - frame.timeNanos) / 1e6f,
        )
    }
}
