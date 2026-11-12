package com.group12.vela.ui.scan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.group12.vela.core.AppGraph
import com.group12.vela.core.DevSettings
import com.group12.vela.data.ScanSessionRecord
import com.group12.vela.guidance.BreastSide
import com.group12.vela.guidance.GuidanceSnapshot
import com.group12.vela.guidance.Prompt
import com.group12.vela.guidance.RegionKind
import com.group12.vela.guidance.ScanPlan
import com.group12.vela.guidance.ScanRegion
import com.group12.vela.guidance.ScanRun
import com.group12.vela.imaging.isConnected
import com.group12.vela.ui.components.Banner
import com.group12.vela.ui.components.CircleIconButton
import com.group12.vela.ui.components.CoverageDial
import com.group12.vela.ui.components.Eyebrow
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.IconTile
import com.group12.vela.ui.components.KeepScreenOn
import com.group12.vela.ui.components.LinkButton
import com.group12.vela.ui.components.PrimaryButton
import com.group12.vela.ui.components.ProgressBar
import com.group12.vela.ui.components.ProgressRing
import com.group12.vela.ui.components.SecondaryButton
import com.group12.vela.ui.components.SegmentedToggle
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.StepBadge
import com.group12.vela.ui.components.Tag
import com.group12.vela.ui.components.Tone
import com.group12.vela.ui.components.UsImage
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.formatDuration
import com.group12.vela.ui.components.formatPercent
import com.group12.vela.ui.home.summarize
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

private enum class FlowStage { PREPARE, SCANNING, SUMMARY }

/**
 * The guided scan, full screen. Three steps:
 *
 *   PREPARE   a short checklist and the probe status
 *   SCANNING  the coverage map, the live prompt and the two meters (contact and speed)
 *   SUMMARY   what was saved
 *
 * All of the scan logic lives in [ScanRun]; this file only draws it.
 */
@Composable
fun GuidedScanFlow(
    initialSide: BreastSide,
    onExit: () -> Unit,
    onOpenScans: () -> Unit,
) {
    var side by remember { mutableStateOf(initialSide) }
    var stage by remember { mutableStateOf(FlowStage.PREPARE) }
    var run by remember { mutableStateOf<ScanRun?>(null) }
    var record by remember { mutableStateOf<ScanSessionRecord?>(null) }
    val scope = rememberCoroutineScope()

    // If this screen disappears in the middle of a scan (sign-out, for example), stop cleanly.
    // discard() does nothing for a scan that was already saved.
    DisposableEffect(Unit) {
        onDispose { run?.discard() }
    }

    when (stage) {
        FlowStage.PREPARE -> PrepareScreen(
            side = side,
            onSideChange = { side = it },
            onBegin = {
                val started = ScanRun(side)
                started.start(scope)
                run = started
                stage = FlowStage.SCANNING
            },
            onCancel = onExit,
        )
        FlowStage.SCANNING -> {
            val current = run
            if (current != null) {
                ScanningScreen(
                    run = current,
                    onSaved = {
                        record = it
                        stage = FlowStage.SUMMARY
                    },
                    onDiscarded = onExit,
                )
            }
        }
        FlowStage.SUMMARY -> {
            val saved = record
            if (saved != null) {
                SummaryScreen(
                    record = saved,
                    onDone = onExit,
                    onOpenScans = onOpenScans,
                    onScanOther = {
                        side = if (saved.side == BreastSide.LEFT) BreastSide.RIGHT else BreastSide.LEFT
                        run = null
                        record = null
                        stage = FlowStage.PREPARE
                    },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 1. Prepare
// ---------------------------------------------------------------------------------------------

@Composable
private fun PrepareScreen(
    side: BreastSide,
    onSideChange: (BreastSide) -> Unit,
    onBegin: () -> Unit,
    onCancel: () -> Unit,
) {
    val probe by AppGraph.probes.active.collectAsState()
    val state by probe.state.collectAsState()
    val settings by AppGraph.settings.settings.collectAsState()
    val summary = summarize(probe, state)
    val arm = if (side == BreastSide.LEFT) "left" else "right"

    BackHandler(onBack = onCancel)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(VIcon.CLOSE, onCancel)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Eyebrow("Guided scan")
                    Text("Before you begin", style = VelaType.Display, color = VelaColors.Ink)
                }
            }
            Spacer(Modifier.height(20.dp))

            VelaCard(Modifier.fillMaxWidth()) {
                Text("Which side are you scanning?", style = VelaType.Heading, color = VelaColors.Ink)
                Spacer(Modifier.height(12.dp))
                SegmentedToggle(
                    options = listOf(BreastSide.LEFT.label, BreastSide.RIGHT.label),
                    selectedIndex = if (side == BreastSide.LEFT) 0 else 1,
                    onSelect = { onSideChange(if (it == 0) BreastSide.LEFT else BreastSide.RIGHT) },
                )
                Spacer(Modifier.height(20.dp))
                Hairline()
                Spacer(Modifier.height(18.dp))
                ChecklistRow("1", "Apply gel", "Spread a thin, even layer of ultrasound gel over the whole breast and up toward the armpit.")
                ChecklistRow("2", "Raise your $arm arm", "Rest your $arm hand behind your head. This spreads the tissue flat against your chest.")
                ChecklistRow("3", "Hold the probe flat", "Use light, even pressure. You should not need to press hard.")
                ChecklistRow("4", "Follow the prompts", "The screen tells you where to sweep and whether to slow down or add gel. You can pause at any time.")
            }
            Spacer(Modifier.height(16.dp))

            VelaCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(VIcon.SCAN, size = 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(summary.headline, style = VelaType.BodyStrong, color = VelaColors.Ink)
                        Text(summary.detail, style = VelaType.Small, color = VelaColors.Muted)
                    }
                    Box(
                        Modifier.size(11.dp).clip(CircleShape)
                            .background(if (summary.connected) VelaColors.Success else VelaColors.Warning),
                    )
                }
            }
            if (!summary.connected) {
                Spacer(Modifier.height(12.dp))
                Banner(
                    tone = Tone.WARN,
                    icon = VIcon.WIFI,
                    title = "The probe is not connected yet",
                    body = "Switch the probe on, then join its Wi-Fi network in the tablet's Wi-Fi settings and come back here.",
                )
            }
            Spacer(Modifier.height(22.dp))
            PrimaryButton(
                text = "Begin ${side.label.lowercase()} scan",
                onClick = onBegin,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.isConnected,
                leading = VIcon.PLAY,
                height = 54.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Twelve short sweeps around the clock, then behind the nipple and from the armpit down. About 5 minutes.",
                modifier = Modifier.fillMaxWidth(),
                style = VelaType.Small,
                color = VelaColors.Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChecklistRow(number: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        StepBadge(number)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = VelaType.BodyStrong, color = VelaColors.Ink)
            Text(body, style = VelaType.Small, color = VelaColors.InkSoft)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 2. Scanning
// ---------------------------------------------------------------------------------------------

@Composable
private fun ScanningScreen(
    run: ScanRun,
    onSaved: (ScanSessionRecord) -> Unit,
    onDiscarded: () -> Unit,
) {
    val snapshot by run.snapshot.collectAsState()
    val paused by run.paused.collectAsState()
    val settings by AppGraph.settings.settings.collectAsState()
    var endDialogOpen by remember { mutableStateOf(false) }
    var pausedBeforeDialog by remember { mutableStateOf(false) }

    val regions = run.regions
    val region = regions.getOrNull(snapshot.currentIndex)
    val remaining = snapshot.done.count { !it }

    fun askToEnd() {
        pausedBeforeDialog = paused
        run.setPaused(true)
        endDialogOpen = true
    }

    KeepScreenOn()
    BackHandler { askToEnd() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        Column(Modifier.fillMaxSize()) {
            ScanTopBar(
                run = run,
                snapshot = snapshot,
                paused = paused,
                wide = wide,
                onClose = { askToEnd() },
                onTogglePause = { run.setPaused(!paused) },
                onFinish = { onSaved(run.finish()) },
            )
            Hairline()

            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth().padding(22.dp)) {
                    Column(Modifier.weight(1.05f).fillMaxHeight()) {
                        VelaCard(Modifier.weight(1f).fillMaxWidth(), padding = 14.dp) {
                            Eyebrow("${run.side.label} coverage")
                            CoverageDial(
                                side = run.side,
                                fractions = snapshot.fractions,
                                done = snapshot.done,
                                skipped = snapshot.skipped,
                                currentIndex = snapshot.currentIndex,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                animate = !paused,
                                onTapRegion = { run.goTo(it) },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        RegionStrip(regions, snapshot, onSelect = { run.goTo(it) })
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        PromptCard(snapshot.prompt, region)
                        Spacer(Modifier.height(14.dp))
                        StepCard(regions, snapshot, onSkip = { run.skipCurrent() })
                        Spacer(Modifier.height(14.dp))
                        MetersCard(snapshot, settings)
                        if (settings.showLiveImageInPatientScan) {
                            Spacer(Modifier.height(14.dp))
                            LiveImageCard()
                        }
                    }
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    PromptCard(snapshot.prompt, region)
                    Spacer(Modifier.height(12.dp))
                    VelaCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                        Eyebrow("${run.side.label} coverage")
                        CoverageDial(
                            side = run.side,
                            fractions = snapshot.fractions,
                            done = snapshot.done,
                            skipped = snapshot.skipped,
                            currentIndex = snapshot.currentIndex,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1.15f),
                            animate = !paused,
                            onTapRegion = { run.goTo(it) },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    RegionStrip(regions, snapshot, onSelect = { run.goTo(it) })
                    Spacer(Modifier.height(12.dp))
                    StepCard(regions, snapshot, onSkip = { run.skipCurrent() })
                    Spacer(Modifier.height(12.dp))
                    MetersCard(snapshot, settings)
                    if (settings.showLiveImageInPatientScan) {
                        Spacer(Modifier.height(12.dp))
                        LiveImageCard()
                    }
                    Spacer(Modifier.height(16.dp))
                    if (snapshot.allDone) {
                        PrimaryButton("Finish scan", { onSaved(run.finish()) }, Modifier.fillMaxWidth(), leading = VIcon.CHECK, height = 52.dp)
                    } else {
                        SecondaryButton("End scan early", { askToEnd() }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    if (endDialogOpen) {
        EndScanDialog(
            remaining = remaining,
            total = regions.size,
            onKeepScanning = {
                endDialogOpen = false
                if (!pausedBeforeDialog) run.setPaused(false)
            },
            onSave = {
                endDialogOpen = false
                onSaved(run.finish())
            },
            onDiscard = {
                endDialogOpen = false
                run.discard()
                onDiscarded()
            },
        )
    }
}

@Composable
private fun ScanTopBar(
    run: ScanRun,
    snapshot: GuidanceSnapshot,
    paused: Boolean,
    wide: Boolean,
    onClose: () -> Unit,
    onTogglePause: () -> Unit,
    onFinish: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(VelaColors.Sidebar).padding(horizontal = if (wide) 22.dp else 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(VIcon.CLOSE, onClose)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${run.side.label} scan", style = VelaType.Heading, color = VelaColors.Ink, maxLines = 1)
            ElapsedText(run, paused)
        }
        ProgressRing(snapshot.coverage, diameter = 46.dp, thickness = 5.dp) {
            Text(formatPercent(snapshot.coverage), style = VelaType.Tiny.copy(fontSize = 10.sp), color = VelaColors.Ink)
        }
        Spacer(Modifier.width(12.dp))
        if (!snapshot.allDone) {
            SmallButton(
                text = if (paused) "Resume" else "Pause",
                onClick = onTogglePause,
                leading = if (paused) VIcon.PLAY else VIcon.PAUSE,
            )
        }
        if (wide) {
            Spacer(Modifier.width(10.dp))
            if (snapshot.allDone) {
                PrimaryButton("Finish scan", onFinish, leading = VIcon.CHECK, height = 40.dp)
            } else {
                SmallButton("End scan", onClose)
            }
        }
    }
}

/** Kept separate so the once-a-second clock does not redraw the whole bar. */
@Composable
private fun ElapsedText(run: ScanRun, paused: Boolean) {
    val elapsed by run.elapsedMs.collectAsState()
    Text(
        (if (paused) "Paused at " else "Scanning for ") + formatDuration(elapsed),
        style = VelaType.Small,
        color = VelaColors.Muted,
    )
}

private fun toneOf(prompt: Prompt): Tone = when (prompt) {
    Prompt.GOOD, Prompt.COMPLETE -> Tone.GOOD
    Prompt.PAUSED, Prompt.WAITING -> Tone.INFO
    else -> Tone.WARN
}

private fun iconOf(prompt: Prompt): VIcon = when (prompt) {
    Prompt.GOOD, Prompt.COMPLETE -> VIcon.CHECK
    Prompt.PAUSED -> VIcon.PAUSE
    Prompt.WAITING -> VIcon.WIFI
    Prompt.PLACE_PROBE -> VIcon.DROP
    Prompt.KEEP_MOVING -> VIcon.CHEVRON_RIGHT
    Prompt.SLOW_DOWN, Prompt.KEEP_FLAT -> VIcon.ALERT
}

/** The sentence under the prompt, adjusted to the kind of region being scanned. */
private fun detailOf(prompt: Prompt, region: ScanRegion?): String {
    if (region == null) return prompt.detail
    return when (prompt) {
        Prompt.KEEP_MOVING -> when (region.kind) {
            RegionKind.RADIAL -> "Glide slowly along the ${region.title} line toward the nipple."
            RegionKind.AXILLARY_TAIL -> "Glide slowly from the armpit down toward the breast."
            RegionKind.RETROAREOLAR -> prompt.detail
        }
        Prompt.GOOD -> when (region.kind) {
            RegionKind.RETROAREOLAR -> "Keep the probe tilted and rock it gently."
            else -> prompt.detail
        }
        else -> prompt.detail
    }
}

/** The one thing the patient should read: large, colour-coded, always in the same place. */
@Composable
private fun PromptCard(prompt: Prompt, region: ScanRegion?) {
    val tone = toneOf(prompt)
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tone.background)
            .border(1.5.dp, tone.border, shape)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(iconOf(prompt), size = 58.dp, background = tone.accent, tint = Color.White)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(prompt.headline, style = VelaType.Display.copy(fontSize = 27.sp, lineHeight = 32.sp), color = VelaColors.Ink)
            Spacer(Modifier.height(3.dp))
            Text(detailOf(prompt, region), style = VelaType.Body.copy(fontSize = 15.sp), color = VelaColors.InkSoft)
        }
    }
}

@Composable
private fun StepCard(regions: List<ScanRegion>, snapshot: GuidanceSnapshot, onSkip: () -> Unit) {
    val index = snapshot.currentIndex
    val region = regions.getOrNull(index)
    VelaCard(Modifier.fillMaxWidth()) {
        if (region == null) {
            Eyebrow("All ${regions.size} areas covered", color = VelaColors.Success)
            Spacer(Modifier.height(8.dp))
            Text("You have covered the whole breast", style = VelaType.Title, color = VelaColors.Ink)
            Spacer(Modifier.height(6.dp))
            Text(
                "Tap Finish scan to save it. Wipe off the gel and clean the probe when you are done.",
                style = VelaType.Body,
                color = VelaColors.InkSoft,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Area ${index + 1} of ${regions.size}", Modifier.weight(1f), color = VelaColors.TerracottaDark)
                if (snapshot.skipped.any { it }) Tag("${snapshot.skipped.count { it }} to revisit", Tone.WARN)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(region.title, style = VelaType.Title, color = VelaColors.Ink)
                Spacer(Modifier.width(10.dp))
                Tag(region.place, Tone.INFO)
            }
            Spacer(Modifier.height(8.dp))
            Text(region.instruction, style = VelaType.Body, color = VelaColors.InkSoft)
            Spacer(Modifier.height(14.dp))
            ProgressBar(snapshot.fractions.getOrElse(index) { 0f }, height = 8.dp)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(VelaColors.Sage50).padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                VelaIcon(VIcon.PULSE, size = 18.dp, tint = VelaColors.Teal700)
                Spacer(Modifier.width(10.dp))
                Text(region.tip, style = VelaType.Small, color = VelaColors.InkSoft, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Cannot reach this area right now?",
                    style = VelaType.Small,
                    color = VelaColors.Muted,
                    modifier = Modifier.weight(1f),
                )
                SmallButton("Skip for now", onSkip)
            }
        }
    }
}

/** Short name of a region for the strip under the map. */
private fun shortName(region: ScanRegion): String = when (region.kind) {
    RegionKind.RADIAL -> region.clockHour.toString()
    RegionKind.RETROAREOLAR -> "Nipple"
    RegionKind.AXILLARY_TAIL -> "Armpit"
}

/** One small button per area: tap to jump to it, tick when it is done. */
@Composable
private fun RegionStrip(regions: List<ScanRegion>, snapshot: GuidanceSnapshot, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        regions.forEachIndexed { i, region ->
            val done = snapshot.done.getOrElse(i) { false }
            val current = i == snapshot.currentIndex
            val skipped = snapshot.skipped.getOrElse(i) { false }
            val shape = RoundedCornerShape(9.dp)
            val background = when {
                done -> VelaColors.Sage500
                current -> VelaColors.TerracottaSoft
                skipped -> Color(0xFFF3E7D2)
                else -> VelaColors.Surface
            }
            val borderColor = when {
                done -> VelaColors.Sage500
                current -> VelaColors.Terracotta
                else -> VelaColors.Border
            }
            Row(
                Modifier
                    .height(36.dp)
                    .clip(shape)
                    .background(background)
                    .border(1.dp, borderColor, shape)
                    .clickable(enabled = !done) { onSelect(i) }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (done) {
                    VelaIcon(VIcon.CHECK, size = 12.dp, tint = Color.White, weight = 2.4f)
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    shortName(region),
                    style = VelaType.SmallStrong,
                    color = if (done) Color.White else VelaColors.Ink,
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Meters: skin contact and sweep speed (and probe tilt when an IMU is running)
// ---------------------------------------------------------------------------------------------

@Composable
private fun MetersCard(snapshot: GuidanceSnapshot, settings: DevSettings) {
    val imu by AppGraph.imu.sample.collectAsState()
    VelaCard(Modifier.fillMaxWidth()) {
        val contactOk = snapshot.contact >= settings.contactGood
        Meter(
            label = "Skin contact",
            status = if (contactOk) "Good" else "Too little - add gel or press a little more",
            ok = contactOk,
            position = snapshot.contact.toFloat(),
            goodFrom = settings.contactGood,
            goodTo = 1f,
        )
        Spacer(Modifier.height(16.dp))

        val top = settings.motionFast * 1.6f
        val motion = snapshot.motion
        val speedStatus = when {
            motion < 0 -> "Waiting"
            motion > settings.motionFast -> "Too fast"
            motion < settings.motionStill -> "Not moving"
            else -> "Good pace"
        }
        Meter(
            label = "Sweep speed",
            status = speedStatus,
            ok = motion >= settings.motionStill && motion <= settings.motionFast,
            position = if (motion < 0) null else (motion / top).toFloat(),
            goodFrom = settings.motionStill / top,
            goodTo = settings.motionFast / top,
        )

        val orientation = imu?.orientation
        if (orientation != null) {
            val tilt = orientation.tiltDeg()
            Spacer(Modifier.height(16.dp))
            Meter(
                label = "Probe tilt",
                status = "${tilt.toInt()} degrees",
                ok = tilt <= settings.tiltMaxDeg,
                position = (tilt / 90.0).toFloat(),
                goodFrom = 0f,
                goodTo = settings.tiltMaxDeg / 90f,
            )
        }
    }
}

/**
 * A horizontal gauge. The band between [goodFrom] and [goodTo] (both 0..1) is the target zone;
 * the dot shows the current value and turns terracotta when it leaves the zone.
 */
@Composable
private fun Meter(
    label: String,
    status: String,
    ok: Boolean,
    position: Float?,
    goodFrom: Float,
    goodTo: Float,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = VelaType.BodyStrong, color = VelaColors.Ink, modifier = Modifier.weight(1f))
            Text(status, style = VelaType.Small, color = if (ok) VelaColors.Success else VelaColors.TerracottaDark)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val barHeight = size.height * 0.5f
            val top = (size.height - barHeight) / 2f
            val round = CornerRadius(barHeight / 2f, barHeight / 2f)
            val from = goodFrom.coerceIn(0f, 1f) * size.width
            val to = goodTo.coerceIn(0f, 1f) * size.width
            drawRoundRect(VelaColors.TerracottaSoft, Offset(0f, top), Size(size.width, barHeight), round)
            if (to > from) {
                // Square off the zone where it does not touch an end of the bar.
                val zoneCorner = if (from <= 0f || to >= size.width) round else CornerRadius.Zero
                drawRoundRect(Color(0xFFC3DFD1), Offset(from, top), Size(to - from, barHeight), zoneCorner)
            }
            if (position != null) {
                val x = position.coerceIn(0f, 1f) * size.width
                val r = size.height * 0.5f
                val cx = x.coerceIn(r, size.width - r)
                drawCircle(Color.White, r, Offset(cx, size.height / 2f))
                drawCircle(if (ok) VelaColors.Success else VelaColors.Terracotta, r * 0.74f, Offset(cx, size.height / 2f))
                drawCircle(Color(0x22000000), r, Offset(cx, size.height / 2f), style = Stroke(1f))
            }
        }
    }
}

/** Only shown when Developer options > Guidance > "Show live image in patient scan" is on. */
@Composable
private fun LiveImageCard() {
    val probe by AppGraph.probes.active.collectAsState()
    val frame by probe.frame.collectAsState()
    VelaCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("Live image", Modifier.weight(1f))
            Tag("Developer setting", Tone.WARN)
        }
        Spacer(Modifier.height(8.dp))
        UsImage(frame, Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(10.dp)), showRuler = true)
    }
}

@Composable
private fun EndScanDialog(
    remaining: Int,
    total: Int,
    onKeepScanning: () -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
) {
    // Tapping outside or pressing Back is the safe choice: keep scanning.
    Dialog(onDismissRequest = onKeepScanning) {
        VelaCard(Modifier.widthIn(max = 460.dp), padding = 24.dp) {
            if (remaining > 0) {
                Text("Some areas are not covered yet", style = VelaType.Title, color = VelaColors.Ink)
                Spacer(Modifier.height(10.dp))
                Text(
                    "$remaining of $total areas still need scanning. If you stop now the scan is saved as incomplete " +
                        "and flagged that way for your care team.",
                    style = VelaType.Body,
                    color = VelaColors.InkSoft,
                )
            } else {
                Text("Finish this scan?", style = VelaType.Title, color = VelaColors.Ink)
                Spacer(Modifier.height(10.dp))
                Text("Every area is covered. Saving ends the scan.", style = VelaType.Body, color = VelaColors.InkSoft)
            }
            Spacer(Modifier.height(22.dp))
            if (remaining > 0) {
                PrimaryButton("Keep scanning", onKeepScanning, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Save as incomplete", onSave, Modifier.fillMaxWidth())
            } else {
                PrimaryButton("Save scan", onSave, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Keep scanning", onKeepScanning, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(6.dp))
            LinkButton("Discard this scan", onDiscard, Modifier.align(Alignment.CenterHorizontally), color = VelaColors.Danger)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 3. Summary
// ---------------------------------------------------------------------------------------------

@Composable
private fun SummaryScreen(
    record: ScanSessionRecord,
    onDone: () -> Unit,
    onOpenScans: () -> Unit,
    onScanOther: () -> Unit,
) {
    val settings by AppGraph.settings.settings.collectAsState()
    val covered = record.regions.count { it.done }
    val other = if (record.side == BreastSide.LEFT) BreastSide.RIGHT else BreastSide.LEFT

    BackHandler(onBack = onDone)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VelaCard(Modifier.widthIn(max = 560.dp).fillMaxWidth(), padding = 30.dp, corner = 24.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ProgressRing(
                    record.coverage,
                    diameter = 132.dp,
                    thickness = 11.dp,
                    color = if (record.complete) VelaColors.Sage500 else VelaColors.Terracotta,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatPercent(record.coverage), style = VelaType.Display, color = VelaColors.Ink)
                        Text("coverage", style = VelaType.Tiny, color = VelaColors.Muted)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Tag(if (record.complete) "Complete" else "Incomplete", if (record.complete) Tone.GOOD else Tone.WARN)
                Spacer(Modifier.height(10.dp))
                Text(
                    if (record.complete) "${record.side.label} scan saved" else "${record.side.label} scan saved as incomplete",
                    style = VelaType.Title,
                    color = VelaColors.Ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (record.complete) {
                        "All $covered areas were covered in ${formatDuration(record.durationMs)}. Wipe off the gel and clean the probe."
                    } else {
                        "$covered of ${record.regions.size} areas were covered in ${formatDuration(record.durationMs)}. " +
                            "You can scan this side again at any time to cover the rest."
                    },
                    style = VelaType.Body,
                    color = VelaColors.InkSoft,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Prototype: the scan is stored on this tablet. Sending it to a care team is not connected yet.",
                    style = VelaType.Tiny,
                    color = VelaColors.Muted,
                    textAlign = TextAlign.Center,
                )
                if (settings.devUnlocked && record.recordingName != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Developer: ${record.framesSaved} frames recorded in recordings/${record.recordingName}",
                        style = VelaType.Tiny,
                        color = VelaColors.TerracottaDark,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton("View my scans", onOpenScans, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            SecondaryButton("Scan the ${other.label.lowercase()} now", onScanOther, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            LinkButton("Back to overview", onDone, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}
