package com.group12.vela.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.group12.vela.R

/** The Vela palette, sampled from the Figma screens in the Oct 28 deck. */
object VelaColors {
    val Background = Color(0xFFF3F5F3)
    val Sidebar = Color(0xFFF8F9F7)
    val Surface = Color(0xFFFFFFFF)
    val Field = Color(0xFFFBFCFB)
    val Border = Color(0xFFE2E7E4)
    val BorderStrong = Color(0xFFCBD4D0)

    /** Deep teal of the hero card and guide headers. */
    val Teal900 = Color(0xFF16302F)
    val Teal800 = Color(0xFF23403F)
    val Teal700 = Color(0xFF2F5250)
    val Teal600 = Color(0xFF3D6663)

    val Sage500 = Color(0xFF4E7F70)
    val Sage300 = Color(0xFF9DBFB2)
    val Sage100 = Color(0xFFE3EDE9)
    val Sage50 = Color(0xFFEFF4F1)
    val Mint = Color(0xFF8FD4BC)

    /** Terracotta of the primary buttons and the logo. */
    val Terracotta = Color(0xFFCF7A62)
    val TerracottaDark = Color(0xFFB8644D)
    val TerracottaSoft = Color(0xFFF7E5DE)

    val Ink = Color(0xFF1E2E2D)
    val InkSoft = Color(0xFF4A5A58)
    val Muted = Color(0xFF7B8987)

    val Success = Color(0xFF4FA07A)
    val Warning = Color(0xFFD29A3A)
    val Danger = Color(0xFFC4543D)
}

/** DM Sans (SIL Open Font License, see licenses/DM_Sans_OFL.txt). */
val DmSans = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
)

object VelaType {
    val Display = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp)
    val Title = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Medium, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.3).sp)
    val Heading = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 23.sp)
    val Body = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp)
    val BodyStrong = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 21.sp)
    val Small = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp)
    val SmallStrong = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, lineHeight = 18.sp)
    val Tiny = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 15.sp)
    val Eyebrow = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Medium, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 1.4.sp)
    val Button = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp)
    val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp)
}

private val VelaColorScheme = lightColorScheme(
    primary = VelaColors.Terracotta,
    onPrimary = Color.White,
    secondary = VelaColors.Sage500,
    onSecondary = Color.White,
    background = VelaColors.Background,
    onBackground = VelaColors.Ink,
    surface = VelaColors.Surface,
    onSurface = VelaColors.Ink,
    surfaceVariant = VelaColors.Sage50,
    onSurfaceVariant = VelaColors.InkSoft,
    outline = VelaColors.Border,
    error = VelaColors.Danger,
)

@Composable
fun VelaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = VelaColorScheme) {
        CompositionLocalProvider(LocalContentColor provides VelaColors.Ink) {
            ProvideTextStyle(VelaType.Body, content)
        }
    }
}
