package com.group12.vela.ui.dev

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.ui.components.LabeledSlider
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.util.Locale

private const val TRACE_LENGTH = 200

/**
 * The numbers the guidance is built on, live.
 *
 *   contact  0..1  how much of the picture looks like tissue rather than air (imaging/FrameAnalyzer.kt)
 *   motion   0..   how much the picture changed since the previous frame
 *
 * Watch these with the probe in air, on gel, held still and moving, then set the thresholds on
 * the Guidance tab to match what you see.
 */
@Composable
internal fun AnalysisTab() {
    val settings by AppGraph.settings.settings.collectAsState()
    val live by AppGraph.probes.metrics.collectAsState()

    // The last few seconds of each number, for the two graphs.
    var contactTrace by remember { mutableStateOf(FloatArray(0)) }
    var motionTrace by remember { mutableStateOf(FloatArray(0)) }
    LaunchedEffect(live?.seq) {
        val m = live ?: return@LaunchedEffect
        contactTrace = appendCapped(contactTrace, m.metrics.contact.toFloat())
        motionTrace = appendCapped(motionTrace, m.metrics.motion.toFloat())
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        val m = live
        DevCard("Live numbers", subtitle = if (m == null) "Waiting for the first image." else "From the ${m.source.label.lowercase(Locale.US)} feed.") {
            if (m != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Readout("CONTACT", fmt("%.2f", m.metrics.contact))
                    Readout("MOTION", fmt("%.1f", m.metrics.motion))
                    Readout("MEAN", fmt("%.0f", m.metrics.mean))
                    Readout("STD DEV", fmt("%.0f", m.metrics.std))
                    Readout("DARK", fmt("%.0f%%", m.metrics.darkFraction * 100))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Readout("SIZE", "${m.metrics.width}x${m.metrics.height}")
                    Readout("RANGE", "${m.metrics.min}..${m.metrics.max}")
                    Readout("FRAMES/S", fmt("%.0f", m.fps))
                    Readout("ANALYSIS", fmt("%.1f ms", m.analysisMs))
                    Readout("LATENCY", fmt("%.0f ms", m.latencyMs))
                }
                Text(
                    if (m.mmPerPixel > 0f) fmt("Scale: %.3f mm per pixel", m.mmPerPixel) else "Scale: not reported by the probe yet",
                    style = VelaType.Tiny,
                    color = VelaColors.Muted,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        DevCard("Contact over time", subtitle = "Dashed line: the \"good contact\" threshold (${fmt("%.2f", settings.contactGood)}).") {
            Trace(contactTrace, top = 1f, color = VelaColors.Sage500, markers = floatArrayOf(settings.contactGood))
        }
        Spacer(Modifier.height(14.dp))

        val motionTop = maxOf(settings.motionFast * 1.6f, 1f)
        DevCard(
            "Motion over time",
            subtitle = "Dashed lines: \"keep moving\" below ${fmt("%.1f", settings.motionStill)}, \"slow down\" above ${fmt("%.1f", settings.motionFast)}.",
        ) {
            Trace(motionTrace, top = motionTop, color = VelaColors.Terracotta, markers = floatArrayOf(settings.motionStill, settings.motionFast))
        }
        Spacer(Modifier.height(14.dp))

        DevCard("Brightness histogram", subtitle = "Black on the left, white on the right. The line is the tissue level below.") {
            Histogram(m?.metrics?.histogram, settings.tissueLevel)
            Spacer(Modifier.height(10.dp))
            LabeledSlider(
                label = "Tissue level",
                valueText = fmt("%.0f", settings.tissueLevel),
                value = settings.tissueLevel,
                onValueChange = { v -> AppGraph.settings.update { it.copy(tissueLevel = v) } },
                valueRange = 5f..80f,
                hint = "A patch of the picture brighter than this counts as tissue. Raise it if air still reads as contact.",
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

private fun fmt(pattern: String, vararg args: Any?): String = String.format(Locale.US, pattern, *args)

private fun appendCapped(old: FloatArray, value: Float): FloatArray {
    val start = if (old.size >= TRACE_LENGTH) old.size - TRACE_LENGTH + 1 else 0
    val out = FloatArray(old.size - start + 1)
    System.arraycopy(old, start, out, 0, old.size - start)
    out[out.size - 1] = value
    return out
}

@Composable
private fun Trace(values: FloatArray, top: Float, color: Color, markers: FloatArray) {
    Canvas(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp)).background(VelaColors.Sage50)) {
        val w = size.width
        val h = size.height
        fun yOf(v: Float): Float = h - (v / top).coerceIn(0f, 1f) * (h - 6f) - 3f
        for (marker in markers) {
            val y = yOf(marker)
            var x = 0f
            while (x < w) {
                drawLine(VelaColors.BorderStrong, Offset(x, y), Offset(minOf(x + 8f, w), y), strokeWidth = 2f)
                x += 16f
            }
        }
        if (values.size >= 2) {
            val step = w / (TRACE_LENGTH - 1)
            val path = Path()
            for (i in values.indices) {
                val x = i * step
                val y = yOf(values[i])
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = 3f))
        }
    }
}

@Composable
private fun Histogram(histogram: IntArray?, tissueLevel: Float) {
    Canvas(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF10201F))) {
        val w = size.width
        val h = size.height
        if (histogram != null && histogram.isNotEmpty()) {
            // Pure black usually dwarfs everything else, so scale to the tallest bar above level 3.
            var peak = 1
            for (i in 4 until histogram.size) if (histogram[i] > peak) peak = histogram[i]
            val barW = w / histogram.size
            for (i in histogram.indices) {
                val frac = (histogram[i].toFloat() / peak).coerceAtMost(1f)
                if (frac <= 0f) continue
                drawRect(
                    color = Color(0xFF8FD4BC),
                    topLeft = Offset(i * barW, h - frac * h),
                    size = Size(barW.coerceAtLeast(1f), frac * h),
                )
            }
        }
        val x = (tissueLevel / 255f) * w
        drawLine(Color(0xFFCF7A62), Offset(x, 0f), Offset(x, h), strokeWidth = 3f)
    }
}
