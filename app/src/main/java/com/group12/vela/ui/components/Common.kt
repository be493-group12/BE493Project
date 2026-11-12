package com.group12.vela.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

// ---------------------------------------------------------------------------------------------
// Logo
// ---------------------------------------------------------------------------------------------

/** The Vela mark: three slanted terracotta bars (same geometry as the team's Compose login). */
@Composable
fun VelaMark(modifier: Modifier = Modifier, height: Dp = 26.dp, color: Color = VelaColors.Terracotta) {
    Canvas(modifier.size(width = height * 0.95f, height = height)) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.19f
        val slant = w * 0.07f
        // x position, top and bottom of each bar as fractions of the height
        val bars = listOf(
            Triple(0.18f, 0.28f, 0.72f),
            Triple(0.50f, 0.05f, 0.95f),
            Triple(0.82f, 0.14f, 0.86f),
        )
        for ((x, top, bottom) in bars) {
            drawLine(
                color = color,
                start = Offset(w * x + slant, h * top),
                end = Offset(w * x - slant, h * bottom),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun VelaLogo(modifier: Modifier = Modifier, height: Dp = 26.dp, textColor: Color = VelaColors.Ink) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        VelaMark(height = height)
        Spacer(Modifier.width(height * 0.36f))
        Text(
            "Vela",
            style = VelaType.Title.copy(fontSize = (height.value * 0.92f).sp, fontWeight = FontWeight.SemiBold),
            color = textColor,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Text helpers
// ---------------------------------------------------------------------------------------------

/** Small spaced-out capitals above a title ("PATIENT PROFILE"). */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = VelaColors.Muted) {
    Text(text.uppercase(), modifier = modifier, style = VelaType.Eyebrow, color = color)
}

@Composable
fun PageHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Eyebrow(eyebrow)
            Spacer(Modifier.height(8.dp))
            Text(title, style = VelaType.Display, color = VelaColors.Ink)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = VelaType.Body, color = VelaColors.InkSoft)
        }
        if (trailing != null) {
            Spacer(Modifier.width(16.dp))
            trailing()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Surfaces
// ---------------------------------------------------------------------------------------------

@Composable
fun VelaCard(
    modifier: Modifier = Modifier,
    padding: Dp = 22.dp,
    color: Color = VelaColors.Surface,
    borderColor: Color = VelaColors.Border,
    corner: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(color)
            .border(1.dp, borderColor, RoundedCornerShape(corner))
            .padding(padding),
        content = content,
    )
}

/** Thin horizontal rule. */
@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = VelaColors.Border) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/** Rounded square with an icon in it, used at the start of cards and rows. */
@Composable
fun IconTile(
    icon: VIcon,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    background: Color = VelaColors.Sage100,
    tint: Color = VelaColors.Teal700,
) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        VelaIcon(icon, size = size * 0.5f, tint = tint)
    }
}

/** Small rounded label with an optional coloured dot ("Probe connected & ready"). */
@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    background: Color = VelaColors.Surface,
    border: Color? = VelaColors.Border,
    textColor: Color = VelaColors.InkSoft,
) {
    var m = modifier.clip(CircleShape).background(background)
    if (border != null) m = m.border(1.dp, border, CircleShape)
    Row(m.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = VelaType.Small, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------------------------------------
// Buttons
// ---------------------------------------------------------------------------------------------

@Composable
private fun ButtonRow(
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    background: Color,
    border: Color?,
    height: Dp,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    var m = modifier.height(height).clip(shape).background(background)
    if (border != null) m = m.border(1.dp, border, shape)
    Row(
        modifier = m.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RowScope.ButtonContent(text: String, color: Color, leading: VIcon?, trailing: VIcon?) {
    if (leading != null) {
        VelaIcon(leading, size = 16.dp, tint = color)
        Spacer(Modifier.width(8.dp))
    }
    Text(text, style = VelaType.Button, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (trailing != null) {
        Spacer(Modifier.width(8.dp))
        VelaIcon(trailing, size = 16.dp, tint = color)
    }
}

/** Terracotta call-to-action. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: VIcon? = null,
    trailing: VIcon? = null,
    color: Color = VelaColors.Terracotta,
    height: Dp = 46.dp,
) {
    ButtonRow(modifier, enabled, onClick, if (enabled) color else VelaColors.BorderStrong, null, height) {
        ButtonContent(text, Color.White, leading, trailing)
    }
}

/** White outlined button. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: VIcon? = null,
    trailing: VIcon? = null,
    height: Dp = 46.dp,
) {
    val color = if (enabled) VelaColors.Ink else VelaColors.Muted
    ButtonRow(modifier, enabled, onClick, VelaColors.Surface, VelaColors.BorderStrong, height) {
        ButtonContent(text, color, leading, trailing)
    }
}

/** Text-only button. */
@Composable
fun LinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = VelaColors.Teal700,
) {
    Text(
        text,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 6.dp),
        style = VelaType.SmallStrong,
        color = color,
    )
}

/** Two or more options in one rounded track ("Inches | Centimetres"). */
@Composable
fun SegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(VelaColors.Sage50).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            var m = Modifier.clip(RoundedCornerShape(8.dp))
            if (selected) m = m.background(VelaColors.Surface).border(1.dp, VelaColors.Border, RoundedCornerShape(8.dp))
            Text(
                label,
                modifier = m.clickable { onSelect(index) }.padding(horizontal = 14.dp, vertical = 8.dp),
                style = if (selected) VelaType.SmallStrong else VelaType.Small,
                color = if (selected) VelaColors.Ink else VelaColors.InkSoft,
                maxLines = 1,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Inputs
// ---------------------------------------------------------------------------------------------

/** Labelled text field in the Figma style: label above, soft rounded box. */
@Composable
fun VelaTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    helper: String? = null,
    error: String? = null,
    suffix: String? = null,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        error != null -> VelaColors.Danger
        focused -> VelaColors.Teal700
        else -> VelaColors.Border
    }
    Column(modifier) {
        if (label.isNotEmpty()) {
            Text(label, style = VelaType.SmallStrong, color = VelaColors.Ink)
            if (helper != null) Text(helper, style = VelaType.Tiny, color = VelaColors.Muted)
            Spacer(Modifier.height(7.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            textStyle = VelaType.Body.copy(fontSize = 15.sp, color = VelaColors.Ink),
            singleLine = true,
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            cursorBrush = SolidColor(VelaColors.Teal700),
            decorationBox = { innerTextField ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VelaColors.Field)
                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(placeholder, style = VelaType.Body.copy(fontSize = 15.sp), color = VelaColors.Muted)
                        }
                        innerTextField()
                    }
                    if (suffix != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(suffix, style = VelaType.Small, color = VelaColors.Muted)
                    }
                }
            },
        )
        if (error != null) {
            Spacer(Modifier.height(5.dp))
            Text(error, style = VelaType.Tiny, color = VelaColors.Danger)
        }
    }
}

/** A title, an optional explanation, and a switch on the right. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = VelaType.BodyStrong, color = VelaColors.Ink)
            if (subtitle != null) Text(subtitle, style = VelaType.Small, color = VelaColors.Muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = VelaColors.Sage500,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = VelaColors.BorderStrong,
                uncheckedBorderColor = VelaColors.BorderStrong,
            ),
        )
    }
}

/** A slider with its name on the left and its current value on the right. */
@Composable
fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
    hint: String? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = VelaType.BodyStrong, color = VelaColors.Ink, modifier = Modifier.weight(1f))
            Text(valueText, style = VelaType.Mono, color = VelaColors.Teal700)
        }
        if (hint != null) Text(hint, style = VelaType.Tiny, color = VelaColors.Muted)
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = VelaColors.Teal700,
                activeTrackColor = VelaColors.Sage500,
                inactiveTrackColor = VelaColors.Sage100,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Progress
// ---------------------------------------------------------------------------------------------

@Composable
fun ProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = VelaColors.Sage500,
    track: Color = VelaColors.Sage100,
    height: Dp = 6.dp,
) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** Circular progress with content (usually a percentage) in the middle. */
@Composable
fun ProgressRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    diameter: Dp = 120.dp,
    thickness: Dp = 9.dp,
    color: Color = VelaColors.Sage500,
    track: Color = VelaColors.Sage100,
    content: @Composable () -> Unit = {},
) {
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(diameter)) {
            val strokePx = thickness.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(track, 0f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(strokePx))
            drawArc(
                color,
                startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(strokePx, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

/** Numbered circle used for steps ("1 Measure your underbust"). */
@Composable
fun StepBadge(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    background: Color = VelaColors.Sage500,
    textColor: Color = Color.White,
) {
    Box(modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(text, style = VelaType.SmallStrong, color = textColor)
    }
}
