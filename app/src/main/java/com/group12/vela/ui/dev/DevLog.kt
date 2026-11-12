package com.group12.vela.ui.dev

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.core.EventLog
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the app and the SDK have been doing, newest first: probe connects and disconnects, every
 * SDK call made from these pages, recordings, errors. The same lines go to Logcat in Android
 * Studio under the tag "Vela".
 */
@Composable
internal fun LogTab() {
    val entries by EventLog.entries.collectAsState()
    val clock = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }
    val newestFirst = remember(entries) { entries.asReversed() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${entries.size} entries", style = VelaType.Small, color = VelaColors.Muted, modifier = Modifier.weight(1f))
            SmallButton("Read settings back from probe", { AppGraph.probes.active.value.refreshParams() }, leading = VIcon.REFRESH)
            SmallButton("Clear", { EventLog.clear() }, leading = VIcon.TRASH)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            if (newestFirst.isEmpty()) {
                item { Text("Nothing logged yet.", style = VelaType.Body, color = VelaColors.Muted) }
            }
            items(newestFirst) { entry ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(clock.format(Date(entry.timeMs)), style = VelaType.Mono.copy(color = VelaColors.Muted))
                    Spacer(Modifier.width(10.dp))
                    Text(entry.tag, style = VelaType.Mono.copy(color = VelaColors.TerracottaDark), modifier = Modifier.width(64.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(entry.message, style = VelaType.Mono.copy(color = VelaColors.Ink), modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
