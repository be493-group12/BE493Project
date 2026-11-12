package com.group12.vela.ui.home

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.group12.vela.core.AppGraph
import com.group12.vela.data.ScanSessionRecord
import com.group12.vela.guidance.BreastSide
import com.group12.vela.imaging.ProbeKind
import com.group12.vela.imaging.ProbeState
import com.group12.vela.imaging.UltrasoundProbe
import com.group12.vela.imaging.isConnected
import com.group12.vela.ui.Screen
import com.group12.vela.ui.components.Avatar
import com.group12.vela.ui.components.Banner
import com.group12.vela.ui.components.CircleIconButton
import com.group12.vela.ui.components.Eyebrow
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.IconTile
import com.group12.vela.ui.components.Pill
import com.group12.vela.ui.components.ProgressBar
import com.group12.vela.ui.components.ScreenScaffold
import com.group12.vela.ui.components.StatBlock
import com.group12.vela.ui.components.StatusDot
import com.group12.vela.ui.components.Tag
import com.group12.vela.ui.components.Tone
import com.group12.vela.ui.components.VDivider
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.drawFaintGrid
import com.group12.vela.ui.components.drawProbe
import com.group12.vela.ui.components.initialsOf
import com.group12.vela.ui.theme.DmSans
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Which breast the home screen offers to scan next: the left one first, then the right one
 * after a complete left scan, and so on. An incomplete scan is offered again.
 */
fun suggestedSide(sessions: List<ScanSessionRecord>): BreastSide {
    val last = sessions.firstOrNull() ?: return BreastSide.LEFT
    if (!last.complete) return last.side
    return if (last.side == BreastSide.LEFT) BreastSide.RIGHT else BreastSide.LEFT
}

/** Short status of the probe for pills and cards. */
class ProbeSummary(val connected: Boolean, val simulated: Boolean, val headline: String, val detail: String)

fun summarize(probe: UltrasoundProbe, state: ProbeState): ProbeSummary {
    val simulated = probe.kind == ProbeKind.SIMULATED
    return when (state) {
        is ProbeState.Unavailable -> ProbeSummary(false, simulated, "Probe unavailable", state.reason)
        is ProbeState.Disconnected -> ProbeSummary(false, simulated, "Probe not connected", "Switch the probe on and join its Wi-Fi network")
        is ProbeState.Connected ->
            if (simulated) {
                ProbeSummary(true, true, "Practice probe ready", "Ready to scan")
            } else if (state.live) {
                ProbeSummary(true, false, "Probe connected & ready", "Ready to scan")
            } else {
                ProbeSummary(true, false, "Probe connected (frozen)", "Ready to scan")
            }
    }
}

@Composable
fun OverviewScreen(
    userName: String,
    onStartScan: (BreastSide) -> Unit,
    onNavigate: (Screen) -> Unit,
) {
    val probe by AppGraph.probes.active.collectAsState()
    val state by probe.state.collectAsState()
    val sessions by AppGraph.sessions.sessions.collectAsState()
    val summary = summarize(probe, state)
    val side = suggestedSide(sessions)
    // Coverage shown in the ring: the most recent scan of the suggested side.
    val lastOfSide = sessions.firstOrNull { it.side == side }
    val coverage = lastOfSide?.coverage ?: 0f

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        Column(Modifier.fillMaxSize()) {
            if (wide) TopBar(summary, userName, onNavigate)
            ScreenScaffold(Modifier.weight(1f)) { _ ->
                HeroCard(side, coverage, lastOfSide != null, summary, wide, onStart = { onStartScan(side) })
                Spacer(Modifier.height(20.dp))
                DeviceCard(probe, summary, wide)
                if (summary.simulated) {
                    Spacer(Modifier.height(16.dp))
                    Banner(
                        tone = Tone.INFO,
                        icon = VIcon.CODE,
                        title = "Practice mode",
                        body = "The app is using a simulated probe, so every screen can be tried without hardware. " +
                            "The real probe takes over once its SDK library is added to the project.",
                    )
                }
                val last = sessions.firstOrNull()
                if (last != null) {
                    Spacer(Modifier.height(16.dp))
                    LastScanCard(last, onOpen = { onNavigate(Screen.MY_SCANS) })
                }
            }
        }
    }
}

@Composable
private fun TopBar(summary: ProbeSummary, userName: String, onNavigate: (Screen) -> Unit) {
    Column(Modifier.fillMaxWidth().background(VelaColors.Sidebar)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Pill(
                text = if (summary.connected) "All systems operational" else summary.headline,
                dot = if (summary.connected) VelaColors.Success else VelaColors.Warning,
            )
            Spacer(Modifier.weight(1f))
            CircleIconButton(VIcon.BELL, onClick = { onNavigate(Screen.CARE_TEAM) }, dot = true)
            Spacer(Modifier.width(14.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onNavigate(Screen.MY_INFO) }
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(initialsOf(userName), size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Text(userName, style = VelaType.Body, color = VelaColors.Ink, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                VelaIcon(VIcon.CHEVRON_RIGHT, size = 16.dp, tint = VelaColors.InkSoft)
            }
        }
        Hairline()
    }
}

// ---------------------------------------------------------------------------------------------
// Hero card
// ---------------------------------------------------------------------------------------------

@Composable
private fun HeroCard(
    side: BreastSide,
    coverage: Float,
    hasPreviousScan: Boolean,
    summary: ProbeSummary,
    wide: Boolean,
    onStart: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(VelaColors.Teal800, VelaColors.Teal900))),
    ) {
        if (wide) {
            Row(Modifier.fillMaxWidth().padding(start = 44.dp, top = 40.dp, bottom = 40.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroText(side, onStart, Modifier.weight(1.2f))
                Spacer(Modifier.width(16.dp))
                HeroArt(coverage, hasPreviousScan, summary, Modifier.weight(1f).height(320.dp))
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                HeroText(side, onStart, Modifier.fillMaxWidth())
                Spacer(Modifier.height(18.dp))
                HeroArt(coverage, hasPreviousScan, summary, Modifier.fillMaxWidth().height(250.dp))
            }
        }
    }
}

@Composable
private fun HeroText(side: BreastSide, onStart: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VelaIcon(VIcon.PULSE, size = 16.dp, tint = Color(0xFFB9CEC8))
            Spacer(Modifier.width(10.dp))
            Eyebrow("Today's scan", color = Color(0xFFB9CEC8))
        }
        Spacer(Modifier.height(20.dp))
        Text("${side.label} follow-up", style = VelaType.Display.copy(fontSize = 32.sp, lineHeight = 38.sp), color = Color.White)
        Spacer(Modifier.height(14.dp))
        Text(
            "Complete a 5-minute guided scan from the comfort of home. Your care team will review it as soon as you finish.",
            style = VelaType.Body.copy(fontSize = 15.sp, lineHeight = 23.sp),
            color = Color(0xFFD3E0DC),
        )
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            VelaIcon(VIcon.CLOCK, size = 17.dp, tint = Color(0xFFD3E0DC))
            Spacer(Modifier.width(8.dp))
            Text("About 5 minutes", style = VelaType.Small, color = Color(0xFFD3E0DC))
            Spacer(Modifier.width(22.dp))
            VelaIcon(VIcon.PERSON, size = 17.dp, tint = Color(0xFFD3E0DC))
            Spacer(Modifier.width(8.dp))
            Text("Reviewed by Dr. Chen", style = VelaType.Small, color = Color(0xFFD3E0DC))
        }
        Spacer(Modifier.height(26.dp))
        StartScanButton(onStart)
    }
}

@Composable
private fun StartScanButton(onClick: () -> Unit) {
    Row(
        Modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(VelaColors.Terracotta)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(9.dp)).background(Color(0x33FFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            VelaIcon(VIcon.PLAY, size = 18.dp, tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Text("Start guided scan", style = VelaType.Button.copy(fontSize = 15.sp), color = Color.White)
        Spacer(Modifier.width(20.dp))
        VelaIcon(VIcon.CHEVRON_RIGHT, size = 18.dp, tint = Color.White)
    }
}

/** The rings with the coverage figure and the probe, as in the Figma hero. */
@Composable
private fun HeroArt(coverage: Float, hasPreviousScan: Boolean, summary: ProbeSummary, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val percent = (coverage * 100).roundToInt()
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawFaintGrid(step = 26.dp.toPx(), color = Color(0x0DFFFFFF))
            val c = Offset(size.width * 0.42f, size.height * 0.47f)
            val r = min(size.width * 0.37f, size.height * 0.44f)

            // glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x558FD4BC), Color(0x008FD4BC)),
                    center = c,
                    radius = r * 1.55f,
                ),
                radius = r * 1.55f,
                center = c,
            )
            // outer ring
            drawCircle(Color(0x59FFFFFF), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
            // coverage ring: dark track, mint progress
            val ringR = r * 0.74f
            val ringStroke = r * 0.045f
            drawCircle(Color(0xFF0C1C1C), radius = ringR, center = c, style = Stroke(ringStroke))
            if (coverage > 0f) {
                drawArc(
                    color = VelaColors.Mint,
                    startAngle = -90f,
                    sweepAngle = 360f * coverage.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(c.x - ringR, c.y - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(ringStroke, cap = StrokeCap.Round),
                )
            }
            // centre disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF4F8279), Color(0xFF34605B)),
                    center = c,
                    radius = r * 0.43f,
                ),
                radius = r * 0.43f,
                center = c,
            )
            drawCircle(Color(0x40FFFFFF), radius = r * 0.43f, center = c, style = Stroke(1.dp.toPx()))

            val number = measurer.measure(
                if (hasPreviousScan) "$percent%" else "0%",
                TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Medium, fontSize = 24.sp, color = Color.White),
            )
            drawText(number, topLeft = Offset(c.x - number.size.width / 2f, c.y - number.size.height * 0.72f))
            val caption = measurer.measure(
                "coverage",
                TextStyle(fontFamily = DmSans, fontSize = 11.sp, color = Color(0xFFC4D8D2), letterSpacing = 0.6.sp),
            )
            drawText(caption, topLeft = Offset(c.x - caption.size.width / 2f, c.y + number.size.height * 0.22f))

            // the probe, leaning on the ring like in the design
            drawProbe(
                tip = Offset(c.x + r * 0.86f, c.y + r * 0.74f),
                length = r * 1.8f,
                angleDeg = 17f,
            )
        }
        Pill(
            text = summary.headline,
            modifier = Modifier.align(Alignment.BottomCenter),
            dot = if (summary.connected) VelaColors.Mint else VelaColors.Warning,
            background = Color(0xFF17302F),
            border = Color(0x33FFFFFF),
            textColor = Color(0xFFD6E5E0),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Cards under the hero
// ---------------------------------------------------------------------------------------------

/** "Excellent / Good / Weak" from how many frames per second are arriving, refreshed each second. */
@Composable
private fun rememberSignalLabel(probe: UltrasoundProbe): String {
    var label by remember(probe) { mutableStateOf(probe.info.value.signal ?: "-") }
    LaunchedEffect(probe) {
        while (true) {
            val fixed = probe.info.value.signal
            val live = AppGraph.probes.metrics.value
            val ageMs = if (live == null) Long.MAX_VALUE else (SystemClock.elapsedRealtimeNanos() - live.frameTimeNanos) / 1_000_000L
            val fps = live?.fps ?: 0f
            label = when {
                fixed != null -> fixed
                !probe.state.value.isConnected -> "-"
                ageMs > 2000L -> "No image"
                fps >= 12f -> "Excellent"
                fps >= 6f -> "Good"
                else -> "Weak"
            }
            delay(1000)
        }
    }
    return label
}

@Composable
private fun DeviceCard(probe: UltrasoundProbe, summary: ProbeSummary, wide: Boolean) {
    val info by probe.info.collectAsState()
    val signal = rememberSignalLabel(probe)
    val battery = info.batteryPercent
    VelaCard(Modifier.fillMaxWidth(), padding = 20.dp) {
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(VIcon.SCAN, size = 46.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(info.name, style = VelaType.BodyStrong, color = VelaColors.Ink, maxLines = 1)
                    Text(summary.detail, style = VelaType.Small, color = VelaColors.Muted, maxLines = 2)
                }
                VDivider(36.dp)
                Spacer(Modifier.width(22.dp))
                DeviceStats(summary, battery, signal)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(VIcon.SCAN, size = 46.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(info.name, style = VelaType.BodyStrong, color = VelaColors.Ink)
                    Text(summary.detail, style = VelaType.Small, color = VelaColors.Muted)
                }
            }
            Spacer(Modifier.height(14.dp))
            Hairline()
            Spacer(Modifier.height(14.dp))
            DeviceStats(summary, battery, signal)
        }
    }
}

@Composable
private fun DeviceStats(summary: ProbeSummary, battery: Int?, signal: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatBlock(
            label = "Connection",
            value = if (summary.connected) "Connected" else "Not connected",
            leading = { StatusDot(if (summary.connected) VelaColors.Success else VelaColors.Warning) },
        )
        Spacer(Modifier.width(22.dp))
        VDivider(36.dp)
        Spacer(Modifier.width(22.dp))
        StatBlock(
            label = "Battery",
            value = if (battery != null) "$battery%" else "Not reported",
            leading = { VelaIcon(VIcon.BATTERY, size = 20.dp, tint = VelaColors.InkSoft) },
        )
        Spacer(Modifier.width(22.dp))
        VDivider(36.dp)
        Spacer(Modifier.width(22.dp))
        StatBlock(
            label = "Signal",
            value = signal,
            leading = { VelaIcon(VIcon.WIFI, size = 20.dp, tint = VelaColors.InkSoft) },
        )
    }
}

@Composable
private fun LastScanCard(last: ScanSessionRecord, onOpen: () -> Unit) {
    val date = remember(last.startedAtMs) {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(last.startedAtMs))
    }
    VelaCard(Modifier.fillMaxWidth().clickable(onClick = onOpen), padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(VIcon.CLOCK, size = 46.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Last scan: ${last.side.label.lowercase()}", style = VelaType.BodyStrong, color = VelaColors.Ink)
                    Spacer(Modifier.width(10.dp))
                    Tag(if (last.complete) "Complete" else "Incomplete", if (last.complete) Tone.GOOD else Tone.WARN)
                }
                Text(date, style = VelaType.Small, color = VelaColors.Muted)
                Spacer(Modifier.height(10.dp))
                ProgressBar(last.coverage)
            }
            Spacer(Modifier.width(18.dp))
            Text("${(last.coverage * 100).roundToInt()}%", style = VelaType.Heading, color = VelaColors.Teal700)
            Spacer(Modifier.width(10.dp))
            VelaIcon(VIcon.CHEVRON_RIGHT, size = 18.dp, tint = VelaColors.Muted)
        }
    }
}
