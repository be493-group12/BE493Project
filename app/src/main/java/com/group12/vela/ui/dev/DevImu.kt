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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.core.ImuChoice
import com.group12.vela.imu.Quat
import com.group12.vela.ui.components.Banner
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.Tone
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.SwitchRow
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Orientation preview: the same rotating box as the team's imu_3d.py, with the same two
 * controls (tare = the `t` key, invert = the `i` key).
 *
 * Nothing is shown until a sensor is connected (a simulated one exists for demo mode only,
 * switched on from the Guidance tab). The place to plug in the real one is
 * imu/ImuManager.kt (see the comment on ImuSource there); this page needs no change when
 * that happens.
 */
@Composable
internal fun ImuTab() {
    val settings by AppGraph.settings.settings.collectAsState()
    val sourceName by AppGraph.imu.sourceName.collectAsState()
    val sample by AppGraph.imu.sample.collectAsState()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        DevCard("Orientation", subtitle = "Source: $sourceName") {
            if (settings.demoMode) {
                ChoiceRow(
                    label = "Demo mode: IMU source",
                    options = ImuChoice.entries.map { it.label },
                    selectedIndex = settings.imuChoice.ordinal,
                    onSelect = { i -> AppGraph.settings.update { it.copy(imuChoice = ImuChoice.entries[i]) } },
                )
                Spacer(Modifier.height(8.dp))
            }
            if (sample == null) {
                Banner(
                    tone = Tone.INFO,
                    icon = VIcon.CUBE,
                    title = "No IMU connected",
                    body = "Orientation appears here once the real sensor is wired in (steps below). Nothing is shown until then.",
                )
            } else {
                OrientationBox(sample?.orientation)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton("Tare (set this pose as zero)", { AppGraph.imu.tare() }, enabled = sample != null, filled = true)
            }
            SwitchRow(
                "Invert rotation",
                settings.imuInvert,
                { on -> AppGraph.settings.update { it.copy(imuInvert = on) } },
                subtitle = "Use if the box turns the opposite way to the sensor.",
            )
        }
        Spacer(Modifier.height(14.dp))

        DevCard("Readings") {
            val s = sample
            if (s == null) {
                Text("No readings: no IMU connected.", style = VelaType.Body, color = VelaColors.Muted)
            } else {
                val (roll, pitch, yaw) = s.orientation.toEulerDeg()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Readout("ROLL", deg(roll))
                    Readout("PITCH", deg(pitch))
                    Readout("YAW", deg(yaw))
                    Readout("TILT FROM ZERO", deg(s.orientation.tiltDeg()))
                }
                Readout("QUATERNION (X, Y, Z, W), AFTER TARE", quat(s.orientation))
                Readout("QUATERNION (X, Y, Z, W), RAW", quat(s.raw))
                Text(
                    "Tilt drives the \"keep the probe flat\" prompt (threshold on the Guidance tab), and the quaternion is written next to every recorded frame.",
                    style = VelaType.Tiny,
                    color = VelaColors.Muted,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        DevCard("What is left to do for the real sensor") {
            val steps = listOf(
                "1. Connection. imu_3d.py reads the Yost sensor over a USB serial port on the Mac. On the tablet that means either a USB-OTG cable with a USB-serial library (usb-serial-for-android), or Bluetooth if the sensor has it. Decide which first.",
                "2. Write one class that implements ImuSource (imu/ImuManager.kt) and hands each quaternion to publish(). Add it to the IMU source list. Everything on this page then works with the real sensor.",
                "3. Position, not only orientation. An IMU alone gives a reliable angle but its position drifts within seconds. The Xia paper in the project files fuses the IMU angle with motion measured from the ultrasound images themselves. The recordings already store both, frame by frame, so that fusion can be developed offline in Python first and moved into the app once it works.",
                "4. Then replace the timer-based coverage in guidance/GuidanceEngine.kt with coverage from tracked position.",
            )
            for (step in steps) {
                Text(step, style = VelaType.Small, color = VelaColors.InkSoft)
                Spacer(Modifier.height(6.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

private fun deg(v: Double): String = String.format(Locale.US, "%+.1f°", v)

private fun quat(q: Quat): String = String.format(Locale.US, "%+.3f  %+.3f  %+.3f  %+.3f", q.x, q.y, q.z, q.w)

// Box size and colours follow imu_3d.py: 2.0 x 1.0 x 0.3, one colour per face.
private const val HALF_X = 1.0
private const val HALF_Y = 0.5
private const val HALF_Z = 0.15
private const val AXIS_LENGTH = 1.6
private const val VIEW_ELEVATION = 22.0
private const val VIEW_AZIMUTH = -55.0

private val CORNERS = arrayOf(
    doubleArrayOf(-HALF_X, -HALF_Y, -HALF_Z),
    doubleArrayOf(HALF_X, -HALF_Y, -HALF_Z),
    doubleArrayOf(HALF_X, HALF_Y, -HALF_Z),
    doubleArrayOf(-HALF_X, HALF_Y, -HALF_Z),
    doubleArrayOf(-HALF_X, -HALF_Y, HALF_Z),
    doubleArrayOf(HALF_X, -HALF_Y, HALF_Z),
    doubleArrayOf(HALF_X, HALF_Y, HALF_Z),
    doubleArrayOf(-HALF_X, HALF_Y, HALF_Z),
)

/** Corner numbers of each face, and its colour: bottom, top, front, back, left, right. */
private val FACES = arrayOf(
    intArrayOf(0, 1, 2, 3),
    intArrayOf(4, 5, 6, 7),
    intArrayOf(0, 1, 5, 4),
    intArrayOf(2, 3, 7, 6),
    intArrayOf(0, 3, 7, 4),
    intArrayOf(1, 2, 6, 5),
)
private val FACE_COLORS = arrayOf(
    Color(0xFF555555),
    Color(0xFF9ECAE1),
    Color(0xFFB7E4B0),
    Color(0xFF41AB5D),
    Color(0xFFF4B6B6),
    Color(0xFFE34A33),
)

@Composable
private fun OrientationBox(orientation: Quat?) {
    Canvas(Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(12.dp)).background(VelaColors.Sage50)) {
        val m = (orientation ?: Quat.IDENTITY).toMatrix()
        val az = Math.toRadians(VIEW_AZIMUTH)
        val el = Math.toRadians(VIEW_ELEVATION)
        // Camera axes for a view from (elevation, azimuth), the way matplotlib's view_init does it.
        val rx = -sin(az); val ry = cos(az)
        val ux = -sin(el) * cos(az); val uy = -sin(el) * sin(az); val uz = cos(el)
        val dx = cos(el) * cos(az); val dy = cos(el) * sin(az); val dz = sin(el)

        val scale = min(size.width, size.height) / 4.4f
        val cx = size.width / 2f
        val cy = size.height / 2f

        // Returns (screen x, screen y, closeness to the viewer) for a point in sensor coordinates.
        fun project(p: DoubleArray, rotate: Boolean): Triple<Float, Float, Double> {
            val x = if (rotate) m[0] * p[0] + m[1] * p[1] + m[2] * p[2] else p[0]
            val y = if (rotate) m[3] * p[0] + m[4] * p[1] + m[5] * p[2] else p[1]
            val z = if (rotate) m[6] * p[0] + m[7] * p[1] + m[8] * p[2] else p[2]
            val sx = x * rx + y * ry
            val sy = x * ux + y * uy + z * uz
            val depth = x * dx + y * dy + z * dz
            return Triple(cx + (sx * scale).toFloat(), cy - (sy * scale).toFloat(), depth)
        }

        // Fixed reference axes: X red, Y green, Z blue.
        val origin = project(doubleArrayOf(0.0, 0.0, 0.0), false)
        val axes = arrayOf(
            doubleArrayOf(AXIS_LENGTH, 0.0, 0.0) to Color(0xFFD64541),
            doubleArrayOf(0.0, AXIS_LENGTH, 0.0) to Color(0xFF3FA34D),
            doubleArrayOf(0.0, 0.0, AXIS_LENGTH) to Color(0xFF3B6FD4),
        )
        for ((tip, color) in axes) {
            val t = project(tip, false)
            drawLine(color, Offset(origin.first, origin.second), Offset(t.first, t.second), strokeWidth = 4f, cap = StrokeCap.Round)
        }

        // The box: draw the faces farthest from the viewer first.
        val pts = Array(CORNERS.size) { project(CORNERS[it], true) }
        val order = FACES.indices.sortedBy { f -> FACES[f].sumOf { pts[it].third } }
        for (f in order) {
            val path = Path()
            FACES[f].forEachIndexed { i, corner ->
                val p = pts[corner]
                if (i == 0) path.moveTo(p.first, p.second) else path.lineTo(p.first, p.second)
            }
            path.close()
            drawPath(path, FACE_COLORS[f])
            drawPath(path, Color(0xFF1E2E2D), style = Stroke(width = 2f))
        }
    }
}
