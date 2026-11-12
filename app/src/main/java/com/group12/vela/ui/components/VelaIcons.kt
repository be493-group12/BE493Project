package com.group12.vela.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's line icons, drawn in code on a 24 x 24 grid (the same thin-outline style as the
 * Figma file). Drawing them here means the project needs no icon library.
 */
enum class VIcon {
    HOME, TARGET, SCAN, PERSON, CHAT, CALENDAR, HELP, BELL, CLOCK, PLAY, PAUSE,
    CHEVRON_RIGHT, CHEVRON_LEFT, CHEVRON_DOWN, CHECK, CLOSE, PLUS,
    BATTERY, WIFI, SHIELD, PULSE, LOCK, CODE, DOTS, ALERT, IMAGE, RECORD, REFRESH,
    LOGOUT, SNOW, CUBE, LIST, SLIDERS, DROP, MAIL, TRASH, FOLDER, MENU,
}

@Composable
fun VelaIcon(
    icon: VIcon,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    weight: Float = 1.6f,
) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = weight * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun pt(x: Float, y: Float) = Offset(x * u, y * u)

        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(tint, pt(x1, y1), pt(x2, y2), strokeWidth = weight * u, cap = StrokeCap.Round)
        }

        /** Open or closed polyline through (x0, y0, x1, y1, ...). */
        fun poly(vararg p: Float, close: Boolean = false, fill: Boolean = false) {
            val path = Path()
            path.moveTo(p[0] * u, p[1] * u)
            var i = 2
            while (i + 1 < p.size) {
                path.lineTo(p[i] * u, p[i + 1] * u)
                i += 2
            }
            if (close) path.close()
            if (fill) drawPath(path, tint) else drawPath(path, tint, style = stroke)
        }

        fun ring(cx: Float, cy: Float, r: Float) {
            drawCircle(tint, radius = r * u, center = pt(cx, cy), style = stroke)
        }

        fun dot(cx: Float, cy: Float, r: Float) {
            drawCircle(tint, radius = r * u, center = pt(cx, cy))
        }

        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, fill: Boolean = false) {
            if (fill) {
                drawRoundRect(tint, topLeft = pt(x, y), size = Size(w * u, h * u), cornerRadius = CornerRadius(r * u, r * u))
            } else {
                drawRoundRect(tint, topLeft = pt(x, y), size = Size(w * u, h * u), cornerRadius = CornerRadius(r * u, r * u), style = stroke)
            }
        }

        /** Cubic curve from the current point of [path], in grid units. */
        fun Path.curve(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            cubicTo(x1 * u, y1 * u, x2 * u, y2 * u, x3 * u, y3 * u)
        }

        when (icon) {
            VIcon.HOME -> {
                poly(3.5f, 11f, 12f, 3.8f, 20.5f, 11f)
                poly(6f, 9.5f, 6f, 20f, 18f, 20f, 18f, 9.5f)
                poly(10f, 20f, 10f, 14.5f, 14f, 14.5f, 14f, 20f)
            }
            VIcon.TARGET -> {
                ring(12f, 12f, 7f)
                ring(12f, 12f, 2.3f)
                line(12f, 2.5f, 12f, 5f)
                line(12f, 19f, 12f, 21.5f)
                line(2.5f, 12f, 5f, 12f)
                line(19f, 12f, 21.5f, 12f)
            }
            VIcon.SCAN -> {
                poly(4f, 8f, 4f, 4f, 8f, 4f)
                poly(16f, 4f, 20f, 4f, 20f, 8f)
                poly(20f, 16f, 20f, 20f, 16f, 20f)
                poly(8f, 20f, 4f, 20f, 4f, 16f)
                ring(12f, 12f, 3f)
            }
            VIcon.PERSON -> {
                ring(12f, 8f, 3.6f)
                val path = Path()
                path.moveTo(5f * u, 20f * u)
                path.curve(5f, 14.5f, 19f, 14.5f, 19f, 20f)
                drawPath(path, tint, style = stroke)
            }
            VIcon.CHAT -> poly(4f, 5f, 20f, 5f, 20f, 16f, 11f, 16f, 7f, 20f, 7f, 16f, 4f, 16f, close = true)
            VIcon.CALENDAR -> {
                box(4f, 6f, 16f, 14f, 2f)
                line(4f, 10.5f, 20f, 10.5f)
                line(8f, 3.5f, 8f, 7f)
                line(16f, 3.5f, 16f, 7f)
            }
            VIcon.HELP -> {
                ring(12f, 12f, 8.5f)
                val path = Path()
                path.moveTo(9.5f * u, 9.6f * u)
                path.curve(9.5f, 6.4f, 14.5f, 6.4f, 14.5f, 9.6f)
                path.curve(14.5f, 11.6f, 12f, 11.4f, 12f, 13.6f)
                drawPath(path, tint, style = stroke)
                dot(12f, 16.7f, 0.9f)
            }
            VIcon.BELL -> {
                val path = Path()
                path.moveTo(6f * u, 17f * u)
                path.lineTo(7.5f * u, 15f * u)
                path.lineTo(7.5f * u, 11f * u)
                path.curve(7.5f, 4.8f, 16.5f, 4.8f, 16.5f, 11f)
                path.lineTo(16.5f * u, 15f * u)
                path.lineTo(18f * u, 17f * u)
                path.close()
                drawPath(path, tint, style = stroke)
                line(10.5f, 20f, 13.5f, 20f)
            }
            VIcon.CLOCK -> {
                ring(12f, 12f, 8.5f)
                poly(12f, 7.5f, 12f, 12f, 15f, 14f)
            }
            VIcon.PLAY -> poly(9f, 6.5f, 18f, 12f, 9f, 17.5f, close = true, fill = true)
            VIcon.PAUSE -> {
                box(7f, 6f, 3.4f, 12f, 1f, fill = true)
                box(13.6f, 6f, 3.4f, 12f, 1f, fill = true)
            }
            VIcon.CHEVRON_RIGHT -> poly(9.5f, 6f, 15.5f, 12f, 9.5f, 18f)
            VIcon.CHEVRON_LEFT -> poly(14.5f, 6f, 8.5f, 12f, 14.5f, 18f)
            VIcon.CHEVRON_DOWN -> poly(6f, 9.5f, 12f, 15.5f, 18f, 9.5f)
            VIcon.CHECK -> poly(5.5f, 12.5f, 10f, 17f, 18.5f, 7.5f)
            VIcon.CLOSE -> {
                line(6f, 6f, 18f, 18f)
                line(18f, 6f, 6f, 18f)
            }
            VIcon.PLUS -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }
            VIcon.BATTERY -> {
                box(3f, 8f, 16f, 8f, 2f)
                line(21.2f, 10.8f, 21.2f, 13.2f)
                box(5.2f, 10.2f, 9f, 3.6f, 0.8f, fill = true)
            }
            VIcon.WIFI -> {
                for (r in listOf(9.5f, 6.2f, 3f)) {
                    drawArc(
                        tint,
                        startAngle = -135f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = pt(12f - r, 18f - r),
                        size = Size(2 * r * u, 2 * r * u),
                        style = stroke,
                    )
                }
                dot(12f, 18f, 1.2f)
            }
            VIcon.SHIELD -> {
                val path = Path()
                path.moveTo(12f * u, 3f * u)
                path.lineTo(19f * u, 6f * u)
                path.lineTo(19f * u, 12f * u)
                path.curve(19f, 16.5f, 15.5f, 19.5f, 12f, 21f)
                path.curve(8.5f, 19.5f, 5f, 16.5f, 5f, 12f)
                path.lineTo(5f * u, 6f * u)
                path.close()
                drawPath(path, tint, style = stroke)
                poly(9f, 12f, 11.3f, 14.3f, 15.2f, 9.8f)
            }
            VIcon.PULSE -> poly(3f, 12f, 7.5f, 12f, 10f, 6.5f, 13.5f, 17.5f, 16f, 12f, 21f, 12f)
            VIcon.LOCK -> {
                box(5.5f, 10.5f, 13f, 9.5f, 2f)
                val path = Path()
                path.moveTo(8.5f * u, 10.5f * u)
                path.lineTo(8.5f * u, 8f * u)
                path.curve(8.5f, 3.4f, 15.5f, 3.4f, 15.5f, 8f)
                path.lineTo(15.5f * u, 10.5f * u)
                drawPath(path, tint, style = stroke)
            }
            VIcon.CODE -> {
                poly(8.5f, 7f, 3.5f, 12f, 8.5f, 17f)
                poly(15.5f, 7f, 20.5f, 12f, 15.5f, 17f)
                line(13.5f, 5f, 10.5f, 19f)
            }
            VIcon.DOTS -> {
                dot(6f, 12f, 1.4f)
                dot(12f, 12f, 1.4f)
                dot(18f, 12f, 1.4f)
            }
            VIcon.ALERT -> {
                poly(12f, 4f, 21f, 19.5f, 3f, 19.5f, close = true)
                line(12f, 10f, 12f, 14.5f)
                dot(12f, 17f, 0.9f)
            }
            VIcon.IMAGE -> {
                box(3.5f, 5f, 17f, 14f, 2f)
                poly(4f, 16.5f, 9f, 11.5f, 13f, 15.5f, 16f, 12.8f, 20f, 16.5f)
                ring(15.5f, 9f, 1.3f)
            }
            VIcon.RECORD -> {
                ring(12f, 12f, 8.5f)
                dot(12f, 12f, 4f)
            }
            VIcon.REFRESH -> {
                drawArc(
                    tint,
                    startAngle = -50f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = pt(4.5f, 4.5f),
                    size = Size(15f * u, 15f * u),
                    style = stroke,
                )
                poly(13.5f, 6.8f, 17.2f, 6.2f, 17.4f, 2.6f)
            }
            VIcon.LOGOUT -> {
                poly(10f, 4f, 5f, 4f, 5f, 20f, 10f, 20f)
                line(10f, 12f, 20f, 12f)
                poly(16.5f, 8.5f, 20f, 12f, 16.5f, 15.5f)
            }
            VIcon.SNOW -> {
                line(12f, 3f, 12f, 21f)
                line(4.2f, 7.5f, 19.8f, 16.5f)
                line(4.2f, 16.5f, 19.8f, 7.5f)
            }
            VIcon.CUBE -> {
                poly(12f, 3f, 20f, 7.5f, 20f, 16.5f, 12f, 21f, 4f, 16.5f, 4f, 7.5f, close = true)
                poly(4f, 7.5f, 12f, 12f, 20f, 7.5f)
                line(12f, 12f, 12f, 21f)
            }
            VIcon.LIST -> {
                for (y in listOf(7f, 12f, 17f)) {
                    line(8.5f, y, 20f, y)
                    dot(4.8f, y, 1.1f)
                }
            }
            VIcon.SLIDERS -> {
                line(4f, 7f, 20f, 7f)
                dot(15f, 7f, 2.3f)
                line(4f, 12f, 20f, 12f)
                dot(8.5f, 12f, 2.3f)
                line(4f, 17f, 20f, 17f)
                dot(13f, 17f, 2.3f)
            }
            VIcon.DROP -> {
                val path = Path()
                path.moveTo(12f * u, 3.5f * u)
                path.curve(12f, 3.5f, 6f, 10.5f, 6f, 14.5f)
                path.curve(6f, 18f, 8.7f, 20.5f, 12f, 20.5f)
                path.curve(15.3f, 20.5f, 18f, 18f, 18f, 14.5f)
                path.curve(18f, 10.5f, 12f, 3.5f, 12f, 3.5f)
                path.close()
                drawPath(path, tint, style = stroke)
            }
            VIcon.MAIL -> {
                box(3.5f, 6f, 17f, 12f, 2f)
                poly(4.2f, 7.6f, 12f, 13f, 19.8f, 7.6f)
            }
            VIcon.TRASH -> {
                line(5f, 7f, 19f, 7f)
                poly(7f, 7f, 8f, 20f, 16f, 20f, 17f, 7f)
                line(10f, 4f, 14f, 4f)
            }
            VIcon.FOLDER -> poly(3.5f, 6.5f, 3.5f, 19f, 20.5f, 19f, 20.5f, 9f, 12f, 9f, 10f, 6.5f, close = true)
            VIcon.MENU -> {
                line(4f, 7f, 20f, 7f)
                line(4f, 12f, 20f, 12f)
                line(4f, 17f, 20f, 17f)
            }
        }
    }
}
