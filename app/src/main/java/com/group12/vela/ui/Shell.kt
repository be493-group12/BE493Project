package com.group12.vela.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.group12.vela.ui.components.Avatar
import com.group12.vela.ui.components.CircleIconButton
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.Tag
import com.group12.vela.ui.components.Tone
import com.group12.vela.ui.components.UiOverlay
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.VelaLogo
import com.group12.vela.ui.components.initialsOf
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

private val MAIN_ITEMS = listOf(
    Screen.OVERVIEW,
    Screen.HOW_TO_SCAN,
    Screen.MY_SCANS,
    Screen.MY_INFO,
    Screen.CARE_TEAM,
    Screen.APPOINTMENTS,
)

/**
 * The frame around every signed-in page. On a tablet in landscape it is the side menu from the
 * Figma design; on a narrow screen (a phone, or a tablet held upright) the menu slides in from
 * a button instead, so the same app also runs on the small-phone emulator.
 */
@Composable
fun Shell(
    screen: Screen,
    onNavigate: (Screen) -> Unit,
    devUnlocked: Boolean,
    userName: String,
    onSignOut: () -> Unit,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        var drawerOpen by remember { mutableStateOf(false) }

        // The slide-in menu must be able to cover the SDK's own view (see UiOverlay).
        val menuCoversPage = !wide && drawerOpen
        DisposableEffect(menuCoversPage) {
            UiOverlay.open.value = menuCoversPage
            onDispose { UiOverlay.open.value = false }
        }

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Sidebar(screen, onNavigate, devUnlocked, userName, onSignOut, Modifier.width(236.dp).fillMaxHeight())
                Box(Modifier.width(1.dp).fillMaxHeight().background(VelaColors.Border))
                Box(Modifier.weight(1f).fillMaxHeight()) { content() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                CompactBar(title = screen.label, onMenu = { drawerOpen = true })
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            }
            if (drawerOpen) {
                BackHandler { drawerOpen = false }
                // Dimmed background: tapping it closes the menu.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x66000000))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { drawerOpen = false },
                        ),
                )
                Sidebar(
                    screen = screen,
                    onNavigate = {
                        drawerOpen = false
                        onNavigate(it)
                    },
                    devUnlocked = devUnlocked,
                    userName = userName,
                    onSignOut = onSignOut,
                    // The empty click handler stops taps on the menu from reaching the dimmed
                    // background behind it (which would close the menu).
                    modifier = Modifier
                        .width(268.dp)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                )
            }
        }
    }
}

@Composable
private fun CompactBar(title: String, onMenu: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(VelaColors.Sidebar)) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(VIcon.MENU, onMenu, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            VelaLogo(height = 20.dp)
            Spacer(Modifier.weight(1f))
            Text(title, style = VelaType.SmallStrong, color = VelaColors.InkSoft, maxLines = 1)
        }
        Hairline()
    }
}

@Composable
private fun Sidebar(
    screen: Screen,
    onNavigate: (Screen) -> Unit,
    devUnlocked: Boolean,
    userName: String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var accountMenuOpen by remember { mutableStateOf(false) }
    Column(modifier.background(VelaColors.Sidebar).padding(horizontal = 14.dp, vertical = 18.dp)) {
        VelaLogo(Modifier.padding(start = 10.dp, top = 4.dp, bottom = 24.dp), height = 26.dp)

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            for (item in MAIN_ITEMS) {
                NavItem(item, selected = item == screen, onClick = { onNavigate(item) })
            }
        }

        NavItem(Screen.HELP, selected = screen == Screen.HELP, onClick = { onNavigate(Screen.HELP) })
        if (devUnlocked) {
            NavItem(
                Screen.DEVELOPER,
                selected = screen == Screen.DEVELOPER,
                onClick = { onNavigate(Screen.DEVELOPER) },
                tag = "DEV",
            )
        }
        Spacer(Modifier.height(10.dp))
        Hairline()
        Spacer(Modifier.height(10.dp))

        if (accountMenuOpen) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        accountMenuOpen = false
                        onSignOut()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VelaIcon(VIcon.LOGOUT, size = 18.dp, tint = VelaColors.InkSoft)
                Spacer(Modifier.width(12.dp))
                Text("Sign out", style = VelaType.Body, color = VelaColors.InkSoft)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { accountMenuOpen = !accountMenuOpen }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(initialsOf(userName), size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(userName, style = VelaType.BodyStrong, color = VelaColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Patient account", style = VelaType.Tiny, color = VelaColors.Muted)
            }
            VelaIcon(VIcon.DOTS, size = 18.dp, tint = VelaColors.Muted)
        }
    }
}

@Composable
private fun NavItem(item: Screen, selected: Boolean, onClick: () -> Unit, tag: String? = null) {
    val shape = RoundedCornerShape(10.dp)
    var m = Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(shape)
    if (selected) m = m.background(VelaColors.Sage100)
    Row(
        m.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelaIcon(item.icon, size = 20.dp, tint = if (selected) VelaColors.Teal700 else VelaColors.InkSoft)
        Spacer(Modifier.width(13.dp))
        Text(
            item.label,
            modifier = Modifier.weight(1f),
            style = VelaType.Body.copy(
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) VelaColors.Teal800 else VelaColors.InkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (tag != null) Tag(tag, Tone.WARN)
    }
}
