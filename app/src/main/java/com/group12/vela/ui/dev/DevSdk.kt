package com.group12.vela.ui.dev

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.core.EventLog
import com.group12.vela.core.ProbePermissions
import com.group12.vela.imaging.ProbeKind
import com.group12.vela.imaging.SonoStarSdk
import com.group12.vela.ui.components.Banner
import com.group12.vela.ui.components.KeyValueRow
import com.group12.vela.ui.components.SmallButton
import com.group12.vela.ui.components.Tone
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaTextField
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.util.Locale

/**
 * Is the SDK there, is the probe talking, and a list of every public SDK function with a
 * "Call" button so any of them can be tried without writing code.
 */
@Composable
internal fun SdkTab() {
    val context = LocalContext.current
    val probe by AppGraph.probes.active.collectAsState()
    val stage by AppGraph.stage.status.collectAsState()
    val rates by AppGraph.probes.sonostar.callbackRates.collectAsState()

    val present = SonoStarSdk.isPresent
    val missingClasses = remember { SonoStarSdk.missingClasses() }
    var missingPermissions by remember { mutableStateOf(ProbePermissions.missing(context)) }
    var wifi by remember { mutableStateOf(ProbePermissions.currentWifiName(context)) }
    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        missingPermissions = ProbePermissions.missing(context)
        wifi = ProbePermissions.currentWifiName(context)
        AppGraph.stage.onPermissionsSettled()
    }

    val api = remember { SonoStarSdk.describeApi() }
    var filter by remember { mutableStateOf("") }
    val shown = remember(filter, api) {
        val f = filter.trim()
        if (f.isEmpty()) api else api.filter { it.name.contains(f, ignoreCase = true) || it.owner.contains(f, ignoreCase = true) }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!present) {
            item {
                Banner(
                    tone = Tone.WARN,
                    icon = VIcon.ALERT,
                    title = "The SonoStar SDK is not in this build",
                    body = "The app is running on the simulated probe. To use the real one:\n" +
                        "1. Open the vendor's WirelessUSDemo project and find app/libs.\n" +
                        "2. Copy every .aar and .jar from there into this project's app/libs folder.\n" +
                        "3. In Android Studio choose File > Sync Project with Gradle Files, then Run.\n" +
                        "The README in the project folder has the full steps.",
                )
            }
        }
        item {
            DevCard("Status") {
                KeyValueRow("SDK in the app", if (present) "Yes" else "No")
                if (missingClasses.isNotEmpty()) {
                    Text("Classes not found:", style = VelaType.Small, color = VelaColors.InkSoft)
                    for (c in missingClasses) Text(c, style = VelaType.Mono.copy(color = VelaColors.Danger))
                    Spacer(Modifier.height(6.dp))
                }
                KeyValueRow("Probe in use", probe.kind.label)
                KeyValueRow("SDK screen", stage.note)
                KeyValueRow("SDK screen attached", if (stage.fragmentAttached) "Yes" else "No")
                KeyValueRow("Listening for frames", if (AppGraph.probes.sonostar.isCallbackRegistered) "Yes" else "No")
                KeyValueRow(
                    "Frames arriving",
                    String.format(Locale.US, "display %.0f fps, raw %.0f fps", rates.first, rates.second),
                )
                KeyValueRow("Tablet Wi-Fi", wifi ?: "Unknown (needs location permission)")
                Text(
                    "The probe makes its own Wi-Fi network. Join it in the tablet's Wi-Fi settings (the password is on the probe's label or in its manual) before expecting a picture.",
                    style = VelaType.Tiny,
                    color = VelaColors.Muted,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton(
                        "Restart SDK screen",
                        { AppGraph.stage.restart() },
                        enabled = present && probe.kind == ProbeKind.SONOSTAR,
                        leading = VIcon.REFRESH,
                    )
                    SmallButton("Refresh", {
                        missingPermissions = ProbePermissions.missing(context)
                        wifi = ProbePermissions.currentWifiName(context)
                    })
                }
            }
        }
        item {
            DevCard(
                "Probe Wi-Fi password",
                subtitle = "The SDK can work out a probe's Wi-Fi password from its network name (USUtil.getProbePassWord).",
            ) {
                var ssid by remember { mutableStateOf(wifi.orEmpty()) }
                var answer by remember { mutableStateOf<String?>(null) }
                VelaTextField(
                    "Probe network name",
                    ssid,
                    { ssid = it },
                    placeholder = "exactly as shown in Wi-Fi settings, for example: SL-6C A0012345",
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallButton("Get password", {
                        val r = SonoStarSdk.callUtil("getProbePassWord", ssid.trim())
                        answer = when {
                            !r.ok -> "Could not ask the SDK: ${r.error}"
                            r.value == null -> "The SDK does not recognise that name as a probe network."
                            else -> "Password: ${r.value}"
                        }
                    }, enabled = present && ssid.isNotBlank(), filled = true)
                    Spacer(Modifier.width(10.dp))
                    val shownAnswer = answer
                    if (shownAnswer != null) Text(shownAnswer, style = VelaType.Mono.copy(color = VelaColors.Ink))
                }
            }
        }
        item {
            DevCard("Permissions", subtitle = "Android will not let an app talk to a Wi-Fi device nearby without these.") {
                if (missingPermissions.isEmpty()) {
                    Text("All granted.", style = VelaType.Body, color = VelaColors.Success)
                } else {
                    for (p in missingPermissions) {
                        Text("Missing: ${ProbePermissions.shortName(p)}", style = VelaType.Mono.copy(color = VelaColors.Danger))
                    }
                    Spacer(Modifier.height(10.dp))
                    SmallButton("Ask for permissions", { askPermissions.launch(missingPermissions.toTypedArray()) }, filled = true)
                }
            }
        }
        item {
            DevCard(
                "SDK functions",
                subtitle = if (api.isEmpty()) {
                    "Nothing to list until the SDK is added to app/libs."
                } else {
                    "${api.size} public functions and constants found in the SDK. Type the arguments and press Call; the result also goes to the Log tab."
                },
            ) {
                if (api.isNotEmpty()) {
                    VelaTextField("Search", filter, { filter = it }, placeholder = "for example: gain")
                }
            }
        }
        items(shown, key = { it.owner + "." + it.signature }) { member -> ApiRow(member) }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ApiRow(member: SonoStarSdk.ApiMember) {
    val args = remember(member) { mutableStateListOf<String>().apply { repeat(member.parameterTypes.size) { add("") } } }
    var result by remember(member) { mutableStateOf<String?>(null) }

    VelaCard(Modifier.fillMaxWidth(), padding = 14.dp) {
        Text(member.owner, style = VelaType.Tiny, color = VelaColors.Muted)
        Text(member.signature, style = VelaType.Mono.copy(color = VelaColors.Ink))
        if (!member.isField) {
            for (i in member.parameterTypes.indices) {
                Spacer(Modifier.height(6.dp))
                VelaTextField(
                    label = "Argument ${i + 1}: ${member.parameterTypes[i].simpleName}",
                    value = args[i],
                    onValueChange = { args[i] = it },
                    placeholder = member.parameterHint(i),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallButton("Call", {
                    val r = SonoStarSdk.invoke(member, args.toList())
                    result = r.toString()
                    EventLog.add("SDK", "${member.name}(${args.joinToString(", ")}) $r")
                }, filled = true)
                Spacer(Modifier.width(10.dp))
                val shownResult = result
                if (shownResult != null) {
                    Text(
                        shownResult,
                        style = VelaType.Mono.copy(color = if (shownResult.startsWith("OK")) VelaColors.Success else VelaColors.Danger),
                    )
                }
            }
        }
    }
}
