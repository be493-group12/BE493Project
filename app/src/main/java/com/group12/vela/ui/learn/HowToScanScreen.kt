package com.group12.vela.ui.learn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.group12.vela.core.AppGraph
import com.group12.vela.guidance.BreastSide
import com.group12.vela.guidance.ScanPlan
import com.group12.vela.ui.Screen
import com.group12.vela.ui.components.Eyebrow
import com.group12.vela.ui.components.IconTile
import com.group12.vela.ui.components.LinkButton
import com.group12.vela.ui.components.PageHeader
import com.group12.vela.ui.components.PrimaryButton
import com.group12.vela.ui.components.ScreenScaffold
import com.group12.vela.ui.components.SecondaryButton
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.drawProbe
import com.group12.vela.ui.components.rememberLoop
import com.group12.vela.ui.home.suggestedSide
import com.group12.vela.ui.theme.DmSans
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** One page of the tutorial. */
private class LearnStep(
    /** Name and one-line summary in the list on the left. */
    val name: String,
    val summary: String,
    /** Heading and explanation on the right. */
    val title: String,
    val body: String,
    val tip: String,
    /** Line in the bubble at the top of the picture. */
    val caption: String,
    /** The card at the bottom of the picture: small label and value. */
    val cardLabel: String,
    val cardValue: String,
)

/**
 * The words on step 3 are the team's Figma copy. The other four steps follow the scanning
 * technique in the Oct 28 deck (radial sweeps, arm raised, angled probe behind the nipple,
 * armpit pass) and are easy to reword here.
 */
private val STEPS = listOf(
    LearnStep(
        name = "Get ready",
        summary = "Prepare your skin and probe",
        title = "Get your skin and the probe ready",
        body = "Find a comfortable, well-lit spot where you can lean back a little. Undress from the waist up, check that the " +
            "probe is charged and connected, then spread a thin, even layer of ultrasound gel over the whole breast and up " +
            "toward the armpit.",
        tip = "Gel is what lets the probe see. If the app asks you to place the probe while it is already on your skin, add more gel.",
        caption = "Spread gel over the whole breast",
        cardLabel = "Probe",
        cardValue = "Charged and connected",
    ),
    LearnStep(
        name = "Starting position",
        summary = "Always begin at 12 o'clock",
        title = "Always begin at 12 o'clock",
        body = "Picture a clock face on your breast with the nipple at its centre and 12 pointing up toward your collarbone. " +
            "Raise the arm on the side you are scanning and rest that hand behind your head. Place the probe flat on the outer " +
            "edge of the breast at 12 o'clock.",
        tip = "Raising your arm spreads the tissue flat against your chest, which makes every sweep easier and clearer.",
        caption = "Rest the probe at 12 o'clock, on the outer edge",
        cardLabel = "Probe angle",
        cardValue = "Keep flat",
    ),
    LearnStep(
        name = "Scan pattern",
        summary = "Sweep inward like the hands of a clock",
        title = "Sweep inward like the hands of a clock",
        body = "Beginning at 12 o'clock, sweep in a straight line from the outer edge toward the nipple. Return to the outer " +
            "edge at the next clock position and continue clockwise until the full breast is covered.",
        tip = "Keep each pass slow and straight, and slightly overlap neighboring sweeps as you move around the clock.",
        caption = "Follow the moving probe from the edge to the nipple",
        cardLabel = "Probe angle",
        cardValue = "Keep flat",
    ),
    LearnStep(
        name = "Probe angle",
        summary = "Angle toward the target area",
        title = "Angle the probe to see behind the nipple",
        body = "For the sweeps, keep the probe flat with light, even pressure. The area straight behind the nipple is the one " +
            "exception: the nipple casts a shadow, so rest the probe right beside it and tilt it to point underneath, then " +
            "rock it slowly from side to side.",
        tip = "Press only enough to keep the whole probe face touching. Pressing hard is uncomfortable and flattens what you are trying to see.",
        caption = "Tilt the probe to look behind the nipple",
        cardLabel = "Probe angle",
        cardValue = "Tilt toward the nipple",
    ),
    LearnStep(
        name = "Complete scan",
        summary = "Finish and review coverage",
        title = "Finish at the armpit and review your coverage",
        body = "End with one slow pass from your armpit down to the upper outer part of the breast, because breast tissue " +
            "reaches up that way. The coverage map shows which areas are done, and the app asks you to go back to any that " +
            "were missed before the scan can be finished as complete.",
        tip = "You can pause at any time. When you finish, wipe off the gel and clean the probe.",
        caption = "Finish from the armpit, then check your coverage",
        cardLabel = "Probe angle",
        cardValue = "Keep flat",
    ),
)

/** "How to scan" from the Figma design: the step list, the placement picture and the explanation. */
@Composable
fun HowToScanScreen(
    onNavigate: (Screen) -> Unit,
    onStartScan: (BreastSide) -> Unit,
) {
    var index by remember { mutableStateOf(0) }
    val sessions by AppGraph.sessions.sessions.collectAsState()
    val profile by AppGraph.profile.profile.collectAsState()
    val step = STEPS[index]
    val last = index == STEPS.size - 1

    val onNext: () -> Unit = {
        if (last) onStartScan(suggestedSide(sessions)) else index++
    }
    val onPrevious: () -> Unit = { if (index > 0) index-- }

    ScreenScaffold { wide ->
        PageHeader(
            eyebrow = "Guided learning",
            title = "How to complete your scan",
            subtitle = "Follow these steps before your first scan or anytime you need a refresher.",
            trailing = if (wide) {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VelaIcon(VIcon.CLOCK, size = 22.dp, tint = VelaColors.Teal700)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("${STEPS.size} steps", style = VelaType.SmallStrong, color = VelaColors.Ink)
                            Text("About 3 minutes", style = VelaType.Tiny, color = VelaColors.Muted)
                        }
                    }
                }
            } else {
                null
            },
        )
        Spacer(Modifier.height(22.dp))

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 880.dp) {
                // Tablet in landscape: the three columns of the Figma layout.
                Row(Modifier.fillMaxWidth().height(620.dp)) {
                    VelaCard(Modifier.width(292.dp).fillMaxHeight(), padding = 0.dp) {
                        StepList(index, onSelect = { index = it })
                        Spacer(Modifier.weight(1f))
                        HelpBox(Modifier.padding(14.dp), onContact = { onNavigate(Screen.CARE_TEAM) })
                    }
                    Spacer(Modifier.width(20.dp))
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        Modifier.weight(1f).fillMaxHeight().clip(shape).background(VelaColors.Surface).border(1.dp, VelaColors.Border, shape),
                    ) {
                        PlacementExample(
                            stepIndex = index,
                            step = step,
                            braSize = profile.braSize,
                            onAddSize = { onNavigate(Screen.MY_INFO) },
                            modifier = Modifier.weight(1.15f).fillMaxHeight(),
                        )
                        Column(Modifier.weight(1f).fillMaxHeight().padding(28.dp)) {
                            StepText(index, step)
                            Spacer(Modifier.weight(1f))
                            StepButtons(index, last, onPrevious, onNext)
                        }
                    }
                }
            } else {
                // Phone or narrow window: the same three parts, stacked.
                Column(Modifier.fillMaxWidth()) {
                    VelaCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                        StepList(index, onSelect = { index = it })
                    }
                    Spacer(Modifier.height(16.dp))
                    PlacementExample(
                        stepIndex = index,
                        step = step,
                        braSize = profile.braSize,
                        onAddSize = { onNavigate(Screen.MY_INFO) },
                        modifier = Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(18.dp)),
                    )
                    Spacer(Modifier.height(16.dp))
                    VelaCard(Modifier.fillMaxWidth()) {
                        StepText(index, step)
                        Spacer(Modifier.height(22.dp))
                        StepButtons(index, last, onPrevious, onNext)
                    }
                    Spacer(Modifier.height(16.dp))
                    HelpBox(Modifier, onContact = { onNavigate(Screen.CARE_TEAM) })
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Left column: the list of steps
// ---------------------------------------------------------------------------------------------

@Composable
private fun StepList(current: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Eyebrow("Scan instructions", Modifier.padding(start = 22.dp, top = 22.dp, bottom = 10.dp))
        STEPS.forEachIndexed { i, step ->
            val active = i == current
            val done = i < current
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(if (active) VelaColors.Sage50 else Color.Transparent)
                    .clickable { onSelect(i) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // the terracotta bar that marks the step being read
                Box(Modifier.width(4.dp).fillMaxHeight().background(if (active) VelaColors.Terracotta else Color.Transparent))
                Spacer(Modifier.width(18.dp))
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (active) VelaColors.Sage500 else VelaColors.Surface)
                        .border(1.dp, if (active) VelaColors.Sage500 else VelaColors.BorderStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        VelaIcon(VIcon.CHECK, size = 15.dp, tint = VelaColors.Teal700, weight = 2f)
                    } else {
                        Text(
                            (i + 1).toString(),
                            style = VelaType.SmallStrong,
                            color = if (active) Color.White else VelaColors.InkSoft,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(step.name, style = VelaType.BodyStrong, color = VelaColors.Ink, maxLines = 1)
                    Text(step.summary, style = VelaType.Tiny, color = VelaColors.Muted, maxLines = 1)
                }
                VelaIcon(VIcon.CHEVRON_RIGHT, size = 16.dp, tint = VelaColors.Muted)
                Spacer(Modifier.width(16.dp))
            }
        }
    }
}

@Composable
private fun HelpBox(modifier: Modifier, onContact: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(VelaColors.Sage50).padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        VelaIcon(VIcon.CHAT, size = 20.dp, tint = VelaColors.Teal700)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Need help?", style = VelaType.SmallStrong, color = VelaColors.Ink)
            Spacer(Modifier.height(4.dp))
            Text("Your care team can walk you through your first scan.", style = VelaType.Tiny, color = VelaColors.InkSoft)
            Spacer(Modifier.height(6.dp))
            LinkButton("Contact care team", onContact, Modifier.padding(start = 0.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Right column: the explanation
// ---------------------------------------------------------------------------------------------

@Composable
private fun StepText(index: Int, step: LearnStep) {
    Eyebrow("Step ${index + 1} of ${STEPS.size}", color = VelaColors.Terracotta)
    Spacer(Modifier.height(14.dp))
    Text(step.title, style = VelaType.Display.copy(fontSize = 27.sp, lineHeight = 33.sp), color = VelaColors.Ink)
    Spacer(Modifier.height(14.dp))
    Text(step.body, style = VelaType.Body.copy(fontSize = 14.5.sp, lineHeight = 23.sp), color = VelaColors.InkSoft)
    Spacer(Modifier.height(20.dp))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(VelaColors.Sage50).padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconTile(VIcon.PULSE, size = 36.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Helpful tip", style = VelaType.SmallStrong, color = VelaColors.Ink)
            Spacer(Modifier.height(4.dp))
            Text(step.tip, style = VelaType.Small, color = VelaColors.InkSoft)
        }
    }
}

@Composable
private fun StepButtons(index: Int, last: Boolean, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SecondaryButton("Previous", onPrevious, enabled = index > 0)
        Spacer(Modifier.width(12.dp))
        if (last) {
            PrimaryButton("Start guided scan", onNext, Modifier.weight(1f), leading = VIcon.PLAY)
        } else {
            PrimaryButton("Next step", onNext, Modifier.weight(1f), trailing = VIcon.CHEVRON_RIGHT)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Middle column: the placement picture
// ---------------------------------------------------------------------------------------------

private val Cyan = Color(0xFF58CFE4)
private val PanelTop = Color(0xFF0A1B24)
private val PanelBottom = Color(0xFF0F2A33)

/**
 * The dark "placement example" panel. The body is drawn as someone facing the patient would
 * see it (the same view as the coverage map), and the example shows the patient's right breast,
 * as in the Figma picture. Everything on it is drawn in code; nothing here is a photo.
 */
@Composable
private fun PlacementExample(
    stepIndex: Int,
    step: LearnStep,
    braSize: String,
    onAddSize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val loop = rememberLoop(18_000)

    Box(modifier.background(Brush.verticalGradient(listOf(PanelTop, PanelBottom)))) {
        Canvas(Modifier.fillMaxSize()) {
            drawPlacement(stepIndex, loop.value, measurer)
        }

        // title, legend and the "add your size" shortcut
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("Placement example", Modifier.weight(1f), color = Color(0xFFB7C9CF))
            Box(Modifier.size(9.dp).clip(CircleShape).background(Cyan))
            Spacer(Modifier.width(6.dp))
            Text("Correct placement", style = VelaType.Tiny, color = Color(0xFFD5E2E6), maxLines = 1)
            Spacer(Modifier.width(12.dp))
            Row(
                Modifier
                    .clip(CircleShape)
                    .border(1.dp, Color(0x6658CFE4), CircleShape)
                    .clickable(onClick = onAddSize)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VelaIcon(VIcon.PERSON, size = 13.dp, tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (braSize.isBlank()) "Add your size" else "Size $braSize",
                    style = VelaType.Tiny.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        // what to look at
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 58.dp, start = 16.dp, end = 16.dp)
                .clip(CircleShape)
                .background(Color(0xE60B1F29))
                .border(1.dp, Color(0x4058CFE4), CircleShape)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(VelaColors.Terracotta))
            Spacer(Modifier.width(10.dp))
            Text(step.caption, style = VelaType.Tiny.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
        }

        // the light card at the bottom
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xEEF1F4F3))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(10.dp).height(30.dp).clip(RoundedCornerShape(4.dp)).background(VelaColors.Teal600))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow(step.cardLabel)
                Text(step.cardValue, style = VelaType.BodyStrong, color = VelaColors.Ink)
            }
            VelaIcon(VIcon.CHECK, size = 18.dp, tint = VelaColors.Teal700, weight = 2f)
        }
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

private fun smooth(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** Half the body's width at height [v] (0 = top of the panel, 1 = bottom), as a fraction of the panel width. */
private fun bodyHalfWidth(v: Float): Float = when {
    v < 0.07f -> 0.11f // neck
    v < 0.25f -> lerp(0.11f, 0.57f, smooth((v - 0.07f) / 0.18f)) // shoulders run off both edges
    v < 0.72f -> lerp(0.57f, 0.44f, (v - 0.25f) / 0.47f) // chest
    else -> lerp(0.44f, 0.37f, (v - 0.72f) / 0.28f) // waist
}

private fun DrawScope.drawPlacement(stepIndex: Int, phase: Float, measurer: TextMeasurer) {
    val w = size.width
    val h = size.height
    val cx = w / 2f

    // ---- the two breasts; the example is on the screen-left one (the patient's right)
    val radius = min(w * 0.19f, h * 0.135f)
    val centerY = h * 0.565f
    val active = Offset(cx - w * 0.205f, centerY)
    val other = Offset(cx + w * 0.205f, centerY)

    // ---- body: a soft fill, then contour lines that bulge over each breast
    val outline = Path()
    val rows = 48
    for (i in 0..rows) {
        val v = i / rows.toFloat()
        val x = cx - bodyHalfWidth(v) * w
        if (i == 0) outline.moveTo(x, 0f) else outline.lineTo(x, v * h)
    }
    for (i in rows downTo 0) {
        val v = i / rows.toFloat()
        outline.lineTo(cx + bodyHalfWidth(v) * w, v * h)
    }
    outline.close()
    drawPath(outline, Brush.verticalGradient(listOf(Color(0x5236A9C4), Color(0x1436A9C4))))

    val lineColor = Color(0x5E58CFE4)
    val lineWidth = 1.1.dp.toPx()
    val lines = 36
    for (k in 0 until lines) {
        val v = 0.085f + k * (0.90f / lines)
        val half = bodyHalfWidth(v) * w
        val y0 = v * h
        val path = Path()
        val steps = 44
        for (s in 0..steps) {
            val x = (cx - half) + (2f * half) * s / steps
            var y = y0 + h * 0.012f * ((x - cx) / (w * 0.5f)) * ((x - cx) / (w * 0.5f))
            for (c in listOf(active, other)) {
                val dx = (x - c.x) / radius
                val dy = (y0 - c.y) / radius
                y += radius * 0.26f * exp(-1.25f * (dx * dx + dy * dy))
            }
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, lineColor, style = Stroke(lineWidth))
    }

    val dashes = PathEffect.dashPathEffect(floatArrayOf(radius * 0.08f, radius * 0.07f))
    drawCircle(Color(0x9958CFE4), radius, other, style = Stroke(1.4.dp.toPx(), pathEffect = dashes))
    drawCircle(
        Brush.radialGradient(listOf(Color(0x558FD4BC), Color(0x008FD4BC)), center = active, radius = radius * 1.25f),
        radius * 1.25f,
        active,
    )
    drawCircle(Color(0xCC8FD4BC), radius, active, style = Stroke(1.6.dp.toPx(), pathEffect = dashes))

    fun onActive(angleDeg: Float, r: Float): Offset {
        val a = Math.toRadians(angleDeg.toDouble())
        return Offset(active.x + (cos(a) * r).toFloat(), active.y + (sin(a) * r).toFloat())
    }

    fun label(text: String, at: Offset, color: Color, size: Float = 10.5f, bold: Boolean = false) {
        val layout = measurer.measure(
            text,
            TextStyle(
                fontFamily = DmSans,
                fontSize = size.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                color = color,
            ),
        )
        drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
    }

    label("your right", Offset(active.x, centerY + radius * 1.32f), Color(0xB3D5E2E6))
    label("your left", Offset(other.x, centerY + radius * 1.32f), Color(0xB3D5E2E6))

    /** The clock lines from the edge toward the nipple. Hours before [doneUpTo] are shown as finished. */
    fun clockLines(doneUpTo: Int, currentHourIndex: Int) {
        for (i in ScanPlan.HOURS.indices) {
            val angle = ScanPlan.angleDegrees(ScanPlan.HOURS[i])
            val color = when {
                i < doneUpTo -> Color(0xE68FD4BC)
                i == currentHourIndex -> VelaColors.Terracotta
                else -> Color(0x8CCF7A62)
            }
            drawLine(
                color,
                onActive(angle, radius * 0.98f),
                onActive(angle, radius * 0.20f),
                strokeWidth = if (i == currentHourIndex) 2.4.dp.toPx() else 1.3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        drawCircle(Color(0xFFE9B9AD), radius * 0.07f, active)
    }

    fun startBadge() {
        val at = onActive(-90f, radius * 1.02f)
        val r = radius * 0.30f
        drawCircle(Color(0x33FFFFFF), r * 1.22f, at)
        drawCircle(VelaColors.Terracotta, r, at)
        drawCircle(Color.White, r, at, style = Stroke(1.4.dp.toPx()))
        label("12", Offset(at.x, at.y - r * 0.20f), Color.White, size = 12f, bold = true)
        label("START", Offset(at.x, at.y + r * 0.42f), Color.White, size = 6.5f, bold = true)
    }

    val probeLength = radius * 2.05f

    when (stepIndex) {
        0 -> {
            // gel: soft mint drops spread over the breast, shimmering one after another
            val drops = 16
            for (i in 0 until drops) {
                val angle = i * 137.5f
                val r = radius * (0.20f + 0.72f * ((i * 7) % drops) / drops.toFloat())
                val pulse = 0.55f + 0.45f * sin((phase * 12f + i / drops.toFloat()) * 2f * Math.PI.toFloat())
                drawCircle(Color(0xFF8FD4BC), radius * 0.085f, onActive(angle, r), alpha = 0.35f + 0.5f * pulse)
            }
            drawProbe(Offset(active.x - radius * 0.95f, active.y - radius * 1.05f), probeLength, angleDeg = -24f)
        }
        1 -> {
            clockLines(doneUpTo = 0, currentHourIndex = 0)
            val bob = sin(phase * 14f * 2f * Math.PI.toFloat()) * radius * 0.03f
            drawProbe(Offset(active.x, active.y - radius * 0.93f + bob), probeLength, angleDeg = 0f)
            startBadge()
        }
        2 -> {
            // one sweep per clock position, going round once per loop
            val position = phase * 12f
            val hourIndex = position.toInt().coerceIn(0, 11)
            val t = smooth((position - hourIndex) / 0.82f)
            clockLines(doneUpTo = hourIndex, currentHourIndex = hourIndex)
            val angle = ScanPlan.angleDegrees(ScanPlan.HOURS[hourIndex])
            val from = onActive(angle, radius * 0.93f)
            val to = onActive(angle, radius * 0.22f)
            drawProbe(Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t), probeLength, angleDeg = 0f)
            startBadge()
            // "Outer edge -> nipple" tag under the breast
            val tag = measurer.measure(
                "Outer edge → nipple",
                TextStyle(fontFamily = DmSans, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = VelaColors.TerracottaDark),
            )
            val padX = 12.dp.toPx()
            val padY = 6.dp.toPx()
            val tagW = tag.size.width + padX * 2f
            val tagH = tag.size.height + padY * 2f
            val topLeft = Offset(active.x - tagW / 2f, centerY + radius * 1.62f)
            drawRoundRect(
                Color(0xFFFBF3EF),
                topLeft,
                Size(tagW, tagH),
                androidx.compose.ui.geometry.CornerRadius(tagH / 2f, tagH / 2f),
            )
            drawText(tag, topLeft = Offset(topLeft.x + padX, topLeft.y + padY))
        }
        3 -> {
            // beside the nipple, tilted so the beam points underneath it, rocking gently
            drawCircle(Color(0xFFE9B9AD), radius * 0.09f, active)
            val tilt = -26f + 9f * sin(phase * 10f * 2f * Math.PI.toFloat())
            val tip = Offset(active.x - radius * 0.34f, active.y - radius * 0.02f)
            // the beam, as a faint fan from the probe face
            val beam = Path()
            val beamLength = radius * 0.95f
            val direction = Math.toRadians((90f + tilt).toDouble())
            fun fan(offsetDeg: Float): Offset {
                val a = direction + Math.toRadians(offsetDeg.toDouble())
                return Offset(tip.x + (cos(a) * beamLength).toFloat(), tip.y + (sin(a) * beamLength).toFloat())
            }
            beam.moveTo(tip.x, tip.y)
            val left = fan(-16f)
            val right = fan(16f)
            beam.lineTo(left.x, left.y)
            beam.lineTo(right.x, right.y)
            beam.close()
            drawPath(beam, Brush.radialGradient(listOf(Color(0x8058CFE4), Color(0x0058CFE4)), center = tip, radius = beamLength))
            drawProbe(tip, probeLength, angleDeg = tilt)
        }
        else -> {
            // every sector fills in turn, then the pass from the armpit
            val sectors = (phase * 2f * 14f).toInt() % 16
            for (i in ScanPlan.HOURS.indices) {
                if (i < sectors) {
                    val angle = ScanPlan.angleDegrees(ScanPlan.HOURS[i])
                    drawArc(
                        color = Color(0x668FD4BC),
                        startAngle = angle - 14f,
                        sweepAngle = 28f,
                        useCenter = true,
                        topLeft = Offset(active.x - radius, active.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                    )
                }
            }
            clockLines(doneUpTo = sectors, currentHourIndex = -1)
            // armpit of the patient's right side is up and to the screen-left
            val armpitAngle = ScanPlan.angleDegrees(ScanPlan.axillaHour(BreastSide.RIGHT))
            val far = onActive(armpitAngle, radius * 1.85f)
            val near = onActive(armpitAngle, radius * 1.02f)
            drawLine(Color(0x99CF7A62), far, near, strokeWidth = 1.6.dp.toPx(), pathEffect = dashes)
            val t = smooth(((phase * 2f) % 1f) / 0.85f)
            drawProbe(Offset(far.x + (near.x - far.x) * t, far.y + (near.y - far.y) * t), probeLength * 0.9f, angleDeg = -18f)
        }
    }
}
