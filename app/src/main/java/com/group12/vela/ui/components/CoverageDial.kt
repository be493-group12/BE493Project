package com.group12.vela.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.group12.vela.guidance.BreastSide
import com.group12.vela.guidance.ScanPlan
import com.group12.vela.ui.theme.DmSans
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sizes and positions of the coverage map for a drawing area of [width] x [height] pixels.
 * Kept in one place so that drawing and "which region was tapped" always agree.
 *
 * Regions are in the order of [ScanPlan.regions]: 0..11 the clock sweeps (12, 1, 2 ... 11),
 * 12 the area behind the nipple, 13 the armpit-to-breast pass.
 */
class DialGeometry(width: Float, height: Float, side: BreastSide) {
    val radius: Float = min(width, height) * 0.30f
    val inner: Float = radius * 0.26f

    /** Direction of the armpit as a screen angle (degrees, 0 = right, clockwise positive). */
    val axillaAngle: Float = ScanPlan.angleDegrees(ScanPlan.axillaHour(side))
    private val axillaX = cos(Math.toRadians(axillaAngle.toDouble())).toFloat()
    private val axillaY = sin(Math.toRadians(axillaAngle.toDouble())).toFloat()

    /** Shifted a little away from the armpit so the "tail" fits inside the drawing area. */
    val center: Offset = Offset(
        width / 2f - axillaX * radius * 0.30f,
        height / 2f - axillaY * radius * 0.30f,
    )

    /** The armpit-to-breast pass is drawn as a rounded bar from [tailFar] (armpit) to [tailNear]. */
    val tailNear: Offset = point(axillaAngle, radius * 1.36f)
    val tailFar: Offset = point(axillaAngle, radius * 1.80f)
    val tailWidth: Float = radius * 0.22f

    fun point(angleDeg: Float, r: Float): Offset {
        val a = Math.toRadians(angleDeg.toDouble())
        return Offset(center.x + (cos(a) * r).toFloat(), center.y + (sin(a) * r).toFloat())
    }

    /** Which region is at [p], or -1 when [p] is outside all of them. */
    fun regionAt(p: Offset): Int {
        val dx = p.x - center.x
        val dy = p.y - center.y
        val d = sqrt(dx * dx + dy * dy)
        if (d <= inner) return RETRO_INDEX
        if (d <= radius * 1.10f) {
            val degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
            val hour = Math.floorMod(((degrees + 90f) / 30f).roundToInt(), 12)
            return ScanPlan.HOURS.indexOf(if (hour == 0) 12 else hour)
        }
        // distance from p to the tail's centre line
        val tx = tailFar.x - tailNear.x
        val ty = tailFar.y - tailNear.y
        val lengthSq = tx * tx + ty * ty
        if (lengthSq > 0f) {
            val t = (((p.x - tailNear.x) * tx + (p.y - tailNear.y) * ty) / lengthSq).coerceIn(0f, 1f)
            val cx = tailNear.x + tx * t
            val cy = tailNear.y + ty * t
            val dist = sqrt((p.x - cx) * (p.x - cx) + (p.y - cy) * (p.y - cy))
            if (dist <= tailWidth) return TAIL_INDEX
        }
        return -1
    }

    companion object {
        const val RETRO_INDEX = 12
        const val TAIL_INDEX = 13
    }
}

/**
 * The coverage map: a clock face of the breast with one sector per sweep, a centre disc for the
 * area behind the nipple and a bar toward the armpit. Each part fills in as it is scanned.
 *
 * The clock is drawn the way someone FACING the patient would see it, which is the convention
 * clinicians use, so 3 o'clock is on the patient's left. The captions under the map say which
 * edge is the arm side.
 *
 * @param currentIndex region being scanned now (outlined), or -1 for none
 * @param animate      show a small probe gliding along the current region
 * @param onTapRegion  called with the region index when the map is tapped
 */
@Composable
fun CoverageDial(
    side: BreastSide,
    fractions: List<Float>,
    done: List<Boolean>,
    skipped: List<Boolean>,
    currentIndex: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = false,
    onTapRegion: ((Int) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val loop: State<Float>? = if (animate) rememberLoop(2600) else null
    val tap by rememberUpdatedState(onTapRegion)
    val armOnRight = ScanPlan.outerHour(side) == 3

    Box(modifier) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(side) {
                detectTapGestures { position ->
                    val handler = tap
                    if (handler != null) {
                        val geometry = DialGeometry(size.width.toFloat(), size.height.toFloat(), side)
                        val index = geometry.regionAt(position)
                        if (index >= 0) handler(index)
                    }
                }
            },
        ) {
            val g = DialGeometry(size.width, size.height, side)
            val band = g.radius - g.inner
            val gap = g.radius * 0.035f

            fun fraction(i: Int) = fractions.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            fun isDone(i: Int) = done.getOrElse(i) { false }
            fun isSkipped(i: Int) = skipped.getOrElse(i) { false }

            // ---- the twelve sweeps
            for (i in ScanPlan.HOURS.indices) {
                val hour = ScanPlan.HOURS[i]
                val angle = ScanPlan.angleDegrees(hour)
                val start = angle - 13.2f
                val sweep = 26.4f
                val base = when {
                    i == currentIndex -> VelaColors.TerracottaSoft
                    isSkipped(i) -> Color(0xFFF3E7D2)
                    else -> VelaColors.Sage100
                }
                ringSegment(g.center, g.inner + gap, g.radius, start, sweep, base)
                val f = fraction(i)
                if (f > 0f) {
                    // A sweep runs from the outer edge to the nipple, so it fills inward.
                    val depth = (band - gap) * f
                    ringSegment(
                        g.center, g.radius - depth, g.radius, start, sweep,
                        if (isDone(i)) VelaColors.Sage500 else VelaColors.Sage300,
                    )
                }
                if (i == currentIndex) {
                    val r = g.radius + g.radius * 0.045f
                    drawArc(
                        color = VelaColors.Terracotta,
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(g.center.x - r, g.center.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = g.radius * 0.035f, cap = StrokeCap.Round),
                    )
                }
                val label = measurer.measure(
                    hour.toString(),
                    TextStyle(
                        fontFamily = DmSans,
                        fontSize = 12.sp,
                        fontWeight = if (i == currentIndex) FontWeight.Bold else FontWeight.Medium,
                        color = if (i == currentIndex) VelaColors.TerracottaDark else VelaColors.InkSoft,
                    ),
                )
                val at = g.point(angle, g.radius * 1.19f)
                drawText(label, topLeft = Offset(at.x - label.size.width / 2f, at.y - label.size.height / 2f))
            }

            // ---- behind the nipple
            val retro = DialGeometry.RETRO_INDEX
            val discR = g.inner - gap * 0.4f
            drawCircle(if (retro == currentIndex) VelaColors.TerracottaSoft else VelaColors.Sage100, discR, g.center)
            val retroF = fraction(retro)
            if (retroF > 0f) {
                drawCircle(
                    if (isDone(retro)) VelaColors.Sage500 else VelaColors.Sage300,
                    discR * sqrt(retroF),
                    g.center,
                )
            }
            if (retro == currentIndex) {
                drawCircle(VelaColors.Terracotta, discR, g.center, style = Stroke(g.radius * 0.035f))
            }

            // ---- armpit to upper breast
            val tail = DialGeometry.TAIL_INDEX
            if (tail == currentIndex) {
                drawLine(VelaColors.Terracotta, g.tailNear, g.tailFar, g.tailWidth + g.radius * 0.07f, StrokeCap.Round)
            }
            drawLine(
                if (tail == currentIndex) VelaColors.TerracottaSoft else VelaColors.Sage100,
                g.tailNear, g.tailFar, g.tailWidth, StrokeCap.Round,
            )
            val tailF = fraction(tail)
            if (tailF > 0f) {
                // This pass starts in the armpit, so it fills from the far end toward the breast.
                val end = Offset(
                    g.tailFar.x + (g.tailNear.x - g.tailFar.x) * tailF,
                    g.tailFar.y + (g.tailNear.y - g.tailFar.y) * tailF,
                )
                drawLine(
                    if (isDone(tail)) VelaColors.Sage500 else VelaColors.Sage300,
                    g.tailFar, end, g.tailWidth, StrokeCap.Round,
                )
            }
            val armpit = measurer.measure(
                "armpit",
                TextStyle(fontFamily = DmSans, fontSize = 11.sp, color = VelaColors.Muted),
            )
            val labelAt = g.point(g.axillaAngle + (if (armOnRight) 24f else -24f), g.radius * 1.66f)
            drawText(armpit, topLeft = Offset(labelAt.x - armpit.size.width / 2f, labelAt.y - armpit.size.height / 2f))

            // ---- where the probe should be moving right now
            val phase = loop?.value
            if (phase != null && currentIndex >= 0) {
                drawMovingProbe(g, currentIndex, phase)
            }
        }

        Row(
            Modifier.align(if (armOnRight) Alignment.BottomEnd else Alignment.BottomStart).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!armOnRight) {
                VelaIcon(VIcon.CHEVRON_LEFT, size = 13.dp, tint = VelaColors.Muted)
                Spacer(Modifier.width(3.dp))
            }
            Text("your arm", style = VelaType.Tiny, color = VelaColors.Muted)
            if (armOnRight) {
                Spacer(Modifier.width(3.dp))
                VelaIcon(VIcon.CHEVRON_RIGHT, size = 13.dp, tint = VelaColors.Muted)
            }
        }
        Row(
            Modifier.align(if (armOnRight) Alignment.BottomStart else Alignment.BottomEnd).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (armOnRight) {
                VelaIcon(VIcon.CHEVRON_LEFT, size = 13.dp, tint = VelaColors.Muted)
                Spacer(Modifier.width(3.dp))
            }
            Text("centre of chest", style = VelaType.Tiny, color = VelaColors.Muted)
            if (!armOnRight) {
                Spacer(Modifier.width(3.dp))
                VelaIcon(VIcon.CHEVRON_RIGHT, size = 13.dp, tint = VelaColors.Muted)
            }
        }
    }
}

/** Part of a ring between two radii, from [startAngle] over [sweepAngle] degrees. */
private fun DrawScope.ringSegment(
    center: Offset,
    innerRadius: Float,
    outerRadius: Float,
    startAngle: Float,
    sweepAngle: Float,
    color: Color,
) {
    val thickness = outerRadius - innerRadius
    if (thickness <= 0f) return
    val mid = (outerRadius + innerRadius) / 2f
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = Offset(center.x - mid, center.y - mid),
        size = Size(mid * 2f, mid * 2f),
        style = Stroke(width = thickness),
    )
}

/** A small probe footprint gliding the way the current region should be scanned. */
private fun DrawScope.drawMovingProbe(g: DialGeometry, index: Int, phase: Float) {
    // ease in and out so the glide looks unhurried; hold briefly at the end
    val t = (phase / 0.85f).coerceIn(0f, 1f)
    val eased = t * t * (3f - 2f * t)
    val dash = PathEffect.dashPathEffect(floatArrayOf(g.radius * 0.05f, g.radius * 0.05f))
    val footprintLong = g.radius * 0.30f
    val footprintShort = g.radius * 0.11f

    fun footprint(at: Offset, angleDeg: Float) {
        rotate(degrees = angleDeg, pivot = at) {
            val topLeft = Offset(at.x - footprintLong / 2f, at.y - footprintShort / 2f)
            val size = Size(footprintLong, footprintShort)
            val corner = CornerRadius(footprintShort / 2f, footprintShort / 2f)
            drawRoundRect(Color(0x33000000), topLeft + Offset(0f, footprintShort * 0.25f), size, corner)
            drawRoundRect(Color.White, topLeft, size, corner)
            drawRoundRect(VelaColors.Teal700, topLeft, size, corner, style = Stroke(g.radius * 0.022f))
        }
    }

    when {
        index == DialGeometry.RETRO_INDEX -> {
            // rest beside the nipple and rock from side to side
            val rock = sin(phase * 2f * Math.PI.toFloat()) * 28f
            footprint(Offset(g.center.x, g.center.y - g.inner * 0.35f), rock)
        }
        index == DialGeometry.TAIL_INDEX -> {
            drawLine(VelaColors.TerracottaDark, g.tailFar, g.tailNear, g.radius * 0.02f, pathEffect = dash)
            val at = Offset(
                g.tailFar.x + (g.tailNear.x - g.tailFar.x) * eased,
                g.tailFar.y + (g.tailNear.y - g.tailFar.y) * eased,
            )
            footprint(at, g.axillaAngle + 90f)
        }
        index in ScanPlan.HOURS.indices -> {
            val angle = ScanPlan.angleDegrees(ScanPlan.HOURS[index])
            val from = g.point(angle, g.radius * 0.97f)
            val to = g.point(angle, g.inner * 1.25f)
            drawLine(VelaColors.TerracottaDark, from, to, g.radius * 0.02f, pathEffect = dash)
            val at = Offset(from.x + (to.x - from.x) * eased, from.y + (to.y - from.y) * eased)
            // the probe's long side lies across the direction of travel
            footprint(at, angle + 90f)
        }
    }
}
