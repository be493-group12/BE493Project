package com.group12.vela.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.ui.components.Avatar
import com.group12.vela.ui.components.EmptyState
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.IconTile
import com.group12.vela.ui.components.PageHeader
import com.group12.vela.ui.components.PrimaryButton
import com.group12.vela.ui.components.ScreenScaffold
import com.group12.vela.ui.components.SectionTitle
import com.group12.vela.ui.components.StepBadge
import com.group12.vela.ui.components.Tag
import com.group12.vela.ui.components.Tone
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.formatDateTime
import com.group12.vela.ui.home.suggestedSide
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

// These three pages are in the Figma side menu but have no Figma screens yet. They are built in
// the same style with placeholder content, each clearly marked, so the menu is complete and the
// team has a starting point to design against.

private const val PROTOTYPE_NOTE =
    "Prototype: this page shows sample content. It is not connected to a clinic system yet."

// ---------------------------------------------------------------------------------------------
// Care team
// ---------------------------------------------------------------------------------------------

@Composable
fun CareTeamScreen() {
    ScreenScaffold { wide ->
        PageHeader(
            eyebrow = "Your care team",
            title = "Care team",
            subtitle = "The people who review your scans and answer your questions.",
        )
        Spacer(Modifier.height(22.dp))

        val members: @Composable (Modifier) -> Unit = { modifier ->
            VelaCard(modifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Who reviews your scans", Modifier.weight(1f))
                    Tag("Sample", Tone.INFO)
                }
                Spacer(Modifier.height(16.dp))
                MemberRow("Dr. Chen", "Reviewing radiologist", "Reads every scan you send, whatever the app shows.")
                Spacer(Modifier.height(12.dp))
                Hairline()
                Spacer(Modifier.height(12.dp))
                MemberRow("Care coordinator", "Your first point of contact", "Helps with scanning questions and scheduling.")
                Spacer(Modifier.height(18.dp))
                PrimaryButton("Message your care team", onClick = {}, enabled = false, leading = VIcon.MAIL)
                Spacer(Modifier.height(8.dp))
                Text("Messaging is not connected in this prototype.", style = VelaType.Tiny, color = VelaColors.Muted)
            }
        }
        val process: @Composable (Modifier) -> Unit = { modifier ->
            VelaCard(modifier) {
                SectionTitle("What happens after a scan")
                Spacer(Modifier.height(16.dp))
                ProcessRow("1", "You scan at home", "The app guides you until every area is covered.")
                ProcessRow("2", "Your care team reviews it", "A clinician looks at the full set of images. Incomplete scans are flagged to them.")
                ProcessRow("3", "You hear back", "Your care team contacts you if anything needs a closer look or a visit.")
            }
        }

        if (wide) {
            Row(verticalAlignment = Alignment.Top) {
                members(Modifier.weight(1f))
                Spacer(Modifier.width(20.dp))
                process(Modifier.weight(1f))
            }
        } else {
            members(Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            process(Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(16.dp))
        Text(PROTOTYPE_NOTE, style = VelaType.Tiny, color = VelaColors.Muted)
    }
}

@Composable
private fun MemberRow(name: String, role: String, note: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(name.filter { it.isLetter() }.take(2).uppercase(), size = 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = VelaType.BodyStrong, color = VelaColors.Ink)
            Text(role, style = VelaType.Small, color = VelaColors.InkSoft)
            Text(note, style = VelaType.Tiny, color = VelaColors.Muted)
        }
    }
}

@Composable
private fun ProcessRow(number: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        StepBadge(number)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = VelaType.BodyStrong, color = VelaColors.Ink)
            Text(body, style = VelaType.Small, color = VelaColors.InkSoft)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Appointments
// ---------------------------------------------------------------------------------------------

/** Sample interval between home scans of the same side, in days. A clinic would set this. */
private const val SCAN_INTERVAL_DAYS = 30L

@Composable
fun AppointmentsScreen() {
    val sessions by AppGraph.sessions.sessions.collectAsState()
    val side = suggestedSide(sessions)
    val lastComplete = sessions.firstOrNull { it.complete && it.side == side }

    ScreenScaffold { _ ->
        PageHeader(
            eyebrow = "Schedule",
            title = "Appointments",
            subtitle = "Your home-scan schedule and visits with your care team.",
        )
        Spacer(Modifier.height(22.dp))

        VelaCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(VIcon.CALENDAR, size = 46.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Next home scan: ${side.label.lowercase()}", style = VelaType.BodyStrong, color = VelaColors.Ink)
                        Spacer(Modifier.width(10.dp))
                        Tag("Sample schedule", Tone.INFO)
                    }
                    val line = if (lastComplete == null) {
                        "Due now. You have not completed a scan of this side yet."
                    } else {
                        val dueMs = lastComplete.startedAtMs + SCAN_INTERVAL_DAYS * 24L * 60L * 60L * 1000L
                        val days = (dueMs - System.currentTimeMillis()) / (24L * 60L * 60L * 1000L)
                        val last = formatDateTime(lastComplete.startedAtMs)
                        if (days <= 0L) "Due now. Last complete scan: $last." else "Due in $days days. Last complete scan: $last."
                    }
                    Text(line, style = VelaType.Small, color = VelaColors.Muted)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        EmptyState(
            icon = VIcon.CALENDAR,
            title = "No visits booked",
            body = "Clinic visits will be listed here. Booking is not connected in this prototype.",
        )
        Spacer(Modifier.height(16.dp))
        Text(PROTOTYPE_NOTE, style = VelaType.Tiny, color = VelaColors.Muted)
    }
}

// ---------------------------------------------------------------------------------------------
// Help center
// ---------------------------------------------------------------------------------------------

private class Faq(val question: String, val answer: String)

private val FAQS = listOf(
    Faq(
        "How do I connect the probe?",
        "Switch the probe on and wait for its light. Open the tablet's Wi-Fi settings and join the network named on the " +
            "probe's label. Come back to Vela: the Overview page shows \"Probe connected & ready\" once images are arriving.",
    ),
    Faq(
        "Why does it say \"Place the probe on your skin\"?",
        "The picture from the probe is mostly empty, which means the probe is in the air or does not have enough gel under it. " +
            "Add gel and rest the probe flat with light, even pressure.",
    ),
    Faq(
        "Why does it say \"Slow down\" or \"Keep gliding\"?",
        "The app watches how quickly the picture changes. Moving too fast can skip tissue; holding still does not cover new " +
            "ground. Aim for a slow, steady glide along each line.",
    ),
    Faq(
        "What does coverage mean?",
        "Coverage is how much of the guided routine you have completed with good contact at a steady pace. An area only fills " +
            "in while both of those are true. A scan can only be finished as complete when every area is filled.",
    ),
    Faq(
        "Why can I not see the ultrasound picture?",
        "During a home scan Vela shows guidance rather than the raw picture, so that it cannot be misread. " +
            "Your care team reviews the full set of images.",
    ),
    Faq(
        "Is my information private?",
        "In this prototype your scans and profile are stored only on this tablet, inside the app's private storage, " +
            "and are excluded from device backup.",
    ),
    Faq(
        "How do I look after the probe?",
        "Wipe the gel off with a soft dry cloth after every scan and follow the cleaning instructions that came with the probe. " +
            "Charge it before your next scan.",
    ),
)

@Composable
fun HelpScreen() {
    val context = LocalContext.current
    val settings by AppGraph.settings.settings.collectAsState()
    var openIndex by remember { mutableStateOf(-1) }
    var versionTaps by remember { mutableStateOf(0) }
    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (t: Throwable) {
            "?"
        }
    }

    ScreenScaffold { _ ->
        PageHeader(
            eyebrow = "Support",
            title = "Help center",
            subtitle = "Answers to common questions about scanning at home.",
        )
        Spacer(Modifier.height(22.dp))

        VelaCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            FAQS.forEachIndexed { index, faq ->
                if (index > 0) Hairline()
                val open = index == openIndex
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { openIndex = if (open) -1 else index }
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(faq.question, style = VelaType.BodyStrong, color = VelaColors.Ink, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        VelaIcon(if (open) VIcon.CHEVRON_DOWN else VIcon.CHEVRON_RIGHT, size = 18.dp, tint = VelaColors.Muted)
                    }
                    if (open) {
                        Spacer(Modifier.height(8.dp))
                        Text(faq.answer, style = VelaType.Body, color = VelaColors.InkSoft)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        VelaCard(Modifier.fillMaxWidth()) {
            SectionTitle("About Vela")
            Spacer(Modifier.height(8.dp))
            Text(
                "Vela is a student prototype from UB Biomedical Engineering (BE 493, Group 12). It guides a home ultrasound " +
                    "scan and records it for review. It is not a medical device and it does not diagnose anything.",
                style = VelaType.Body,
                color = VelaColors.InkSoft,
            )
            Spacer(Modifier.height(12.dp))
            // Tapping the version seven times shows or hides Developer options, the same trick
            // Android's own settings use. Debug builds start with them already visible.
            Text(
                "Version $version",
                modifier = Modifier
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        versionTaps++
                        if (versionTaps >= 7) {
                            versionTaps = 0
                            AppGraph.settings.update { it.copy(devUnlocked = !it.devUnlocked) }
                        }
                    }
                    .padding(vertical = 6.dp),
                style = VelaType.Small,
                color = VelaColors.Muted,
            )
            if (settings.devUnlocked) {
                Text(
                    "Developer options are on (see the side menu). Tap the version 7 times to hide them.",
                    style = VelaType.Tiny,
                    color = VelaColors.TerracottaDark,
                )
            }
        }
    }
}
