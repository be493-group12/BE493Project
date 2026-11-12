package com.group12.vela.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.group12.vela.core.AppGraph
import com.group12.vela.imaging.UsFrame
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws one ultrasound frame, scaled to fit and centred on black.
 *
 * @param showRuler draw a depth ruler down the right edge (a tick every 10 mm) when the frame
 *                  knows its scale in millimetres per pixel.
 */
@Composable
fun UsImage(frame: UsFrame?, modifier: Modifier = Modifier, showRuler: Boolean = false) {
    Canvas(modifier) {
        drawRect(Color.Black)
        if (frame == null) return@Canvas
        val bitmap = frame.bitmap
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return@Canvas

        val scale = min(size.width / bitmap.width, size.height / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val left = (size.width - w) / 2f
        val top = (size.height - h) / 2f
        drawImage(
            image = bitmap.asImageBitmap(),
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bitmap.width, bitmap.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            filterQuality = FilterQuality.Low,
        )

        if (showRuler && frame.mmPerPixel > 0f) {
            val pxPerMm = scale / frame.mmPerPixel
            val depthMm = bitmap.height * frame.mmPerPixel
            val x = left + w - 2f
            var mm = 0
            while (mm <= depthMm) {
                val y = top + mm * pxPerMm
                val major = mm % 50 == 0
                drawLine(
                    color = Color(0xCCFFFFFF),
                    start = Offset(x - (if (major) 16f else 8f), y),
                    end = Offset(x, y),
                    strokeWidth = if (major) 2.5f else 1.5f,
                )
                mm += 10
            }
        }
    }
}

/** Draws a saved image (for example a recorded frame), scaled to fit and centred on black. */
@Composable
fun BitmapView(bitmap: Bitmap?, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Color.Black)
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return@Canvas
        val scale = min(size.width / bitmap.width, size.height / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        drawImage(
            image = bitmap.asImageBitmap(),
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bitmap.width, bitmap.height),
            dstOffset = IntOffset(((size.width - w) / 2f).roundToInt(), ((size.height - h) / 2f).roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            filterQuality = FilterQuality.Low,
        )
    }
}

/** Keeps the tablet from dimming while this is on screen (scanning needs both hands). */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * A number that runs from 0 to 1 every [periodMs] milliseconds and starts again, for simple
 * looping animations. Read it with `.value` inside a Canvas.
 */
@Composable
fun rememberLoop(periodMs: Int): State<Float> {
    val phase = remember { mutableStateOf(0f) }
    LaunchedEffect(periodMs) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val elapsedMs = (now - start) / 1_000_000L
            phase.value = (elapsedMs % periodMs).toFloat() / periodMs
        }
    }
    return phase
}

/**
 * True while one of Vela's own layers (the slide-in menu on a narrow screen) has to be drawn
 * above everything. The SDK view is an ordinary Android view lifted in front of Compose, so it
 * must step back behind the app for as long as this is set.
 */
object UiOverlay {
    val open = mutableStateOf(false)
}

/**
 * Reserves a rectangle on screen for the SonoStar SDK's own view and moves that view over it
 * (see imaging/SdkStage.kt). When this leaves the screen the SDK view goes back behind the app.
 */
@Composable
fun SdkStageSlot(modifier: Modifier = Modifier) {
    val stage = AppGraph.stage
    val covered = UiOverlay.open.value
    // left, top, width, height of the slot the last time it was laid out
    val last = remember { IntArray(4) }
    DisposableEffect(stage) {
        onDispose { stage.clearSlot() }
    }
    LaunchedEffect(covered) {
        if (covered) {
            stage.clearSlot()
        } else if (last[2] > 0 && last[3] > 0) {
            stage.setSlot(last[0], last[1], last[2], last[3])
        }
    }
    Canvas(
        modifier.onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInRoot()
            last[0] = bounds.left.roundToInt()
            last[1] = bounds.top.roundToInt()
            last[2] = bounds.width.roundToInt()
            last[3] = bounds.height.roundToInt()
            if (!UiOverlay.open.value) stage.setSlot(last[0], last[1], last[2], last[3])
        },
    ) {
        drawRect(Color.Black)
    }
}
