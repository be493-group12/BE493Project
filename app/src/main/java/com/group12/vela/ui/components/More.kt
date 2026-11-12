package com.group12.vela.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

/**
 * Page container used by most screens. It scrolls vertically and tells the content whether
 * there is room for two columns ([wide] is true on a tablet in landscape, false on a phone).
 */
@Composable
fun ScreenScaffold(
    modifier: Modifier = Modifier,
    scroll: Boolean = true,
    content: @Composable ColumnScope.(wide: Boolean) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        val horizontal = if (wide) 36.dp else 18.dp
        val vertical = if (wide) 28.dp else 18.dp
        var m = Modifier.fillMaxSize()
        if (scroll) m = m.verticalScroll(rememberScrollState())
        Column(m.padding(horizontal = horizontal, vertical = vertical)) {
            content(wide)
        }
    }
}

/** Colour families for banners, tags and prompts. */
enum class Tone(val background: Color, val border: Color, val accent: Color) {
    GOOD(Color(0xFFE6F2EC), Color(0xFFC3DFD1), VelaColors.Success),
    WARN(VelaColors.TerracottaSoft, Color(0xFFEDC9BC), VelaColors.TerracottaDark),
    INFO(VelaColors.Sage50, VelaColors.Border, VelaColors.Teal700),
    DANGER(Color(0xFFF8E3DE), Color(0xFFE9B9AD), VelaColors.Danger),
}

/** Thin vertical rule between stats. */
@Composable
fun VDivider(height: Dp, modifier: Modifier = Modifier, color: Color = VelaColors.Border) {
    Box(modifier.width(1.dp).height(height).background(color))
}

/** Round badge with initials ("NA"). */
@Composable
fun Avatar(text: String, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(VelaColors.Sage100),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = VelaType.SmallStrong, color = VelaColors.Teal700, maxLines = 1)
    }
}

/** Initials for the avatar: "Ella Roty" -> "ER", "Name" -> "NA". */
fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

/** Round outlined button holding one icon, with an optional notification dot. */
@Composable
fun CircleIconButton(
    icon: VIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    dot: Boolean = false,
    tint: Color = VelaColors.Ink,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(VelaColors.Surface)
            .border(1.dp, VelaColors.Border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        VelaIcon(icon, size = size * 0.48f, tint = tint)
        if (dot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = size * 0.2f, end = size * 0.22f)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(VelaColors.Terracotta),
            )
        }
    }
}

/** Small rounded label such as "Complete" or "DEV". */
@Composable
fun Tag(text: String, tone: Tone, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tone.background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = VelaType.Tiny.copy(color = tone.accent),
        maxLines = 1,
    )
}

/** Selectable rounded chip. */
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(9.dp)
    val background = if (selected) VelaColors.Teal700 else VelaColors.Surface
    val border = if (selected) VelaColors.Teal700 else VelaColors.BorderStrong
    val color = when {
        selected -> Color.White
        enabled -> VelaColors.Ink
        else -> VelaColors.Muted
    }
    Text(
        text,
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = VelaType.SmallStrong,
        color = color,
        maxLines = 1,
    )
}

/** Compact outlined button for toolbars. */
@Composable
fun SmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: VIcon? = null,
    filled: Boolean = false,
    color: Color = VelaColors.Teal700,
) {
    val shape = RoundedCornerShape(9.dp)
    val background = when {
        !enabled -> VelaColors.Sage50
        filled -> color
        else -> VelaColors.Surface
    }
    val content = when {
        !enabled -> VelaColors.Muted
        filled -> Color.White
        else -> VelaColors.Ink
    }
    var m = modifier.height(38.dp).clip(shape).background(background)
    if (!filled) m = m.border(1.dp, VelaColors.BorderStrong, shape)
    Row(
        m.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            VelaIcon(leading, size = 15.dp, tint = content)
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = VelaType.SmallStrong, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tinted box with an icon, a title and a sentence or two. */
@Composable
fun Banner(
    tone: Tone,
    icon: VIcon,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tone.background)
            .border(1.dp, tone.border, shape)
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        VelaIcon(icon, size = 20.dp, tint = tone.accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = VelaType.BodyStrong, color = VelaColors.Ink)
            if (body != null) {
                Spacer(Modifier.height(3.dp))
                Text(body, style = VelaType.Small, color = VelaColors.InkSoft)
            }
        }
        if (action != null) {
            Spacer(Modifier.width(12.dp))
            action()
        }
    }
}

/** "Label ........ value" line used on status cards. */
@Composable
fun KeyValueRow(key: String, value: String, modifier: Modifier = Modifier, valueColor: Color = VelaColors.Ink) {
    Row(modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(key, style = VelaType.Small, color = VelaColors.Muted, modifier = Modifier.width(150.dp))
        Text(value, style = VelaType.Small.copy(color = valueColor), modifier = Modifier.weight(1f))
    }
}

/** Card heading with an optional line of explanation. */
@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier) {
        Text(title, style = VelaType.Heading, color = VelaColors.Ink)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = VelaType.Small, color = VelaColors.Muted)
        }
    }
}

/** A capital-letter label with a value under it ("CONNECTION / Connected"). */
@Composable
fun StatBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(10.dp))
        }
        Column {
            Text(label.uppercase(), style = VelaType.Eyebrow.copy(fontSize = VelaType.Tiny.fontSize), color = VelaColors.Muted)
            Text(value, style = VelaType.SmallStrong, color = VelaColors.Ink, maxLines = 1)
        }
    }
}

/** Small solid dot for "connected" style indicators. */
@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 9.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

/** A question with up to three answers, shown over the screen. */
@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String,
    onDismiss: () -> Unit,
    thirdText: String? = null,
    onThird: (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss) {
        VelaCard(Modifier.widthIn(max = 460.dp), padding = 24.dp) {
            Text(title, style = VelaType.Title, color = VelaColors.Ink)
            Spacer(Modifier.height(10.dp))
            Text(body, style = VelaType.Body, color = VelaColors.InkSoft)
            Spacer(Modifier.height(22.dp))
            PrimaryButton(confirmText, onConfirm, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            SecondaryButton(dismissText, onDismiss, Modifier.fillMaxWidth())
            if (thirdText != null && onThird != null) {
                Spacer(Modifier.height(6.dp))
                LinkButton(thirdText, onThird, Modifier.align(Alignment.CenterHorizontally), color = VelaColors.Danger)
            }
        }
    }
}

/** Placeholder shown when a list has nothing in it yet. */
@Composable
fun EmptyState(icon: VIcon, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    VelaCard(modifier.fillMaxWidth(), padding = 32.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(icon, size = 52.dp)
            Spacer(Modifier.height(16.dp))
            Text(title, style = VelaType.Heading, color = VelaColors.Ink)
            Spacer(Modifier.height(6.dp))
            Text(body, style = VelaType.Body, color = VelaColors.InkSoft)
            if (action != null) {
                Spacer(Modifier.height(18.dp))
                action()
            }
        }
    }
}
