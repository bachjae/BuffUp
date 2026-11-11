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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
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

/** Outline thickness of the UI frame; corner radii and insets are multiples of it. */
val Px = 3.dp

/**
 * Text, optionally with a dark outline so it stays readable on scenes and coloured buttons.
 * The outline is the same text stroked underneath, nudged down a little for weight.
 *
 * A one-line label shrinks to fit the room it is given rather than being cut off, so names and
 * numbers stay whole on narrow phones.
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
    val fit = if (maxLines == 1) {
        TextAutoSize.StepBased(minFontSize = base.fontSize * 0.55f, maxFontSize = base.fontSize, stepSize = 0.5.sp)
    } else null
    if (outline == null) {
        BasicText(text, modifier, style = base, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
        return
    }
    val density = LocalDensity.current
    val width = with(density) { (base.fontSize.toPx() / 4.5f).coerceIn(3f, 5.dp.toPx()) }
    // The layers hug the text, so the box places them where the alignment asks.
    val place = when (align) {
        TextAlign.Center -> Alignment.TopCenter
        TextAlign.End, TextAlign.Right -> Alignment.TopEnd
        else -> Alignment.TopStart
    }
    Box(modifier, contentAlignment = place) {
        val under = base.copy(color = outline, drawStyle = Stroke(width, join = StrokeJoin.Round))
        BasicText(text, Modifier.offset(y = 1.5.dp), style = under, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
        BasicText(text, style = under, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
        BasicText(text, style = base, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
    }
}

/**
 * The frame every panel, button and chip shares: a soft drop shadow, a thick dark outline,
 * a top-lit gradient fill and an inner highlight, so surfaces look moulded rather than flat.
 * [bevel] off gives a sunken well instead: darker at the top, no gloss.
 */
fun Modifier.pixelBox(
    fill: Color,
    border: Color = Palette.Ink,
    bevel: Boolean = true,
    px: Dp = Px,
): Modifier = drawBehind {
    val p = px.toPx()
    val radius = CornerRadius(p * 3.2f)
    val inner = CornerRadius(p * 2.3f)
    if (bevel) {
        drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(0f, p * 1.2f), size, radius)
    }
    drawRoundRect(border, cornerRadius = radius)
    val area = Size(size.width - 2 * p, size.height - 2 * p)
    if (area.width <= 0f || area.height <= 0f) return@drawBehind
    val top = if (bevel) lerp(fill, Color.White, 0.16f) else lerp(fill, Color.Black, 0.28f)
    val bottom = if (bevel) lerp(fill, Color.Black, 0.2f) else fill
    drawRoundRect(Brush.verticalGradient(listOf(top, bottom), p, size.height - p), Offset(p, p), area, inner)
    if (bevel && size.height > 7 * p) {
        // A rim of light just inside the outline, and a gloss across the upper half.
        drawRoundRect(
            Color.White.copy(alpha = 0.22f), Offset(p * 1.5f, p * 1.5f),
            Size(size.width - 3 * p, size.height - 3 * p), CornerRadius(p * 1.9f), style = Stroke(p * 0.5f),
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.1f), Offset(p * 2f, p * 2f),
            Size(size.width - 4 * p, (size.height - 4 * p) * 0.45f), CornerRadius(p * 1.6f),
        )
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
    Box(modifier.height(height).pixelBox(Palette.Inset, bevel = false, px = px).padding(px)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(shown).drawBehind {
                val r = CornerRadius(size.height / 2.6f)
                drawRoundRect(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.25f), lerp(color, Color.Black, 0.18f))), cornerRadius = r)
                drawRoundRect(
                    Color.White.copy(alpha = 0.35f), Offset(size.height * 0.2f, size.height * 0.14f),
                    Size((size.width - size.height * 0.4f).coerceAtLeast(0f), size.height * 0.26f), CornerRadius(size.height),
                )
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
        Label(text, pixel(16.sp, color), maxLines = 1, outline = Palette.Ink)
    }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Label(
        text, pixel(11.sp, Palette.Text), outline = Palette.Ink, maxLines = 1,
        modifier = modifier.pixelBox(color, px = 2.dp, bevel = false).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Label(text.uppercase(), pixel(15.sp, Palette.Title), modifier.padding(top = 6.dp), maxLines = 1, outline = Palette.Ink)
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

/** A dialog's heading: a centred title with a close button, so there is always a visible way out. */
@Composable
fun DialogTitle(text: String, onClose: () -> Unit) {
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Label(text, pixel(22.sp, Palette.Title), Modifier.padding(horizontal = 44.dp), maxLines = 1, outline = Palette.Ink)
        Box(
            Modifier.align(Alignment.CenterEnd).size(36.dp).pixelBox(Palette.PanelLo, px = 2.dp)
                .clickable(onClickLabel = "Close", role = Role.Button, onClick = onClose),
            Alignment.Center,
        ) { Sprite("ic_close", Modifier.size(16.dp)) }
    }
}

/** A thin rule between rows of a list. */
@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.dp).drawBehind { drawRect(Palette.PanelLo) })
}

/**
 * The body of a dialog: a panel as wide as the dialog allows whose content scrolls when the
 * screen is too short for it. [footer] stays pinned under the scrolling part, so the button
 * that matters is always on screen, even on a small phone.
 */
@Composable
fun DialogPanel(
    modifier: Modifier = Modifier,
    border: Color = Palette.Ink,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().pixelBox(Palette.Panel, border).padding(Px).padding(10.dp)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = content)
        if (footer != null) {
            Spacer(Modifier.height(10.dp))
            footer()
        }
    }
}
