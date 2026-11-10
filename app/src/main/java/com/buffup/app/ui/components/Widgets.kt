package com.buffup.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.cos
import kotlin.math.sin

/** One "pixel" of the chunky UI frame. Borders, bevels and corner notches are multiples of it. */
val Px = 3.dp

/**
 * Text, optionally with a dark outline so it stays readable on scenes and coloured buttons.
 * The outline is the same text stroked underneath.
 */
@Composable
fun Label(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    outline: Color? = null,
) {
    val base = if (align != null) style.copy(textAlign = align) else style
    if (outline == null) {
        BasicText(text, modifier, style = base, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        return
    }
    // Thick enough to read, capped so large numerals keep their counters open.
    val width = with(LocalDensity.current) { (base.fontSize.toPx() / 5f).coerceIn(3f, 4.dp.toPx()) }
    Box(modifier) {
        BasicText(
            text, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
            style = base.copy(color = outline, drawStyle = Stroke(width, join = StrokeJoin.Round)),
        )
        BasicText(text, style = base, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

/** A plus-shaped fill: a rectangle with one-pixel corner notches, which reads as rounded. */
private fun DrawScope.notched(color: Color, inset: Float, notch: Float) {
    val w = size.width - 2 * inset
    val h = size.height - 2 * inset
    if (w <= 2 * notch || h <= 2 * notch) {
        drawRect(color, Offset(inset, inset), Size(w.coerceAtLeast(0f), h.coerceAtLeast(0f)))
        return
    }
    drawRect(color, Offset(inset + notch, inset), Size(w - 2 * notch, h))
    drawRect(color, Offset(inset, inset + notch), Size(w, h - 2 * notch))
}

/**
 * The frame every panel, button and chip shares: a dark outline with notched corners, a fill,
 * a light top edge and a dark bottom edge.
 */
fun Modifier.pixelBox(
    fill: Color,
    border: Color = Palette.Ink,
    bevel: Boolean = true,
    px: Dp = Px,
): Modifier = drawBehind {
    val p = px.toPx()
    notched(border, 0f, p)
    notched(fill, p, p)
    if (bevel && size.height > 6 * p) {
        val w = size.width - 4 * p
        drawRect(lerp(fill, Color.White, 0.28f), Offset(2 * p, p), Size(w, p))
        drawRect(lerp(fill, Color.Black, 0.3f), Offset(2 * p, size.height - 2 * p), Size(w, p))
    }
}

/** A raised stone slab that groups related content. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = Palette.Panel,
    border: Color = Palette.Ink,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.pixelBox(color, border).padding(Px).padding(padding), content = content)
}

/** A sunken well inside a panel, for values and secondary content. */
@Composable
fun Inset(modifier: Modifier = Modifier, padding: Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.pixelBox(Palette.Inset, bevel = false).padding(Px).padding(padding), content = content)
}

/** An arcade button: a bevelled slab sitting on a darker lip that it sinks onto when pressed. */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Lime,
    enabled: Boolean = true,
    icon: String? = null,
    iconTint: Color? = null,
    height: Dp = 52.dp,
    fontSize: Int = 20,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val face = if (enabled) color else Palette.PanelLo
    val lip = 5.dp
    val sink by animateDpAsState(if (pressed && enabled) lip else 0.dp, tween(60), label = "sink")
    Box(
        modifier
            .defaultMinSize(minWidth = 48.dp)
            .height(height + lip)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.matchParentSize().padding(top = lip).pixelBox(lerp(face, Color.Black, 0.45f), bevel = false))
        Row(
            Modifier.fillMaxWidth().height(height).offset(y = sink).pixelBox(face).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Sprite(icon, Modifier.size((fontSize + 4).dp), tint = iconTint)
                if (text.isNotEmpty()) Spacer(Modifier.width(8.dp))
            }
            if (text.isNotEmpty()) {
                Label(
                    text, pixel(fontSize.sp, if (enabled) Palette.Text else Palette.TextDim),
                    maxLines = 1, outline = if (enabled) Palette.Ink else null,
                )
            }
        }
    }
}

/** A framed bar. [fraction] animates so damage and XP visibly drain or fill. */
@Composable
fun StatBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    animate: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val target = fraction.coerceIn(0f, 1f)
    val shown by animateFloatAsState(target, tween(if (animate) 250 else 0), label = "bar")
    val px = if (height < 14.dp) 2.dp else Px
    Box(modifier.height(height).pixelBox(Palette.Ink, bevel = false, px = px).padding(px)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(shown).drawBehind {
                drawRect(color)
                drawRect(Color.White.copy(alpha = 0.4f), size = Size(size.width, size.height / 3))
            }
        )
        content()
    }
}

/** An icon and a value in a dark pill, e.g. gold or streak. */
@Composable
fun Counter(icon: String, text: String, modifier: Modifier = Modifier, color: Color = Palette.Text) {
    Row(
        modifier.height(34.dp).pixelBox(Palette.Inset, px = 2.dp).padding(start = 6.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(icon, Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Label(text, pixel(16.sp, color), outline = Palette.Ink)
    }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Label(
        text, pixel(11.sp, Palette.Text), outline = Palette.Ink,
        modifier = modifier.pixelBox(color, px = 2.dp, bevel = false).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Label(text.uppercase(), pixel(15.sp, Palette.Title), modifier.padding(top = 6.dp), outline = Palette.Ink)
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
        modifier.size(48.dp).pixelBox(Palette.Panel)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Sprite(icon, Modifier.size(24.dp), tint = tint) }
}

/** Slowly turning rays behind something worth celebrating. */
@Composable
fun Sunburst(color: Color, modifier: Modifier = Modifier) {
    val turn by rememberInfiniteTransition(label = "sunburst")
        .animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "turn")
    Canvas(modifier) {
        val r = size.maxDimension
        rotate(turn) {
            for (i in 0 until 12) {
                val a0 = Math.toRadians(i * 30.0)
                val a1 = Math.toRadians(i * 30.0 + 15.0)
                drawPath(
                    Path().apply {
                        moveTo(center.x, center.y)
                        lineTo(center.x + r * cos(a0).toFloat(), center.y + r * sin(a0).toFloat())
                        lineTo(center.x + r * cos(a1).toFloat(), center.y + r * sin(a1).toFloat())
                        close()
                    },
                    color,
                )
            }
        }
    }
}

val ScreenPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier, color: Color = Palette.TextDim, size: Int = 14, align: TextAlign? = null) =
    Label(text, body(size.sp, color), modifier, align)
