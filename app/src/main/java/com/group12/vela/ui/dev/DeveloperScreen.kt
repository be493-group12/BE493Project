package com.group12.vela.ui.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.group12.vela.ui.components.Chip
import com.group12.vela.ui.components.Eyebrow
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

/** The pages of Developer options. Each one is its own file in this folder. */
private enum class DevTab(val label: String) {
    IMAGING("Imaging"),
    SDK("SDK"),
    ANALYSIS("Analysis"),
    GUIDANCE("Guidance"),
    RECORDINGS("Recordings"),
    IMU("IMU"),
    LOG("Log"),
}

/**
 * Developer options: direct access to the probe and the SDK behind the patient screens.
 *
 *   Imaging     live picture, gain / depth / dynamic range / mode, freeze, snapshot, record
 *   SDK         is the SDK loaded, is the probe talking, and a list of every SDK call to try
 *   Analysis    the numbers the guidance is built on (contact, motion, histogram, timing)
 *   Guidance    the thresholds that turn those numbers into prompts, and the simulator
 *   Recordings  saved frame sequences, with a frame-by-frame viewer
 *   IMU         orientation preview (simulated until the real sensor is wired in)
 *   Log         what the app and the SDK have been doing
 *
 * It appears in the side menu while Developer options are unlocked (always in debug builds).
 */
@Composable
fun DeveloperScreen() {
    var tab by remember { mutableStateOf(DevTab.IMAGING) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(VelaColors.Sidebar).padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VelaIcon(VIcon.CODE, size = 20.dp, tint = VelaColors.TerracottaDark)
                Spacer(Modifier.width(10.dp))
                Text("Developer options", style = VelaType.Title, color = VelaColors.Ink)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (t in DevTab.entries) {
                    Chip(t.label, selected = t == tab, onClick = { tab = t })
                }
            }
        }
        Hairline()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                DevTab.IMAGING -> ImagingTab()
                DevTab.SDK -> SdkTab()
                DevTab.ANALYSIS -> AnalysisTab()
                DevTab.GUIDANCE -> GuidanceTab()
                DevTab.RECORDINGS -> RecordingsTab()
                DevTab.IMU -> ImuTab()
                DevTab.LOG -> LogTab()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Small pieces shared by the tabs
// ---------------------------------------------------------------------------------------------

/** A titled card. */
@Composable
internal fun DevCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    VelaCard(modifier.fillMaxWidth(), padding = 18.dp) {
        Text(title, style = VelaType.Heading, color = VelaColors.Ink)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = VelaType.Small, color = VelaColors.Muted)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

/** A label with a row of choices under it; exactly one is selected. */
@Composable
internal fun ChoiceRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = VelaType.BodyStrong, color = VelaColors.Ink)
        if (hint != null) Text(hint, style = VelaType.Tiny, color = VelaColors.Muted)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { i, option ->
                Chip(option, selected = i == selectedIndex, onClick = { onSelect(i) })
            }
        }
    }
}

/** One number with its name, in the fixed-width font so columns of them line up. */
@Composable
internal fun Readout(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 4.dp)) {
        Eyebrow(label)
        Text(value, style = VelaType.Mono.copy(color = VelaColors.Ink))
    }
}
