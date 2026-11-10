package com.buffup.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.body
import com.buffup.app.ui.theme.pixel

@Composable
fun Label(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) = BasicText(
    text, modifier,
    style = if (align != null) style.copy(textAlign = align) else style,
    maxLines = maxLines, overflow = TextOverflow.Ellipsis,
)

/** A hard-edged card with a pixel border and a solid drop shadow. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = Palette.Panel,
    border: Color = Palette.Line,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier) {
        Box(Modifier.matchParentSize().offset(y = 4.dp).background(Palette.Ink))
        Column(
            Modifier.fillMaxWidth().background(color).border(2.dp, border).padding(padding),
            content = content,
        )
    }
}

/** An arcade-style button: a coloured slab that sinks onto its darker base when pressed. */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Lime,
    textColor: Color = Palette.Ink,
    enabled: Boolean = true,
    icon: String? = null,
    iconTint: Color? = null,
    height: Dp = 52.dp,
    fontSize: Int = 20,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val face = if (enabled) color else Palette.PanelHi
    val depth = 5.dp
    val sink by animateDpAsState(if (pressed && enabled) depth else 0.dp, tween(60), label = "sink")
    Box(
        modifier
            .defaultMinSize(minWidth = 48.dp)
            .height(height + depth)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier.matchParentSize().padding(top = depth)
                .background(lerp(face, Palette.Ink, 0.45f)).border(2.dp, Palette.Ink),
        )
        Row(
            Modifier.fillMaxWidth().height(height).offset(y = sink)
                .background(face).border(2.dp, Palette.Ink).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Sprite(icon, Modifier.size((fontSize + 2).dp), tint = iconTint)
                if (text.isNotEmpty()) Spacer(Modifier.width(8.dp))
            }
            if (text.isNotEmpty()) {
                Label(text, pixel(fontSize.sp, if (enabled) textColor else Palette.TextDim), maxLines = 1)
            }
        }
    }
}

/** A segmented pixel bar. [fraction] animates so damage and XP visibly drain or fill. */
@Composable
fun StatBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    track: Color = Palette.Ink,
    animate: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val target = fraction.coerceIn(0f, 1f)
    val shown by animateFloatAsState(target, tween(if (animate) 250 else 0), label = "bar")
    Box(modifier.height(height).background(track).border(2.dp, Palette.Ink).padding(2.dp)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(color))
        Box(Modifier.fillMaxWidth(shown).height(height / 5).background(Color.White.copy(alpha = 0.35f)))
        content()
    }
}

/** An icon and a value, e.g. gold or streak, in a small dark pill. */
@Composable
fun Counter(icon: String, text: String, modifier: Modifier = Modifier, color: Color = Palette.Text) {
    Row(
        modifier.background(Palette.Ink).border(2.dp, Palette.Line).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(icon, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Label(text, pixel(16.sp, color))
    }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Label(
        text, pixel(11.sp, Palette.Ink),
        modifier.background(color).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Label(text.uppercase(), pixel(14.sp, Palette.TextDim), modifier.padding(top = 8.dp, bottom = 2.dp))
}

@Composable
fun Stars(count: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { Sprite(if (it < count) "ic_star" else "ic_star_off", Modifier.size(size)) }
    }
}

@Composable
fun IconButton(icon: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Palette.Text) {
    Box(
        modifier.size(48.dp).background(Palette.Ink.copy(alpha = 0.7f)).border(2.dp, Palette.Line)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Sprite(icon, Modifier.size(24.dp), tint = tint) }
}

val ScreenPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier, color: Color = Palette.TextDim, size: Int = 14, align: TextAlign? = null) =
    Label(text, body(size.sp, color), modifier, align)
