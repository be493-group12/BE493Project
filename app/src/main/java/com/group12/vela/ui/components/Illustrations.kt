package com.group12.vela.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.group12.vela.ui.theme.VelaColors

/**
 * Draws the Vela One probe (the white handheld scanner from the Figma screens).
 *
 * @param tip      where the scanning face touches the skin
 * @param length   overall length in pixels
 * @param angleDeg 0 = standing straight up from [tip]; positive leans clockwise
 */
fun DrawScope.drawProbe(tip: Offset, length: Float, angleDeg: Float, alpha: Float = 1f) {
    rotate(degrees = angleDeg, pivot = tip) {
        val bodyW = length * 0.34f
        val headW = length * 0.46f
        val headH = length * 0.17f
        val bodyH = length - headH * 0.6f
        val bodyLeft = tip.x - bodyW / 2f
        val bodyTop = tip.y - length
        val round = CornerRadius(bodyW / 2f, bodyW / 2f)

        // soft shadow, then the handle
        drawRoundRect(
            color = Color(0x40000000),
            topLeft = Offset(bodyLeft + length * 0.035f, bodyTop + length * 0.035f),
            size = Size(bodyW, bodyH),
            cornerRadius = round,
            alpha = alpha,
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFFDDE3E0), Color.White, Color(0xFFCBD3CF)),
                startX = bodyLeft,
                endX = bodyLeft + bodyW,
            ),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = round,
            alpha = alpha,
        )
        // the wider scanning face
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE2E7E4), Color(0xFFA9B3AF)),
                startY = tip.y - headH,
                endY = tip.y,
            ),
            topLeft = Offset(tip.x - headW / 2f, tip.y - headH),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headH * 0.38f, headH * 0.38f),
            alpha = alpha,
        )
        // the three-bar Vela mark on the handle
        val markY = bodyTop + bodyH * 0.44f
        val barGap = bodyW * 0.17f
        val barHeight = length * 0.075f
        for (i in -1..1) {
            val x = tip.x + i * barGap
            val half = barHeight * (if (i == 0) 0.5f else 0.34f)
            drawLine(
                color = Color(0xFF8D9A96),
                start = Offset(x + barHeight * 0.09f, markY - half),
                end = Offset(x - barHeight * 0.09f, markY + half),
                strokeWidth = bodyW * 0.075f,
                cap = StrokeCap.Round,
                alpha = alpha,
            )
        }
        // status light near the top
        drawCircle(
            color = VelaColors.Mint,
            radius = length * 0.02f,
            center = Offset(tip.x, bodyTop + bodyW * 0.5f),
            alpha = alpha,
        )
    }
}

/** Faint square grid, used behind the hero illustration. */
fun DrawScope.drawFaintGrid(step: Float, color: Color) {
    if (step <= 1f) return
    var x = 0f
    while (x <= size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}
