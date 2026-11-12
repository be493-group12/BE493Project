package com.group12.vela.ui.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AnalysisSource
import com.group12.vela.core.AppGraph
import com.group12.vela.core.DevSettings
import com.group12.vela.core.ProbeChoice
import com.group12.vela.imaging.ParamRanges
import com.group12.vela.imaging.ProbeKind
import com.group12.vela.imaging.ProbeParams
import com.group12.vela.imaging.ProbeState
import com.group12.vela.imaging.SonoStarSdk
import com.group12.vela.imaging.UltrasoundProbe
import com.group12.vela.imaging.isConnected
import com.group12.vela.imaging.isLive
import com.group12.vela.ui.components.KeyValueRow
import com.group12.vela.ui.components.LabeledSlider
import com.group12.vela.ui.components.SdkStageSlot
import com.group12.vela.ui.components.SegmentedToggle
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.SwitchRow
import com.group12.vela.ui.components.UsImage
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Live picture on one side, every imaging control on the other.
 *
 * The controls call the active probe's setters (imaging/UltrasoundProbe.kt). With the real
 * probe those go straight to the SDK's USSetting calls; with the simulated probe they change
 * the simulated picture, so this page behaves the same in the emulator.
 */
@Composable
internal fun ImagingTab() {
    val settings by AppGraph.settings.settings.collectAsState()
    val probe by AppGraph.probes.active.collectAsState()
    val state by probe.state.collectAsState()
    val params by probe.params.collectAsState()
    val stage by AppGraph.stage.status.collectAsState()
    var sdkView by remember { mutableStateOf(false) }

    // The SDK's own screen can only be shown while its fragment is attached.
    val sdkViewAvailable = probe.kind == ProbeKind.SONOSTAR && stage.fragmentAttached
    val showSdk = sdkView && sdkViewAvailable

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 840.dp) {
            Row(Modifier.fillMaxSize().padding(20.dp)) {
                Column(Modifier.weight(1.25f).fillMaxHeight()) {
                    LivePanel(probe, showSdk, Modifier.weight(1f).fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    LiveActions(probe, state, settings, sdkView, sdkViewAvailable, onSdkView = { sdkView = it })
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Controls(probe, state, params, settings)
                }
            }
        } else {
            // The picture stays put at the top; only the controls scroll under it.
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                LivePanel(probe, showSdk, Modifier.fillMaxWidth().height(250.dp))
                Spacer(Modifier.height(10.dp))
                LiveActions(probe, state, settings, sdkView, sdkViewAvailable, onSdkView = { sdkView = it })
                Spacer(Modifier.height(10.dp))
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Controls(probe, state, params, settings)
                }
            }
        }
    }
}

@Composable
private fun LivePanel(probe: UltrasoundProbe, showSdk: Boolean, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black)) {
        if (showSdk) {
            // The SDK draws here itself, with its own overlay and (optionally) its own buttons.
            SdkStageSlot(Modifier.fillMaxSize())
        } else {
            LiveImage(probe)
            LiveReadout(Modifier.align(Alignment.TopStart).padding(10.dp))
        }
    }
}

/** On its own so that 20 new pictures a second only redraw the picture. */
@Composable
private fun LiveImage(probe: UltrasoundProbe) {
    val frame by probe.frame.collectAsState()
    if (frame == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(if (probe.state.collectAsState().value.isConnected) "Waiting for the first image" else "No probe connected", style = VelaType.Small, color = Color(0xFF8FA3A8))
        }
    } else {
        UsImage(frame, Modifier.fillMaxSize(), showRuler = true)
    }
}

@Composable
private fun LiveReadout(modifier: Modifier) {
    val live by AppGraph.probes.metrics.collectAsState()
    val m = live ?: return
    val text = String.format(
        Locale.US,
        "%s  %dx%d  %.0f fps\n%s  contact %.2f  motion %.1f\nlatency %.0f ms",
        m.source.label,
        m.metrics.width,
        m.metrics.height,
        m.fps,
        if (m.mmPerPixel > 0f) String.format(Locale.US, "%.3f mm/px", m.mmPerPixel) else "scale unknown",
        m.metrics.contact,
        m.metrics.motion,
        m.latencyMs,
    )
    Text(
        text,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 5.dp),
        style = VelaType.Mono.copy(color = Color(0xFFE6F2F0)),
    )
}

@Composable
private fun LiveActions(
    probe: UltrasoundProbe,
    state: ProbeState,
    settings: DevSettings,
    sdkView: Boolean,
    sdkViewAvailable: Boolean,
    onSdkView: (Boolean) -> Unit,
) {
    val recorder by AppGraph.recorder.state.collectAsState()
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallButton(
                text = if (state.isLive) "Freeze" else "Go live",
                onClick = { probe.setLive(!state.isLive) },
                enabled = state.isConnected,
                leading = if (state.isLive) VIcon.SNOW else VIcon.PLAY,
                filled = true,
            )
            SmallButton(
                text = "Snapshot",
                onClick = {
                    val frame = probe.frame.value
                    if (frame == null) {
                        note = "No image to save yet."
                    } else {
                        scope.launch(Dispatchers.IO) {
                            val where = AppGraph.recorder.saveSnapshot(frame)
                            note = if (where != null) "Snapshot saved: $where" else "Snapshot could not be saved (see Log)."
                        }
                    }
                },
                leading = VIcon.IMAGE,
            )
            SmallButton(
                text = if (recorder.recording) "Stop recording (${recorder.frames})" else "Record",
                onClick = {
                    if (recorder.recording) {
                        val done = AppGraph.recorder.stop()
                        note = "Recording saved: ${done.name} (${done.frames} frames). See the Recordings tab."
                    } else {
                        val name = AppGraph.recorder.start("dev", settings.recordFormat, settings.recordFps)
                        note = if (name != null) "Recording to $name at up to ${settings.recordFps} frames a second." else "Could not start recording (see Log)."
                    }
                },
                leading = VIcon.RECORD,
                color = if (recorder.recording) VelaColors.Danger else VelaColors.Teal700,
            )
            SegmentedToggle(
                options = listOf("App view", "SDK view"),
                selectedIndex = if (sdkView && sdkViewAvailable) 1 else 0,
                onSelect = { onSdkView(it == 1) },
            )
        }
        val message = note
            ?: if (sdkView && !sdkViewAvailable) "SDK view needs the SonoStar SDK in app/libs (see the SDK tab)." else null
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(message, style = VelaType.Tiny, color = VelaColors.InkSoft)
        }
    }
}

@Composable
private fun Controls(probe: UltrasoundProbe, state: ProbeState, params: ProbeParams, settings: DevSettings) {
    val info by probe.info.collectAsState()
    val stage by AppGraph.stage.status.collectAsState()
    val scope = rememberCoroutineScope()
    val real = probe.kind == ProbeKind.SONOSTAR

    DevCard("Probe") {
        if (settings.demoMode) {
            ChoiceRow(
                label = "Demo mode: probe source",
                options = ProbeChoice.entries.map { it.label },
                selectedIndex = settings.probeChoice.ordinal,
                onSelect = { i -> AppGraph.settings.update { it.copy(probeChoice = ProbeChoice.entries[i]) } },
                hint = "Automatic picks the real probe when the SDK is in app/libs, otherwise the simulator.",
            )
            Spacer(Modifier.height(6.dp))
        }
        KeyValueRow("Active", probe.kind.label)
        KeyValueRow(
            "State",
            when (val s = state) {
                is ProbeState.Unavailable -> "Unavailable"
                ProbeState.Disconnected -> "Waiting for the probe"
                is ProbeState.Connected -> if (s.live) "Connected, live" else "Connected, frozen"
            },
        )
        KeyValueRow("Probe", info.name)
        Text(info.detail, style = VelaType.Tiny, color = VelaColors.Muted)
        if (real) {
            Spacer(Modifier.height(4.dp))
            Text("SDK screen: ${stage.note}", style = VelaType.Tiny, color = VelaColors.Muted)
        }
    }
    Spacer(Modifier.height(14.dp))

    DevCard("Image settings", subtitle = "Each control calls the matching USSetting function of the SDK.") {
        // The slider moves freely; the probe is only told when the whole-number value changes.
        var gain by remember(params.gain) { mutableStateOf(params.gain.toFloat()) }
        LabeledSlider(
            label = "Gain",
            valueText = "${gain.roundToInt()} dB",
            value = gain,
            onValueChange = {
                val before = gain.roundToInt()
                gain = it
                if (it.roundToInt() != before) probe.setGain(it.roundToInt())
            },
            valueRange = ParamRanges.GAIN.first.toFloat()..ParamRanges.GAIN.last.toFloat(),
            enabled = state.isConnected,
        )
        ChoiceRow(
            label = "Depth",
            options = ParamRanges.DEPTH_INDEX.map { "Level $it" },
            selectedIndex = params.depthIndex - ParamRanges.DEPTH_INDEX.first,
            onSelect = { probe.setDepthIndex(it + ParamRanges.DEPTH_INDEX.first) },
            hint = if (params.depthMm > 0f) "Now ${params.depthMm.roundToInt()} mm deep" else "Depth in mm is read back from the probe",
        )
        ChoiceRow(
            label = "Dynamic range",
            options = ParamRanges.DYNAMIC_RANGE.map { it.toString() },
            selectedIndex = ParamRanges.DYNAMIC_RANGE.indexOf(params.dynamicRange),
            onSelect = { probe.setDynamicRange(ParamRanges.DYNAMIC_RANGE[it]) },
        )
        ChoiceRow(
            label = "Enhancement",
            options = ParamRanges.ENHANCE.map { it.toString() },
            selectedIndex = params.enhance - ParamRanges.ENHANCE.first,
            onSelect = { probe.setEnhance(it + ParamRanges.ENHANCE.first) },
        )
        ChoiceRow(
            label = "Focus",
            options = ParamRanges.FOCUS.map { it.toString() },
            selectedIndex = params.focus - ParamRanges.FOCUS.first,
            onSelect = { probe.setFocus(it + ParamRanges.FOCUS.first) },
        )
        val modes = remember(real) {
            val fromSdk = if (real) SonoStarSdk.modeNames() else emptyList()
            fromSdk.ifEmpty { ParamRanges.MODES }
        }
        ChoiceRow(
            label = "Mode",
            options = modes,
            selectedIndex = modes.indexOfFirst { it.equals(params.mode, ignoreCase = true) },
            onSelect = { probe.setMode(modes[it]) },
            hint = "The guidance is tuned for B mode.",
        )
        SwitchRow("Harmonic imaging", params.harmonic, { probe.setHarmonic(it) })

        if (real) {
            val presets = remember { SonoStarSdk.examPresets() }
            if (presets.isNotEmpty()) {
                ChoiceRow(
                    label = "Examination preset",
                    options = presets.map { it.first },
                    selectedIndex = presets.indexOfFirst { it.first == params.examPreset },
                    onSelect = { AppGraph.probes.sonostar.selectExamination(presets[it].first, presets[it].second) },
                    hint = "The SDK's own presets (USSetting.selectExamination).",
                )
            }
        }

        var depthTable by remember { mutableStateOf<String?>(null) }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("Read back from probe", { probe.refreshParams() }, leading = VIcon.REFRESH)
            if (real) {
                SmallButton(
                    "Read depth table",
                    {
                        scope.launch {
                            val table = AppGraph.probes.sonostar.readDepthTable()
                            depthTable = if (table.isEmpty()) {
                                "The probe did not report any depths."
                            } else {
                                table.joinToString("   ") { "level ${it.first} = ${it.second.roundToInt()} mm" }
                            }
                        }
                    },
                    enabled = state.isConnected,
                )
            }
        }
        val table = depthTable
        if (table != null) {
            Spacer(Modifier.height(6.dp))
            Text(table, style = VelaType.Mono.copy(color = VelaColors.InkSoft))
        }
    }
    Spacer(Modifier.height(14.dp))

    DevCard("SDK screen and frame feed", subtitle = "These only matter with the real probe.") {
        SwitchRow(
            "Show the SDK's own buttons",
            settings.sdkShowButtons,
            { on -> AppGraph.settings.update { it.copy(sdkShowButtons = on) } },
            subtitle = "Measure, annotate, save image and the rest of the vendor panel, in SDK view.",
        )
        SwitchRow(
            "Show the SDK's text overlay",
            settings.sdkShowInfo,
            { on -> AppGraph.settings.update { it.copy(sdkShowInfo = on) } },
            subtitle = "Gain, depth, MI/TIS and probe ID drawn on the picture.",
        )
        ChoiceRow(
            label = "Frames used for analysis and recording",
            options = AnalysisSource.entries.map { it.label },
            selectedIndex = settings.analysisSource.ordinal,
            onSelect = { i -> AppGraph.settings.update { it.copy(analysisSource = AnalysisSource.entries[i]) } },
            hint = "Display image is what the SDK shows; raw B-mode is the picture before overlays. Automatic prefers raw.",
        )
        LabeledSlider(
            label = "Frame-rate cap",
            valueText = "${settings.maxFrameRate} per second",
            value = settings.maxFrameRate.toFloat(),
            onValueChange = { v -> AppGraph.settings.update { it.copy(maxFrameRate = v.roundToInt().coerceIn(5, 30)) } },
            valueRange = 5f..30f,
            hint = "How many frames a second the app analyses. Lower it if the tablet struggles.",
        )
        if (real) {
            val rates by AppGraph.probes.sonostar.callbackRates.collectAsState()
            Spacer(Modifier.height(6.dp))
            Text(
                String.format(Locale.US, "SDK is delivering: display %.0f fps, raw B-mode %.0f fps", rates.first, rates.second),
                style = VelaType.Mono.copy(color = VelaColors.InkSoft),
            )
        }
    }
    Spacer(Modifier.height(20.dp))
}
