package com.group12.vela.guidance

import android.os.SystemClock
import com.group12.vela.core.AppGraph
import com.group12.vela.core.EventLog
import com.group12.vela.data.BraSizing
import com.group12.vela.data.RegionResult
import com.group12.vela.data.ScanSessionRecord
import com.group12.vela.imaging.ProbeKind
import com.group12.vela.imaging.TissueSimulator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

/**
 * One guided scan from "Begin" to "Finish". It connects the pieces that already exist:
 *
 *   probe frames -> FrameAnalyzer (in ProbeManager) -> GuidanceEngine -> prompts on screen
 *                                                   -> FrameRecorder (frames + frames.csv)
 *
 * Ten times a second it reads the newest frame analysis, asks the [GuidanceEngine] what to
 * tell the patient, and publishes the answer as [snapshot]. The screen only draws [snapshot].
 */
class ScanRun(val side: BreastSide) {
    val regions: List<ScanRegion> = ScanPlan.regions(side)

    private val lock = Any()
    private val engine = GuidanceEngine(regions, AppGraph.settings.settings.value.guidanceConfig())

    private val _snapshot = MutableStateFlow(engine.tick(SystemClock.elapsedRealtime(), null, null, false))
    val snapshot: StateFlow<GuidanceSnapshot> = _snapshot.asStateFlow()

    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    /** Milliseconds of active (not paused) scanning so far. */
    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    val startedAtMs: Long = System.currentTimeMillis()

    private var job: Job? = null
    private var weStartedRecording = false
    private var recordingName: String? = null
    private var finished = false
    private var savedRecord: ScanSessionRecord? = null

    fun start(scope: CoroutineScope) {
        if (job != null) return
        val settings = AppGraph.settings.settings.value
        val probe = AppGraph.probes.active.value
        probe.setLive(true)

        if (settings.recordDuringScan && !AppGraph.recorder.state.value.recording) {
            recordingName = AppGraph.recorder.start("scan_${side.name.lowercase()}", settings.recordFormat, settings.recordFps)
            weStartedRecording = recordingName != null
        }
        EventLog.add("SCAN", "Guided scan started: ${side.label}, probe = ${probe.kind.label}")

        job = scope.launch(Dispatchers.Default) {
            if (settings.autoDepthFromProfile) applyDepthFromProfile()
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                if (!_paused.value) _elapsedMs.value = _elapsedMs.value + (now - last)
                last = now
                tick(now)
                delay(TICK_MS)
            }
        }
    }

    private fun tick(nowMs: Long) {
        val settings = AppGraph.settings.settings.value
        val live = AppGraph.probes.metrics.value
        val signal = if (live == null) {
            null
        } else {
            // Frames are stamped with elapsedRealtimeNanos, the same clock as nowMs.
            FrameSignal(live.frameTimeNanos / 1_000_000L, live.metrics.contact, live.metrics.motion)
        }
        val snap = synchronized(lock) {
            engine.config = settings.guidanceConfig()
            engine.tick(nowMs, signal, AppGraph.imu.tiltDeg(), _paused.value)
        }
        _snapshot.value = snap
        // Every recorded frame is labelled with the region being scanned when it was taken.
        AppGraph.recorder.regionTag =
            if (snap.currentIndex >= 0 && !_paused.value) regions[snap.currentIndex].id else ""
    }

    /** Pausing also freezes the probe, so nothing is recorded while the patient repositions. */
    fun setPaused(paused: Boolean) {
        if (_paused.value == paused) return
        _paused.value = paused
        AppGraph.probes.active.value.setLive(!paused)
        EventLog.add("SCAN", if (paused) "Paused" else "Resumed")
    }

    fun skipCurrent() = synchronized(lock) { engine.skipCurrent() }

    fun goTo(index: Int) = synchronized(lock) { engine.goTo(index) }

    /** Stop and save the scan under "My scans". Calling it again returns the same record. */
    fun finish(): ScanSessionRecord {
        savedRecord?.let { return it }
        val snap = _snapshot.value
        val frames = stopEverything()
        val results = regions.mapIndexed { i, region ->
            RegionResult(
                id = region.id,
                title = region.title,
                clockHour = region.clockHour,
                fraction = snap.fractions[i],
                done = snap.done[i],
                meanContact = snap.meanContact[i],
            )
        }
        val record = ScanSessionRecord(
            id = UUID.randomUUID().toString(),
            startedAtMs = startedAtMs,
            durationMs = _elapsedMs.value,
            side = side,
            coverage = snap.coverage,
            complete = snap.allDone,
            regions = results,
            probeName = AppGraph.probes.active.value.info.value.name,
            framesSaved = frames,
            recordingName = recordingName,
        )
        savedRecord = record
        AppGraph.sessions.add(record)
        EventLog.add("SCAN", "Saved: coverage ${(snap.coverage * 100).toInt()}%, complete = ${snap.allDone}, $frames frames")
        return record
    }

    /**
     * Stop without saving, and delete the frames recorded for this scan. Does nothing once the
     * scan has been saved or discarded, so the screen can call it whenever it goes away.
     */
    fun discard() {
        if (finished) return
        stopEverything()
        val name = recordingName
        if (weStartedRecording && name != null) AppGraph.recorder.delete(name)
        EventLog.add("SCAN", "Discarded")
    }

    /** @return number of frames saved by the recording this scan started (0 if none). */
    private fun stopEverything(): Int {
        if (finished) return 0
        finished = true
        job?.cancel()
        job = null
        AppGraph.recorder.regionTag = ""
        var frames = 0
        if (weStartedRecording) frames = AppGraph.recorder.stop().frames
        // Leave the probe scanning so the next screen shows a live status.
        AppGraph.probes.active.value.setLive(true)
        return frames
    }

    /**
     * Optional (Developer options > Scan): pick the imaging depth closest to the depth
     * suggested by the bra size saved under "My information".
     */
    private suspend fun applyDepthFromProfile() {
        val wantedMm = BraSizing.suggestedDepthMm(AppGraph.profile.profile.value.braSize).toFloat()
        // The SDK is driven from the main thread, like the vendor demo does.
        withContext(Dispatchers.Main) {
            val probe = AppGraph.probes.active.value
            val table: List<Pair<Int, Float>> = if (probe.kind == ProbeKind.SONOSTAR) {
                AppGraph.probes.sonostar.readDepthTable()
            } else {
                TissueSimulator.DEPTHS_MM.mapIndexed { index, mm -> Pair(index, mm) }
            }
            val best = table.minByOrNull { abs(it.second - wantedMm) }
            if (best != null) {
                probe.setDepthIndex(best.first)
                EventLog.add("SCAN", "Depth set from profile: wanted $wantedMm mm, using index ${best.first} (${best.second} mm)")
            }
        }
    }

    private companion object {
        const val TICK_MS = 100L
    }
}
