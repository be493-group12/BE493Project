package com.group12.vela.ui.dev

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.core.RecordFormat
import com.group12.vela.imaging.ProbeKind
import com.group12.vela.imaging.SimContact
import com.group12.vela.imaging.SimMotion
import com.group12.vela.ui.components.ConfirmDialog
import com.group12.vela.ui.components.LabeledSlider
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.SwitchRow
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The thresholds that turn the analysis numbers into the prompts a patient sees, the options
 * for the guided scan, and the controls for the simulated probe.
 */
@Composable
internal fun GuidanceTab() {
    val settings by AppGraph.settings.settings.collectAsState()
    val probe by AppGraph.probes.active.collectAsState()
    val store = AppGraph.settings
    var confirmReset by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        DevCard("Prompt thresholds", subtitle = "Changes apply to the next frame, including a scan that is already running.") {
            LabeledSlider(
                label = "Good contact at or above",
                valueText = f2(settings.contactGood),
                value = settings.contactGood,
                onValueChange = { v -> store.update { it.copy(contactGood = v) } },
                valueRange = 0.05f..0.95f,
                hint = "Below this the patient is told to place the probe on the skin, and time does not count.",
            )
            LabeledSlider(
                label = "\"Keep moving\" below motion",
                valueText = f1(settings.motionStill),
                value = settings.motionStill,
                onValueChange = { v -> store.update { it.copy(motionStill = v.coerceAtMost(it.motionFast - 0.5f)) } },
                valueRange = 0f..10f,
            )
            LabeledSlider(
                label = "\"Slow down\" above motion",
                valueText = f1(settings.motionFast),
                value = settings.motionFast,
                onValueChange = { v -> store.update { it.copy(motionFast = v.coerceAtLeast(it.motionStill + 0.5f)) } },
                valueRange = 2f..40f,
            )
            LabeledSlider(
                label = "\"Keep the probe flat\" above tilt",
                valueText = "${settings.tiltMaxDeg.roundToInt()} degrees",
                value = settings.tiltMaxDeg,
                onValueChange = { v -> store.update { it.copy(tiltMaxDeg = v) } },
                valueRange = 5f..80f,
                hint = "Only used while an IMU source is on (IMU tab).",
            )
            LabeledSlider(
                label = "Scan speed",
                valueText = "${f1(settings.timeScale)}x",
                value = settings.timeScale,
                onValueChange = { v -> store.update { it.copy(timeScale = v) } },
                valueRange = 0.5f..8f,
                hint = "Above 1x each region fills faster. Handy for demos; leave at 1x for real testing.",
            )
        }
        Spacer(Modifier.height(14.dp))

        DevCard("Guided scan options") {
            SwitchRow(
                "Show the live image during a patient scan",
                settings.showLiveImageInPatientScan,
                { on -> store.update { it.copy(showLiveImageInPatientScan = on) } },
                subtitle = "Off by design: at home the patient sees guidance only. Turn on for bench testing.",
            )
            SwitchRow(
                "Record frames during a scan",
                settings.recordDuringScan,
                { on -> store.update { it.copy(recordDuringScan = on) } },
                subtitle = "Each scan saves its frames and a frames.csv for the clinician side.",
            )
            ChoiceRow(
                label = "Recording format",
                options = RecordFormat.entries.map { it.label },
                selectedIndex = settings.recordFormat.ordinal,
                onSelect = { i -> store.update { it.copy(recordFormat = RecordFormat.entries[i]) } },
                hint = "JPEG is small. PNG is exact, which matters if the frames will train or test an algorithm.",
            )
            LabeledSlider(
                label = "Recording rate",
                valueText = "${settings.recordFps} frames a second",
                value = settings.recordFps.toFloat(),
                onValueChange = { v -> store.update { it.copy(recordFps = v.roundToInt().coerceIn(1, 20)) } },
                valueRange = 1f..20f,
            )
            SwitchRow(
                "Pick the breast preset automatically",
                settings.autoExamPreset,
                { on -> store.update { it.copy(autoExamPreset = on) } },
                subtitle = "When the probe connects, select the SDK's breast / small-parts examination if it has one.",
            )
            SwitchRow(
                "Set depth from the patient's measurements",
                settings.autoDepthFromProfile,
                { on -> store.update { it.copy(autoDepthFromProfile = on) } },
                subtitle = "Uses the bra size on My information to choose a starting depth. Experimental.",
            )
        }
        Spacer(Modifier.height(14.dp))

        DevCard("Demo mode", subtitle = "For presentations and emulator testing without hardware.") {
            SwitchRow(
                "Allow simulated probe and IMU",
                settings.demoMode,
                { on -> store.update { it.copy(demoMode = on) } },
                subtitle = "Off: the app only shows data from the real probe and sensor, and a scan cannot start without the probe. On: a clearly labelled simulated probe is used when the SDK is missing.",
            )
        }
        Spacer(Modifier.height(14.dp))

        if (settings.demoMode) DevCard(
            "Simulated probe",
            subtitle = if (probe.kind == ProbeKind.SIMULATED) "In use now. Choose what the pretend patient is doing." else "Not in use: the real probe is selected.",
        ) {
            ChoiceRow(
                label = "Contact",
                options = SimContact.entries.map { it.label },
                selectedIndex = settings.simContact.ordinal,
                onSelect = { i -> store.update { it.copy(simContact = SimContact.entries[i]) } },
            )
            ChoiceRow(
                label = "Movement",
                options = SimMotion.entries.map { it.label },
                selectedIndex = settings.simMotion.ordinal,
                onSelect = { i -> store.update { it.copy(simMotion = SimMotion.entries[i]) } },
            )
            Text(
                "Try \"In air\" to see the place-the-probe prompt, \"Fast\" for slow-down, and \"Still\" for keep-moving.",
                style = VelaType.Tiny,
                color = VelaColors.Muted,
            )
        }
        Spacer(Modifier.height(14.dp))

        SmallButton("Reset all developer settings", { confirmReset = true }, color = VelaColors.Danger)
        Spacer(Modifier.height(20.dp))
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Reset developer settings?",
            body = "Every threshold and option on these pages goes back to its default. Scans, recordings and the patient's information are not touched.",
            confirmText = "Reset",
            onConfirm = {
                store.resetToDefaults()
                confirmReset = false
            },
            dismissText = "Cancel",
            onDismiss = { confirmReset = false },
        )
    }
}

private fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)

private fun f2(v: Float): String = String.format(Locale.US, "%.2f", v)
