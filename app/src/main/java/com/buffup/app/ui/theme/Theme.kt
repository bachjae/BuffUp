package com.buffup.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.buffup.app.R
import com.buffup.app.game.Exercise

object Palette {
    val Bg = Color(0xFF141024)
    val Panel = Color(0xFF211A3D)
    val PanelHi = Color(0xFF2D2552)
    val Line = Color(0xFF3D3470)
    val Ink = Color(0xFF0B0816)
    val Text = Color(0xFFF4F1FF)
    val TextDim = Color(0xFFA9A2CC)
    val Lime = Color(0xFFC6FF3D)
    val Red = Color(0xFFFF3B5C)
    val Gold = Color(0xFFFFC83D)
    val Cyan = Color(0xFF5CE1FF)
    val Purple = Color(0xFF8B5CFF)
    val Orange = Color(0xFFFF8A3D)
}

val Exercise.color: Color
    get() = when (this) {
        Exercise.PUSHUP -> Palette.Orange
        Exercise.SQUAT -> Palette.Cyan
        Exercise.SITUP -> Palette.Gold
        Exercise.JACK -> Palette.Purple
    }

private fun variable(res: Int, weight: Int) = Font(
    res, weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val PixelFont = FontFamily(Font(R.font.jersey10))
val BodyFont = FontFamily(variable(R.font.nunito, 600), variable(R.font.nunito, 800))

/**
 * Pixel lettering for titles, numbers and buttons. Jersey 10 runs small for its point size,
 * so it is scaled up to sit level with the body font.
 */
fun pixel(size: TextUnit, color: Color = Palette.Text) =
    TextStyle(fontFamily = PixelFont, fontSize = size * 1.3f, color = color, lineHeight = size * 1.3f)

/** Rounded, readable text for descriptions. */
fun body(size: TextUnit = 14.sp, color: Color = Palette.TextDim, bold: Boolean = false) = TextStyle(
    fontFamily = BodyFont, fontWeight = FontWeight(if (bold) 800 else 600),
    fontSize = size, color = color, lineHeight = size * 1.35f,
)

@Composable
fun BuffUpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Lime, background = Palette.Bg, surface = Palette.Panel,
            onPrimary = Palette.Ink, onBackground = Palette.Text, onSurface = Palette.Text,
        ),
        content = content,
    )
}
