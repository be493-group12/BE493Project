package com.group12.vela.ui.scans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.data.ScanSessionRecord
import com.group12.vela.guidance.BreastSide
import com.group12.vela.ui.components.ConfirmDialog
import com.group12.vela.ui.components.CoverageDial
import com.group12.vela.ui.components.EmptyState
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.IconTile
import com.group12.vela.ui.components.KeyValueRow
import com.group12.vela.ui.components.PageHeader
import com.group12.vela.ui.components.PrimaryButton
import com.group12.vela.ui.components.ProgressBar
import com.group12.vela.ui.components.ScreenScaffold
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.Tag
import com.group12.vela.ui.components.Tone
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.formatDateTime
import com.group12.vela.ui.components.formatDuration
import com.group12.vela.ui.components.formatPercent
import com.group12.vela.ui.home.suggestedSide
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

/**
 * "My scans": every guided scan saved on this tablet, newest first. Tap one to see its
 * coverage map. This screen is not in the Figma file yet; it follows the same card style.
 */
@Composable
fun MyScansScreen(
    onStartScan: (BreastSide) -> Unit,
    devUnlocked: Boolean,
) {
    val sessions by AppGraph.sessions.sessions.collectAsState()
    var openId by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<ScanSessionRecord?>(null) }

    ScreenScaffold { wide ->
        PageHeader(
            eyebrow = "Scan history",
            title = "My scans",
            subtitle = "Every guided scan saved on this tablet, newest first.",
            trailing = if (wide && sessions.isNotEmpty()) {
                { PrimaryButton("New scan", { onStartScan(suggestedSide(sessions)) }, leading = VIcon.PLUS) }
            } else {
                null
            },
        )
        Spacer(Modifier.height(22.dp))

        if (sessions.isEmpty()) {
            EmptyState(
                icon = VIcon.SCAN,
                title = "No scans yet",
                body = "Your guided scans appear here as soon as you finish one.",
                action = { PrimaryButton("Start guided scan", { onStartScan(BreastSide.LEFT) }, leading = VIcon.PLAY) },
            )
        } else {
            if (!wide) {
                PrimaryButton("New scan", { onStartScan(suggestedSide(sessions)) }, Modifier.fillMaxWidth(), leading = VIcon.PLUS)
                Spacer(Modifier.height(14.dp))
            }
            for (session in sessions) {
                ScanCard(
                    session = session,
                    open = session.id == openId,
                    wide = wide,
                    devUnlocked = devUnlocked,
                    onToggle = { openId = if (openId == session.id) null else session.id },
                    onRescan = { onStartScan(session.side) },
                    onDelete = { deleting = session },
                )
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Prototype: scans are stored on this tablet only. Sharing them with a care team is not connected yet.",
                style = VelaType.Tiny,
                color = VelaColors.Muted,
            )
        }
    }

    val target = deleting
    if (target != null) {
        ConfirmDialog(
            title = "Delete this scan?",
            body = "The ${target.side.label.lowercase()} scan from ${formatDateTime(target.startedAtMs)} and its recorded frames " +
                "will be removed from this tablet. This cannot be undone.",
            confirmText = "Delete scan",
            onConfirm = {
                target.recordingName?.let { AppGraph.recorder.delete(it) }
                AppGraph.sessions.delete(target.id)
                deleting = null
            },
            dismissText = "Keep it",
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun ScanCard(
    session: ScanSessionRecord,
    open: Boolean,
    wide: Boolean,
    devUnlocked: Boolean,
    onToggle: () -> Unit,
    onRescan: () -> Unit,
    onDelete: () -> Unit,
) {
    val covered = session.regions.count { it.done }
    VelaCard(Modifier.fillMaxWidth(), padding = 0.dp) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(VIcon.SCAN, size = 46.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(session.side.label, style = VelaType.BodyStrong, color = VelaColors.Ink)
                    Spacer(Modifier.width(10.dp))
                    Tag(if (session.complete) "Complete" else "Incomplete", if (session.complete) Tone.GOOD else Tone.WARN)
                }
                Text(
                    "${formatDateTime(session.startedAtMs)}  -  ${formatDuration(session.durationMs)}  -  " +
                        "$covered of ${session.regions.size} areas",
                    style = VelaType.Small,
                    color = VelaColors.Muted,
                )
                Spacer(Modifier.height(10.dp))
                ProgressBar(session.coverage, color = if (session.complete) VelaColors.Sage500 else VelaColors.Terracotta)
            }
            Spacer(Modifier.width(18.dp))
            Text(formatPercent(session.coverage), style = VelaType.Heading, color = VelaColors.Teal700)
            Spacer(Modifier.width(10.dp))
            VelaIcon(if (open) VIcon.CHEVRON_DOWN else VIcon.CHEVRON_RIGHT, size = 18.dp, tint = VelaColors.Muted)
        }

        if (open) {
            Hairline()
            val dial: @Composable (Modifier) -> Unit = { modifier ->
                CoverageDial(
                    side = session.side,
                    fractions = session.regions.map { it.fraction },
                    done = session.regions.map { it.done },
                    skipped = session.regions.map { false },
                    currentIndex = -1,
                    modifier = modifier,
                )
            }
            val details: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier) {
                    val missed = session.regions.filter { !it.done }
                    if (missed.isEmpty()) {
                        Text("Every area was covered.", style = VelaType.BodyStrong, color = VelaColors.Ink)
                    } else {
                        Text("Areas still to cover", style = VelaType.BodyStrong, color = VelaColors.Ink)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            missed.joinToString(", ") { "${it.title} (${formatPercent(it.fraction)})" },
                            style = VelaType.Small,
                            color = VelaColors.InkSoft,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    KeyValueRow("Scanned", formatDateTime(session.startedAtMs))
                    KeyValueRow("Time scanning", formatDuration(session.durationMs))
                    KeyValueRow("Coverage", formatPercent(session.coverage))
                    if (devUnlocked) {
                        val contact = session.regions.filter { it.meanContact > 0f }.map { it.meanContact }
                        KeyValueRow("Probe", session.probeName, valueColor = VelaColors.TerracottaDark)
                        KeyValueRow(
                            "Mean contact",
                            if (contact.isEmpty()) "-" else String.format(java.util.Locale.US, "%.2f", contact.average()),
                            valueColor = VelaColors.TerracottaDark,
                        )
                        KeyValueRow(
                            "Recording",
                            session.recordingName?.let { "$it (${session.framesSaved} frames)" } ?: "not recorded",
                            valueColor = VelaColors.TerracottaDark,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SmallButton("Scan this side again", onRescan, leading = VIcon.REFRESH, filled = true)
                        Spacer(Modifier.width(10.dp))
                        SmallButton("Delete", onDelete, leading = VIcon.TRASH)
                    }
                }
            }
            if (wide) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    dial(Modifier.size(280.dp))
                    Spacer(Modifier.width(24.dp))
                    details(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    dial(Modifier.size(260.dp))
                    Spacer(Modifier.height(16.dp))
                    details(Modifier.fillMaxWidth())
                }
            }
        }
    }
}
