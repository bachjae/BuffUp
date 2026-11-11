package com.buffup.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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

/** Warm slate panels over a deep backdrop, with saturated accents for anything tappable. */
object Palette {
    val Bg = Color(0xFF221C33)
    val Panel = Color(0xFF55496F)
    val PanelHi = Color(0xFF7A6C9A)
    val PanelLo = Color(0xFF3B3251)
    val Inset = Color(0xFF2A2240)
    val Line = Color(0xFF7A6C9A)
    val Ink = Color(0xFF1A1426)
    val Text = Color(0xFFFFFFFF)
    val TextDim = Color(0xFFCDC4E4)
    val Title = Color(0xFFFFE08A)
    val Lime = Color(0xFF4FC44F)
    val Red = Color(0xFFEF4A5E)
    val Gold = Color(0xFFFFB92E)
    val Cyan = Color(0xFF4CC9F0)
    val Purple = Color(0xFF9B6BFF)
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

val DisplayFont = FontFamily(Font(R.font.lilita_one))
val BodyFont = FontFamily(variable(R.font.nunito, 600), variable(R.font.nunito, 800))

/** Chunky rounded lettering for titles, numbers and buttons. Usually drawn with an outline. */
fun pixel(size: TextUnit, color: Color = Palette.Text) =
    TextStyle(fontFamily = DisplayFont, fontSize = size * 1.08f, color = color, lineHeight = size * 1.2f)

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
    ) {
        // The layouts are drawn like a game HUD, to fixed proportions. Very large system font
        // settings would wrap labels and push buttons off screen, so the scale is held near 1.
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceIn(0.9f, 1.1f)),
            content = content,
        )
    }
}
