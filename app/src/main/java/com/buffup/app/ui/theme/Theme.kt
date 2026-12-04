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
 * A deep blue game palette in the spirit of the 3D art: chunky panels with dark outlines and lit
 * tops, one bright green for anything to press, gold for currency and rewards, red for damage,
 * and the four stat colours for the four moves.
 */
object Palette {
    val Bg = Color(0xFF131A3B)
    val BgTop = Color(0xFF223069)
    val Panel = Color(0xFF2A3A79)
    val PanelHi = Color(0xFF3A4F9A)
    val PanelLo = Color(0xFF1F2B5E)
    val Inset = Color(0xFF19234F)
    val Line = Color(0xFF33447F)
    /** Outlines, and text and icons on the bright fills. */
    val Ink = Color(0xFF0A0F2C)
    val Text = Color(0xFFFFFFFF)
    val TextDim = Color(0xFFAEBCEA)
    val Title = Color(0xFFFFF3D2)
    val Lime = Color(0xFF7FDB2F)
    val Red = Color(0xFFFF4F5E)
    val Gold = Color(0xFFFFC83A)
    val Cyan = Color(0xFF3FC4F5)
    val Purple = Color(0xFFA36DFF)
    val Orange = Color(0xFFFF8A3D)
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

/** Lilita One: the chunky, rounded lettering of mobile game titles and buttons. */
val DisplayFont = FontFamily(
    Font(R.font.lilita_one, FontWeight.Normal),
    Font(R.font.lilita_one, FontWeight.Bold),
    Font(R.font.lilita_one, FontWeight.ExtraBold),
)

/** Nunito: rounded, friendly text for everything people read. */
val BodyFont = FontFamily(variable(R.font.nunito, 600), variable(R.font.nunito, 700), variable(R.font.nunito, 800))

private val SceneShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 6f)

/** The hard drop under game lettering that makes it read as raised. */
internal val HardShadow = Shadow(Palette.Ink.copy(alpha = 0.75f), Offset(0f, 3f), 0f)

/** Display lettering for titles, numbers and buttons, with a hard drop shadow. */
fun pixel(size: TextUnit, color: Color = Palette.Text) = TextStyle(
    fontFamily = DisplayFont, fontWeight = FontWeight.Normal, fontSize = size * 0.98f,
    color = color, lineHeight = size * 1.2f, letterSpacing = 0.4.sp, shadow = HardShadow,
)

/** The same display style with a soft shadow, for text laid over artwork. */
fun TextStyle.overArt(): TextStyle = copy(shadow = SceneShadow)

/** Readable text for descriptions. */
fun body(size: TextUnit = 14.sp, color: Color = Palette.TextDim, bold: Boolean = false) = TextStyle(
    fontFamily = BodyFont, fontWeight = FontWeight(if (bold) 800 else 600),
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
