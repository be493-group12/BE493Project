package com.group12.vela.ui.dev

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.imaging.RecordingInfo
import com.group12.vela.ui.components.BitmapView
import com.group12.vela.ui.components.ConfirmDialog
import com.group12.vela.ui.components.EmptyState
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.LabeledSlider
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.formatBytes
import com.group12.vela.ui.components.formatDateTime
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Saved frame sequences. Each recording is a folder of numbered pictures plus frames.csv, which
 * has one row per picture: time, probe settings, contact, motion and (when an IMU is on) the
 * orientation quaternion. That file is what a reconstruction or AI step would read later.
 */
@Composable
internal fun RecordingsTab() {
    val settings by AppGraph.settings.settings.collectAsState()
    val recorder by AppGraph.recorder.state.collectAsState()
    var recordings by remember { mutableStateOf<List<RecordingInfo>>(emptyList()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload, recorder.recording) {
        recordings = withContext(Dispatchers.IO) { AppGraph.recorder.list() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        DevCard("Record now", subtitle = "Saves what the probe is showing, whichever screen you go to next.") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallButton(
                    text = if (recorder.recording) "Stop" else "Start recording",
                    onClick = {
                        if (recorder.recording) AppGraph.recorder.stop()
                        else AppGraph.recorder.start("dev", settings.recordFormat, settings.recordFps)
                    },
                    leading = VIcon.RECORD,
                    filled = true,
                    color = if (recorder.recording) VelaColors.Danger else VelaColors.Teal700,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    if (recorder.recording) "${recorder.name}: ${recorder.frames} frames saved, ${recorder.dropped} skipped"
                    else "${settings.recordFormat.label}, up to ${settings.recordFps} frames a second (change on the Guidance tab)",
                    style = VelaType.Small,
                    color = VelaColors.InkSoft,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("Folder on the tablet:", style = VelaType.Tiny, color = VelaColors.Muted)
            Text(AppGraph.recorder.root().absolutePath, style = VelaType.Mono.copy(color = VelaColors.InkSoft))
            Text(
                "To copy recordings to the Mac: in Android Studio open View > Tool Windows > Device Explorer, browse to that folder, right-click it and choose Save As.",
                style = VelaType.Tiny,
                color = VelaColors.Muted,
            )
        }
        Spacer(Modifier.height(14.dp))

        val open = selected
        if (open != null) {
            FrameBrowser(open, onClose = { selected = null })
            Spacer(Modifier.height(14.dp))
        }

        DevCard("Saved recordings", subtitle = "${recordings.size} on this tablet") {
            if (recordings.isEmpty()) {
                EmptyState(VIcon.FOLDER, "Nothing recorded yet", "Start a recording above, or complete a guided scan with recording turned on.")
            }
            recordings.forEachIndexed { i, rec ->
                if (i > 0) Hairline()
                Row(
                    Modifier.fillMaxWidth().clickable { selected = rec.name }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(rec.name, style = VelaType.BodyStrong, color = if (rec.name == selected) VelaColors.Sage500 else VelaColors.Ink)
                        Text(
                            "${rec.frames} frames  ·  ${formatBytes(rec.bytes)}  ·  ${formatDateTime(rec.modifiedMs)}",
                            style = VelaType.Tiny,
                            color = VelaColors.Muted,
                        )
                    }
                    SmallButton("View", { selected = rec.name })
                    Spacer(Modifier.width(8.dp))
                    SmallButton(
                        "Delete",
                        { toDelete = rec.name },
                        enabled = !(recorder.recording && recorder.name == rec.name),
                        leading = VIcon.TRASH,
                        color = VelaColors.Danger,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    val deleting = toDelete
    if (deleting != null) {
        ConfirmDialog(
            title = "Delete this recording?",
            body = "$deleting and all of its frames will be removed from the tablet. This cannot be undone.",
            confirmText = "Delete",
            onConfirm = {
                AppGraph.recorder.delete(deleting)
                if (selected == deleting) selected = null
                toDelete = null
                reload++
            },
            dismissText = "Cancel",
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
private fun FrameBrowser(name: String, onClose: () -> Unit) {
    var files by remember(name) { mutableStateOf<List<File>>(emptyList()) }
    var index by remember(name) { mutableStateOf(0) }
    var bitmap by remember(name) { mutableStateOf<Bitmap?>(null) }
    var playing by remember(name) { mutableStateOf(false) }

    LaunchedEffect(name) {
        files = withContext(Dispatchers.IO) { AppGraph.recorder.frameFiles(name) }
    }
    LaunchedEffect(name, index, files.size) {
        val file = files.getOrNull(index)
        bitmap = if (file == null) null else withContext(Dispatchers.IO) { AppGraph.recorder.loadFrame(file) }
    }
    LaunchedEffect(playing, files.size) {
        while (playing && files.size > 1) {
            delay(150)
            index = (index + 1) % files.size
        }
    }

    DevCard(name, subtitle = if (files.isEmpty()) "No frames in this recording." else "Frame ${index + 1} of ${files.size}") {
        Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
            BitmapView(bitmap, Modifier.fillMaxSize())
        }
        if (files.size > 1) {
            LabeledSlider(
                label = "Frame",
                valueText = files[index.coerceIn(0, files.size - 1)].name,
                value = index.toFloat(),
                onValueChange = {
                    playing = false
                    index = it.roundToInt().coerceIn(0, files.size - 1)
                },
                valueRange = 0f..(files.size - 1).toFloat(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton(
                if (playing) "Pause" else "Play",
                { playing = !playing },
                enabled = files.size > 1,
                leading = if (playing) VIcon.PAUSE else VIcon.PLAY,
                filled = true,
            )
            SmallButton("Previous", { playing = false; if (index > 0) index-- }, enabled = index > 0)
            SmallButton("Next", { playing = false; if (index < files.size - 1) index++ }, enabled = index < files.size - 1)
            SmallButton("Close", onClose)
        }
    }
}
