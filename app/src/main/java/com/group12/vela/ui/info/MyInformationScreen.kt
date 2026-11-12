package com.group12.vela.ui.info

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.data.BraSizing
import com.group12.vela.data.LengthUnit
import com.group12.vela.data.PatientProfile
import com.group12.vela.ui.components.Eyebrow
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.IconTile
import com.group12.vela.ui.components.LinkButton
import com.group12.vela.ui.components.PageHeader
import com.group12.vela.ui.components.PrimaryButton
import com.group12.vela.ui.components.ScreenScaffold
import com.group12.vela.ui.components.SecondaryButton
import com.group12.vela.ui.components.SegmentedToggle
import com.group12.vela.ui.components.StepBadge
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.VelaTextField
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType
import java.util.Locale

/** "My information" from the Figma design: the bra-size form and the measurement guide. */
@Composable
fun MyInformationScreen(onSignOut: () -> Unit) {
    val saved by AppGraph.profile.profile.collectAsState()
    val settings by AppGraph.settings.settings.collectAsState()
    val focus = LocalFocusManager.current

    // What is typed in the form. It starts from (and returns to) what is saved.
    var unit by remember(saved) { mutableStateOf(saved.unit) }
    var underbust by remember(saved) { mutableStateOf(saved.underbust) }
    var bust by remember(saved) { mutableStateOf(saved.bust) }
    var braSize by remember(saved) { mutableStateOf(saved.braSize) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var justSaved by remember { mutableStateOf(false) }

    fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    fun calculate() {
        focus.clearFocus()
        justSaved = false
        val u = number(underbust)
        val b = number(bust)
        if (u == null || b == null) {
            message = "Enter both measurements as numbers first."
            messageIsError = true
            return
        }
        val underInches = if (unit == LengthUnit.CENTIMETRES) BraSizing.cmToInches(u) else u
        val bustInches = if (unit == LengthUnit.CENTIMETRES) BraSizing.cmToInches(b) else b
        val suggestion = BraSizing.suggest(underInches, bustInches)
        if (suggestion == null) {
            message = "Those measurements do not look right. The full bust should be the larger number. Check them and try again."
            messageIsError = true
        } else {
            braSize = suggestion
            message = "Suggested size: $suggestion. You can change it below."
            messageIsError = false
        }
    }

    /** Switching units also converts what is already typed, so nothing has to be re-entered. */
    fun switchUnit(to: LengthUnit) {
        if (to == unit) return
        fun convert(text: String): String {
            val value = number(text) ?: return text
            val converted = if (to == LengthUnit.CENTIMETRES) value * 2.54 else value / 2.54
            return String.format(Locale.US, "%.1f", converted).removeSuffix(".0")
        }
        underbust = convert(underbust)
        bust = convert(bust)
        unit = to
        justSaved = false
    }

    fun save() {
        focus.clearFocus()
        AppGraph.profile.save(
            PatientProfile(
                unit = unit,
                underbust = underbust.trim(),
                bust = bust.trim(),
                braSize = braSize.trim().uppercase(),
            ),
        )
        message = null
        justSaved = true
    }

    ScreenScaffold { wide ->
        PageHeader(
            eyebrow = "Patient profile",
            title = "My information",
            subtitle = "Add your bra size to help your care team tailor placement guidance to you.",
            trailing = if (wide) {
                { PrivacyNote() }
            } else {
                null
            },
        )
        if (!wide) {
            Spacer(Modifier.height(14.dp))
            PrivacyNote()
        }
        Spacer(Modifier.height(22.dp))

        val form: @Composable (Modifier) -> Unit = { modifier ->
            VelaCard(modifier, padding = 26.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(VIcon.PERSON, size = 52.dp)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Your bra size", style = VelaType.Title, color = VelaColors.Ink)
                        Text("Enter a known size or use your measurements below.", style = VelaType.Small, color = VelaColors.Muted)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Hairline()
                Spacer(Modifier.height(20.dp))

                SegmentedToggle(
                    options = listOf(LengthUnit.INCHES.label, LengthUnit.CENTIMETRES.label),
                    selectedIndex = if (unit == LengthUnit.INCHES) 0 else 1,
                    onSelect = { switchUnit(if (it == 0) LengthUnit.INCHES else LengthUnit.CENTIMETRES) },
                )
                Spacer(Modifier.height(18.dp))

                val inches = unit == LengthUnit.INCHES
                if (wide) {
                    Row(verticalAlignment = Alignment.Top) {
                        VelaTextField(
                            label = "Underbust",
                            value = underbust,
                            onValueChange = {
                                underbust = it
                                justSaved = false
                            },
                            modifier = Modifier.weight(1f),
                            placeholder = if (inches) "32" else "81",
                            helper = "Snug measurement directly beneath the breasts",
                            suffix = unit.suffix,
                            keyboardType = KeyboardType.Decimal,
                        )
                        Spacer(Modifier.width(16.dp))
                        VelaTextField(
                            label = "Full bust",
                            value = bust,
                            onValueChange = {
                                bust = it
                                justSaved = false
                            },
                            modifier = Modifier.weight(1f),
                            placeholder = if (inches) "35" else "89",
                            helper = "Measurement around the fullest part of the bust",
                            suffix = unit.suffix,
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                            onDone = { calculate() },
                        )
                    }
                } else {
                    VelaTextField(
                        label = "Underbust",
                        value = underbust,
                        onValueChange = {
                            underbust = it
                            justSaved = false
                        },
                        placeholder = if (inches) "32" else "81",
                        helper = "Snug measurement directly beneath the breasts",
                        suffix = unit.suffix,
                        keyboardType = KeyboardType.Decimal,
                    )
                    Spacer(Modifier.height(14.dp))
                    VelaTextField(
                        label = "Full bust",
                        value = bust,
                        onValueChange = {
                            bust = it
                            justSaved = false
                        },
                        placeholder = if (inches) "35" else "89",
                        helper = "Measurement around the fullest part of the bust",
                        suffix = unit.suffix,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                        onDone = { calculate() },
                    )
                }
                Spacer(Modifier.height(14.dp))
                SecondaryButton("Calculate suggested size", { calculate() }, height = 44.dp)

                val note = message
                if (note != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(note, style = VelaType.Small, color = if (messageIsError) VelaColors.Danger else VelaColors.Teal700)
                }

                Spacer(Modifier.height(20.dp))
                Hairline()
                Spacer(Modifier.height(20.dp))

                VelaTextField(
                    label = "Bra size",
                    value = braSize,
                    onValueChange = {
                        braSize = it
                        justSaved = false
                    },
                    modifier = Modifier.width(240.dp),
                    placeholder = "34C",
                    helper = "Sizing varies by brand. You can adjust the suggestion.",
                    imeAction = ImeAction.Done,
                    onDone = { save() },
                )
                if (settings.devUnlocked) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Developer: suggested starting depth ${BraSizing.suggestedDepthMm(braSize)} mm " +
                            "(applied when \"Set depth from profile\" is on in Developer options).",
                        style = VelaType.Tiny,
                        color = VelaColors.TerracottaDark,
                    )
                }

                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton("Save information", { save() })
                    Spacer(Modifier.width(14.dp))
                    if (justSaved) {
                        VelaIcon(VIcon.CHECK, size = 16.dp, tint = VelaColors.Success, weight = 2.2f)
                        Spacer(Modifier.width(6.dp))
                        Text("Saved", style = VelaType.SmallStrong, color = VelaColors.Success)
                    }
                    Spacer(Modifier.weight(1f))
                    LinkButton("Sign out", onSignOut, color = VelaColors.InkSoft)
                }
            }
        }

        if (wide) {
            Row(verticalAlignment = Alignment.Top) {
                form(Modifier.weight(1.15f))
                Spacer(Modifier.width(22.dp))
                MeasurementGuide(Modifier.weight(1f))
            }
        } else {
            form(Modifier.fillMaxWidth())
            Spacer(Modifier.height(18.dp))
            MeasurementGuide(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PrivacyNote() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        VelaIcon(VIcon.SHIELD, size = 22.dp, tint = VelaColors.Teal700)
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Private to your account", style = VelaType.SmallStrong, color = VelaColors.Ink)
            Text("Only you and your care team can access this.", style = VelaType.Tiny, color = VelaColors.Muted)
        }
    }
}

@Composable
private fun MeasurementGuide(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(modifier.clip(shape).background(VelaColors.Surface).border(1.dp, VelaColors.Border, shape)) {
        Column(Modifier.fillMaxWidth().background(VelaColors.Teal800).padding(horizontal = 24.dp, vertical = 24.dp)) {
            Eyebrow("Measurement guide", color = Color(0xFFB9CEC8))
            Spacer(Modifier.height(10.dp))
            Text("How to measure yourself", style = VelaType.Title, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(
                "Use a soft measuring tape and wear an unpadded bra or no bra.",
                style = VelaType.Small,
                color = Color(0xFFD3E0DC),
            )
        }
        Column(Modifier.fillMaxWidth().padding(24.dp)) {
            GuideStep(
                "1",
                "Measure your underbust",
                "Wrap the tape directly beneath your breasts. Keep it level, comfortably snug, and parallel to the floor.",
            )
            Spacer(Modifier.height(20.dp))
            GuideStep(
                "2",
                "Measure your full bust",
                "Wrap the tape around the fullest part of your bust without compressing the tissue. Keep your arms relaxed.",
            )
            Spacer(Modifier.height(20.dp))
            GuideStep(
                "3",
                "Check the fit",
                "The band should feel secure on the loosest hook. Cups should contain the breast tissue without gaps or spilling.",
            )
            Spacer(Modifier.height(22.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(VelaColors.Sage50).padding(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                VelaIcon(VIcon.PULSE, size = 20.dp, tint = VelaColors.Teal700)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("For the best result", style = VelaType.SmallStrong, color = VelaColors.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Measure twice and use the larger bust measurement if the readings differ. " +
                            "A professional fitting is the most accurate option.",
                        style = VelaType.Tiny,
                        color = VelaColors.InkSoft,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "This estimate is for scan-positioning guidance and is not a clinical measurement.",
                style = VelaType.Tiny,
                color = VelaColors.Muted,
            )
        }
    }
}

@Composable
private fun GuideStep(number: String, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        StepBadge(number, size = 34.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.height(34.dp), contentAlignment = Alignment.CenterStart) {
                Text(title, style = VelaType.BodyStrong, color = VelaColors.Ink)
            }
            Text(body, style = VelaType.Small, color = VelaColors.InkSoft)
        }
    }
}
