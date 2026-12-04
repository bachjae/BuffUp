package com.buffup.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.buffup.app.R
import com.buffup.app.game.Exercise

/**
 * Near-black navy surfaces with one electric lime accent for anything to press or anything
 * earned. Other colours only mark meaning: gold for currency, red for damage, the four stat
 * colours for the four moves.
 */
object Palette {
    val Bg = Color(0xFF0B0E14)
    val Panel = Color(0xFF151A23)
    val PanelHi = Color(0xFF232A37)
    val PanelLo = Color(0xFF10141B)
    val Inset = Color(0xFF0E1218)
    val Line = Color(0xFF262D3B)
    /** Text and icons on the accent and other bright fills. */
    val Ink = Color(0xFF0B0E14)
    val Text = Color(0xFFF4F6FA)
    val TextDim = Color(0xFF8D96A8)
    val Title = Color(0xFFF4F6FA)
    val Lime = Color(0xFFC8F542)
    val Red = Color(0xFFFF5468)
    val Gold = Color(0xFFFFC24B)
    val Cyan = Color(0xFF4CC9F0)
    val Purple = Color(0xFF9D7BFF)
    val Orange = Color(0xFFFF8A4C)
}

val Exercise.color: Color
    get() = when (this) {
        Exercise.PUSHUP -> Palette.Orange
        Exercise.SQUAT -> Palette.Cyan
        Exercise.SITUP -> Palette.Gold
        Exercise.JACK -> Palette.Purple
    }

/** Dark text on light fills, light text on dark ones. */
fun Color.onColor(): Color {
    val l = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    return if (l > 0.55f) Palette.Ink else Palette.Text
}

private fun variable(res: Int, weight: Int) = Font(
    res, weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Barlow Condensed: tall, athletic numerals and headings. */
val DisplayFont = FontFamily(
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
)

/** Inter: clean, neutral text for everything people read. */
val BodyFont = FontFamily(variable(R.font.inter, 500), variable(R.font.inter, 600), variable(R.font.inter, 700))

private val SceneShadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 8f)

/**
 * Display lettering for titles, numbers and buttons. Condensed type runs small, so sizes are
 * scaled up to keep the weight the layouts were designed around.
 */
fun pixel(size: TextUnit, color: Color = Palette.Text) = TextStyle(
    fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = size * 1.18f,
    color = color, lineHeight = size * 1.3f, letterSpacing = 0.3.sp,
)

/** The same display style with a soft shadow, for text laid over artwork. */
fun TextStyle.overArt(): TextStyle = copy(shadow = SceneShadow)

/** Readable text for descriptions. */
fun body(size: TextUnit = 14.sp, color: Color = Palette.TextDim, bold: Boolean = false) = TextStyle(
    fontFamily = BodyFont, fontWeight = FontWeight(if (bold) 700 else 500),
    fontSize = size, color = color, lineHeight = size * 1.4f,
)

@Composable
fun BuffUpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Lime, background = Palette.Bg, surface = Palette.Panel,
            onPrimary = Palette.Ink, onBackground = Palette.Text, onSurface = Palette.Text,
        ),
    ) {
        // Battle screens are laid out to fixed proportions. Very large system font settings
        // would wrap labels and push buttons off screen, so the scale is held near 1.
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceIn(0.9f, 1.15f)),
            content = content,
        )
    }
}
