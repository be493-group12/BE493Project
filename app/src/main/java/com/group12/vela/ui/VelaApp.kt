package com.group12.vela.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.group12.vela.core.AppGraph
import com.group12.vela.core.EventLog
import com.group12.vela.core.ProbePermissions
import com.group12.vela.guidance.BreastSide
import com.group12.vela.imaging.ProbeKind
import com.group12.vela.ui.auth.AuthScreen
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.dev.DeveloperScreen
import com.group12.vela.ui.home.OverviewScreen
import com.group12.vela.ui.info.MyInformationScreen
import com.group12.vela.ui.learn.HowToScanScreen
import com.group12.vela.ui.more.AppointmentsScreen
import com.group12.vela.ui.more.CareTeamScreen
import com.group12.vela.ui.more.HelpScreen
import com.group12.vela.ui.scan.GuidedScanFlow
import com.group12.vela.ui.scans.MyScansScreen
import com.group12.vela.ui.theme.VelaColors

/** The destinations in the side menu, in the order of the Figma design. */
enum class Screen(val label: String, val icon: VIcon) {
    OVERVIEW("Overview", VIcon.HOME),
    HOW_TO_SCAN("How to scan", VIcon.TARGET),
    MY_SCANS("My scans", VIcon.SCAN),
    MY_INFO("My information", VIcon.PERSON),
    CARE_TEAM("Care team", VIcon.CHAT),
    APPOINTMENTS("Appointments", VIcon.CALENDAR),
    HELP("Help center", VIcon.HELP),
    DEVELOPER("Developer options", VIcon.CODE),
}

/**
 * Top of the UI. Decides which of three things is on screen:
 *
 *   signed out          -> the sign-in card
 *   a scan is running   -> the guided scan (full screen, no menu)
 *   otherwise           -> the side menu plus the selected page
 */
@Composable
fun VelaApp() {
    val email by AppGraph.auth.currentEmail.collectAsState()
    val settings by AppGraph.settings.settings.collectAsState()
    var screen by remember { mutableStateOf(Screen.OVERVIEW) }
    var scanSide by remember { mutableStateOf<BreastSide?>(null) }

    ProbePermissionGate()

    // Signing out always returns to a clean state.
    LaunchedEffect(email) {
        if (email == null) {
            screen = Screen.OVERVIEW
            scanSide = null
        }
    }

    Box(Modifier.fillMaxSize().background(VelaColors.Background).safeDrawingPadding()) {
        val user = email
        val side = scanSide
        if (user == null) {
            AuthScreen(showDemoAccount = settings.devUnlocked)
        } else if (side != null) {
            GuidedScanFlow(
                initialSide = side,
                onExit = { scanSide = null },
                onOpenScans = {
                    scanSide = null
                    screen = Screen.MY_SCANS
                },
            )
        } else {
            val current = if (screen == Screen.DEVELOPER && !settings.devUnlocked) Screen.OVERVIEW else screen
            val userName = AppGraph.auth.displayName(user)
            BackHandler(enabled = current != Screen.OVERVIEW) { screen = Screen.OVERVIEW }
            Shell(
                screen = current,
                onNavigate = { screen = it },
                devUnlocked = settings.devUnlocked,
                userName = userName,
                onSignOut = { AppGraph.auth.signOut() },
            ) {
                when (current) {
                    Screen.OVERVIEW -> OverviewScreen(
                        userName = userName,
                        onStartScan = { scanSide = it },
                        onNavigate = { screen = it },
                    )
                    Screen.HOW_TO_SCAN -> HowToScanScreen(
                        onNavigate = { screen = it },
                        onStartScan = { scanSide = it },
                    )
                    Screen.MY_SCANS -> MyScansScreen(
                        onStartScan = { scanSide = it },
                        devUnlocked = settings.devUnlocked,
                    )
                    Screen.MY_INFO -> MyInformationScreen(onSignOut = { AppGraph.auth.signOut() })
                    Screen.CARE_TEAM -> CareTeamScreen()
                    Screen.APPOINTMENTS -> AppointmentsScreen()
                    Screen.HELP -> HelpScreen()
                    Screen.DEVELOPER -> DeveloperScreen()
                }
            }
        }
    }
}

/**
 * When the real probe is selected, asks once for the permissions its Wi-Fi link needs and then
 * tells [com.group12.vela.imaging.SdkStage] it may start the SDK. Nothing happens for the
 * simulated probe.
 */
@Composable
private fun ProbePermissionGate() {
    val context = LocalContext.current
    val probe by AppGraph.probes.active.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val summary = result.entries.joinToString { ProbePermissions.shortName(it.key) + "=" + it.value }
        EventLog.add("APP", "Permission answers: $summary")
        AppGraph.stage.onPermissionsSettled()
    }
    val kind = probe.kind
    LaunchedEffect(kind) {
        if (kind == ProbeKind.SONOSTAR) {
            val missing = ProbePermissions.missing(context)
            if (missing.isEmpty()) {
                AppGraph.stage.onPermissionsSettled()
            } else {
                launcher.launch(missing.toTypedArray())
            }
        }
    }
}
