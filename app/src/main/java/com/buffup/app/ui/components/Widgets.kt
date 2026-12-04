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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.ui.theme.DisplayFont
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.body
import com.buffup.app.ui.theme.onColor
import com.buffup.app.ui.theme.overArt
import com.buffup.app.ui.theme.pixel
import kotlin.math.cos
import kotlin.math.sin

/** Base unit of the UI frame; corner radii and insets are multiples of it. */
val Px = 3.dp

/**
 * Text. Display lettering gets the dark outline of game type so it holds up on any colour;
 * [outline] picks the outline colour, and text laid over artwork gets a soft shadow as well.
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
    val light = base.color.luminance() > 0.35f
    val stroked = base.fontFamily == DisplayFont && light && (base.fontSize.value >= 12f || outline != null)
    if (!stroked) {
        val soft = if (outline != null && base.shadow == null) base.overArt() else base
        BasicText(text, modifier, style = soft, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
        return
    }
    val w = with(LocalDensity.current) { base.fontSize.toPx() * if (base.fontSize.value < 16f) 0.13f else 0.17f }
    val edge = base.copy(
        color = outline ?: Palette.Ink,
        drawStyle = Stroke(w, join = StrokeJoin.Round),
        shadow = if (outline != null) SoftDrop else base.shadow,
    )
    Box(modifier) {
        BasicText(text, style = edge, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
        BasicText(text, style = base.copy(shadow = null), maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
    }
}

private val SoftDrop = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 3f), 4f)

/** A docked bar at the screen's edge: a dark panel with an outlined, lit top edge. */
fun Modifier.barBackground(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(Palette.PanelLo, Color(0xFF141C45))))
    val o = 2.dp.toPx()
    drawRect(Palette.Ink, size = Size(size.width, o))
    drawRect(Color.White.copy(alpha = 0.12f), Offset(0f, o), Size(size.width, 1.dp.toPx()))
}

/**
 * The wash behind every screen: a lit indigo sky fading to deep navy, warmed by a violet glow
 * at the top and a cyan one lower down, with faint diagonal stripes so large areas never read
 * as flat fill.
 */
fun Modifier.gameBackground(): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Palette.BgTop, Palette.Bg, Color(0xFF0F1533)), 0f, h))
    drawCircle(Brush.radialGradient(listOf(Color(0x4D7A4DFF), Color.Transparent), Offset(w * 0.15f, 0f), w * 0.9f), w * 0.9f, Offset(w * 0.15f, 0f))
    drawCircle(Brush.radialGradient(listOf(Color(0x2633B5FF), Color.Transparent), Offset(w, h * 0.55f), w * 0.8f), w * 0.8f, Offset(w, h * 0.55f))
    val step = 26.dp.toPx()
    val stripe = Color.White.copy(alpha = 0.03f)
    val sw = 9.dp.toPx()
    var x = -h
    while (x < w) {
        drawLine(stripe, Offset(x, h), Offset(x + h, 0f), sw)
        x += step
    }
}

/**
 * A glowing tile that frames a picture: an outlined square lit from its centre in [color], so
 * each item or monster sits on its own coloured light instead of a grey hole.
 */
fun Modifier.iconTile(color: Color, px: Dp = Px): Modifier = drawBehind {
    val rad = CornerRadius(px.toPx() * 4f)
    val o = 2.dp.toPx()
    drawRoundRect(Palette.Ink.copy(alpha = 0.5f), Offset(0f, 2.dp.toPx()), size, rad)
    drawRoundRect(Palette.Ink, cornerRadius = rad)
    val inner = Size(size.width - 2 * o, size.height - 2 * o)
    val r = CornerRadius(rad.x - o)
    drawRoundRect(
        Brush.radialGradient(
            listOf(lerp(color, Color.White, 0.25f), color, lerp(color, Palette.Ink, 0.55f)),
            Offset(size.width / 2, size.height * 0.42f), size.maxDimension * 0.62f,
        ),
        Offset(o, o), inner, r,
    )
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent), o, size.height * 0.45f),
        Offset(o, o), Size(inner.width, size.height * 0.4f), r,
    )
}

/**
 * The surface every card, chip and slot shares, built like a game UI frame: a dark outline, a
 * fill lit from the top, a thin highlight along the upper inside edge and a hard drop shadow.
 * A [border] other than [Palette.Ink] adds a coloured rim inside the outline. [bevel] off gives
 * a recessed well instead: darker, shaded from the top, no drop shadow.
 */
fun Modifier.pixelBox(
    fill: Color,
    border: Color = Palette.Ink,
    bevel: Boolean = true,
    px: Dp = Px,
): Modifier = drawBehind {
    val rad = px.toPx() * 4f
    val o = 2.dp.toPx()
    val w = size.width
    val h = size.height
    if (bevel) {
        drawRoundRect(Palette.Ink.copy(alpha = 0.5f), Offset(0f, 3.dp.toPx()), size, CornerRadius(rad))
        drawRoundRect(Palette.Ink, cornerRadius = CornerRadius(rad))
        var inner = o
        if (border != Palette.Ink) {
            drawRoundRect(border, Offset(o, o), Size(w - 2 * o, h - 2 * o), CornerRadius(rad - o))
            inner += 2.5.dp.toPx()
        }
        val r = CornerRadius((rad - inner).coerceAtLeast(2f))
        // A coloured rim also warms the face, so a gold or red card reads as gold or red at a glance.
        val face = if (border != Palette.Ink) lerp(fill, border, 0.16f) else fill
        drawRoundRect(
            Brush.verticalGradient(listOf(lerp(face, Color.White, 0.10f), face, lerp(face, Palette.Ink, 0.12f)), inner, h - inner),
            Offset(inner, inner), Size(w - 2 * inner, h - 2 * inner), r,
        )
        val hl = 1.5.dp.toPx()
        drawRoundRect(
            Brush.verticalGradient(listOf(lerp(face, Color.White, 0.35f), Color.Transparent), inner, inner + rad),
            Offset(inner + hl / 2, inner + hl / 2), Size(w - 2 * inner - hl, h - 2 * inner - hl), r, style = Stroke(hl),
        )
    } else {
        val well = lerp(fill, Palette.Ink, 0.35f)
        drawRoundRect(Palette.Ink.copy(alpha = 0.8f), cornerRadius = CornerRadius(rad))
        val r = CornerRadius((rad - o * 0.75f).coerceAtLeast(2f))
        drawRoundRect(well, Offset(o * 0.75f, o * 0.75f), Size(w - 1.5f * o, h - 1.5f * o), r)
        drawRoundRect(
            Brush.verticalGradient(listOf(Palette.Ink.copy(alpha = 0.55f), Color.Transparent), 0f, 7.dp.toPx()),
            Offset(o * 0.75f, o * 0.75f), Size(w - 1.5f * o, h - 1.5f * o), r,
        )
        if (border != Palette.Ink) {
            drawRoundRect(border, Offset(o, o), Size(w - 2 * o, h - 2 * o), r, style = Stroke(2.dp.toPx()))
        }
    }
}

/** A card that groups related content. */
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

/** A recessed well inside a card, for values and secondary content. */
@Composable
fun Inset(modifier: Modifier = Modifier, padding: Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.pixelBox(Palette.Inset, bevel = false).padding(Px).padding(padding), content = content)
}

/**
 * A chunky game button: outlined, glossy face standing on a darker lip that it sinks into
 * while pressed, with outlined white lettering.
 */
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
    val face = if (enabled) color else Disabled
    val ink = Palette.Text
    val lip = (height.value * 0.09f).coerceIn(3f, 5f).dp
    val sink by animateDpAsState(if (pressed && enabled) lip else 0.dp, tween(70), label = "press")
    Row(
        modifier
            .defaultMinSize(minWidth = 48.dp)
            .height(height)
            .drawBehind { gameButton(face, lip.toPx(), sink.toPx(), minOf(14.dp.toPx(), size.height / 2)) }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .offset(y = sink - lip / 2)
            .padding(horizontal = if (height < 46.dp) 10.dp else 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Sprite(icon, Modifier.size((fontSize + 2).dp), tint = iconTint ?: if (icon.isSymbol()) ink else null)
            if (text.isNotEmpty()) Spacer(Modifier.width(8.dp))
        }
        if (text.isNotEmpty()) {
            Label(text.uppercase(), pixel(fontSize.sp, ink).copy(letterSpacing = 0.6.sp), maxLines = 1)
        }
    }
}

private val Disabled = Color(0xFF6B7494)

/** Draws a 3D button: outline, darker lip, lit face [sink] px down into the lip, gloss band. */
internal fun DrawScope.gameButton(face: Color, lip: Float, sink: Float, radius: Float) {
    val o = 2.dp.toPx()
    val w = size.width
    val h = size.height
    drawRoundRect(Palette.Ink.copy(alpha = 0.45f), Offset(0f, 2.dp.toPx()), size, CornerRadius(radius))
    drawRoundRect(Palette.Ink, cornerRadius = CornerRadius(radius))
    val r = CornerRadius(radius - o)
    drawRoundRect(lerp(face, Palette.Ink, 0.45f), Offset(o, o), Size(w - 2 * o, h - 2 * o), r)
    val top = o + sink
    val fh = h - 2 * o - lip
    drawRoundRect(
        Brush.verticalGradient(listOf(lerp(face, Color.White, 0.22f), face, lerp(face, Palette.Ink, 0.10f)), top, top + fh),
        Offset(o, top), Size(w - 2 * o, fh), r,
    )
    val g = 3.dp.toPx()
    drawRoundRect(
        Color.White.copy(alpha = 0.28f), Offset(o + g, top + g * 0.7f), Size(w - 2 * o - 2 * g, fh * 0.36f),
        CornerRadius((radius - o - g).coerceAtLeast(2f)),
    )
}

/** A rounded progress track. [fraction] animates so damage and XP visibly drain or fill. */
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
    val shown by animateFloatAsState(target, tween(if (animate) 300 else 0), label = "bar")
    Box(
        modifier.height(height).drawBehind {
            val r = CornerRadius(size.height / 2)
            val o = 2.dp.toPx()
            drawRoundRect(Palette.Ink, cornerRadius = r)
            val ih = size.height - 2 * o
            val ir = CornerRadius(ih / 2)
            drawRoundRect(Color(0xFF0F1640), Offset(o, o), Size(size.width - 2 * o, ih), ir)
            if (shown > 0f) {
                val w = ((size.width - 2 * o) * shown).coerceAtLeast(ih)
                drawRoundRect(
                    Brush.verticalGradient(listOf(lerp(color, Color.White, 0.25f), color, lerp(color, Palette.Ink, 0.25f)), o, o + ih),
                    Offset(o, o), Size(w, ih), ir,
                )
                if (ih > 6.dp.toPx()) {
                    drawRoundRect(
                        Color.White.copy(alpha = 0.3f), Offset(o + ih / 3, o + ih * 0.16f),
                        Size((w - ih * 2 / 3).coerceAtLeast(0f), ih * 0.24f), CornerRadius(ih * 0.12f),
                    )
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** An icon and a value on a dark outlined pill, e.g. gold or streak, like a game HUD. */
@Composable
fun Counter(icon: String, text: String, modifier: Modifier = Modifier, color: Color = Palette.Text) {
    Row(
        modifier.height(34.dp).drawBehind {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(Palette.Ink, cornerRadius = r)
            val o = 2.dp.toPx()
            drawRoundRect(Color(0xCC0C1338), Offset(o, o), Size(size.width - 2 * o, size.height - 2 * o), CornerRadius(r.x - o))
        }.padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(icon, Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Label(text, pixel(17.sp, color), maxLines = 1)
    }
}

/** A small solid chip with an outline. */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Label(
        text.uppercase(), pixel(11.sp, color.onColor()).copy(letterSpacing = 0.5.sp, shadow = null), maxLines = 1,
        modifier = modifier
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Palette.Ink, cornerRadius = r)
                val o = 1.5.dp.toPx()
                drawRoundRect(
                    Brush.verticalGradient(listOf(lerp(color, Color.White, 0.18f), color)),
                    Offset(o, o), Size(size.width - 2 * o, size.height - 2 * o), CornerRadius(r.x - o),
                )
            }
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, color: Color = Palette.Purple) {
    Box(
        modifier.padding(top = 10.dp, bottom = 4.dp).drawBehind {
            // A slanted ribbon: dark outline, colour body lit from the top, a notch at the tail.
            val s = 7.dp.toPx()
            val o = 2.dp.toPx()
            fun ribbon(inset: Float) = Path().apply {
                moveTo(s + inset, inset); lineTo(size.width - inset, inset)
                lineTo(size.width - s - inset, size.height - inset); lineTo(inset, size.height - inset); close()
            }
            translate(top = 3.dp.toPx()) { drawPath(ribbon(0f), Palette.Ink.copy(alpha = 0.5f)) }
            drawPath(ribbon(0f), Palette.Ink)
            drawPath(ribbon(o), Brush.verticalGradient(listOf(lerp(color, Color.White, 0.22f), color, lerp(color, Palette.Ink, 0.25f))))
            drawLine(Color.White.copy(alpha = 0.35f), Offset(s + o * 1.5f, o * 1.6f), Offset(size.width - o * 2.5f, o * 1.6f), 1.5.dp.toPx())
        }.padding(start = 16.dp, end = 20.dp, top = 3.dp, bottom = 4.dp),
    ) {
        Label(text.uppercase(), pixel(15.sp, Color.White).copy(letterSpacing = 0.8.sp), maxLines = 1)
    }
}

@Composable
fun Stars(count: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) {
            if (it < count) Sprite("ic_star", Modifier.size(size)) else Sprite("ic_star_off", Modifier.size(size), tint = Palette.Line)
        }
    }
}

@Composable
fun IconButton(icon: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Palette.Text) {
    RoundButton(icon, label, onClick, modifier.size(44.dp), Palette.PanelHi, tint, 22.dp)
}

/** A round 3D button holding one icon. */
@Composable
fun RoundButton(icon: String, label: String, onClick: () -> Unit, modifier: Modifier, face: Color, tint: Color, iconSize: Dp) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink by animateDpAsState(if (pressed) 3.dp else 0.dp, tween(70), label = "press")
    Box(
        modifier.drawBehind { gameButton(face, 3.dp.toPx(), sink.toPx(), size.minDimension / 2) }
            .clickable(interaction, indication = null, onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Sprite(icon, Modifier.offset(y = sink - 1.5.dp).size(iconSize), tint = if (icon.isSymbol()) tint else null) }
}

/** A slowly turning, softly fading fan of light behind something worth celebrating. */
@Composable
fun Sunburst(color: Color, modifier: Modifier = Modifier) {
    val turn by rememberInfiniteTransition(label = "sunburst")
        .animateFloat(0f, 360f, infiniteRepeatable(tween(30_000, easing = LinearEasing)), label = "turn")
    Canvas(modifier) {
        val r = size.maxDimension
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * 0.9f), Color.Transparent), center, r * 0.45f), r * 0.45f)
        rotate(turn) {
            for (i in 0 until 12) {
                val a0 = Math.toRadians(i * 30.0)
                val a1 = Math.toRadians(i * 30.0 + 9.0)
                drawPath(
                    Path().apply {
                        moveTo(center.x, center.y)
                        lineTo(center.x + r * cos(a0).toFloat(), center.y + r * sin(a0).toFloat())
                        lineTo(center.x + r * cos(a1).toFloat(), center.y + r * sin(a1).toFloat())
                        close()
                    },
                    Brush.radialGradient(listOf(color.copy(alpha = color.alpha * 0.5f), Color.Transparent), center, r * 0.6f),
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
    Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp), Alignment.Center) {
        Label(text.uppercase(), pixel(24.sp, Palette.Title), Modifier.padding(horizontal = 44.dp), maxLines = 1)
        RoundButton("ic_close", "Close", onClose, Modifier.align(Alignment.CenterEnd).size(38.dp), Palette.Red, Palette.Text, 18.dp)
    }
}

/** A thin rule between rows of a list. */
@Composable
fun Divider() {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(2.dp).drawBehind {
            drawRect(Palette.Ink.copy(alpha = 0.55f), size = Size(size.width, size.height / 2))
            drawRect(Color.White.copy(alpha = 0.07f), Offset(0f, size.height / 2), Size(size.width, size.height / 2))
        },
    )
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
    Column(modifier.fillMaxWidth().pixelBox(Palette.Panel, border, px = 5.dp).padding(Px).padding(12.dp)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = content)
        if (footer != null) {
            Spacer(Modifier.height(10.dp))
            footer()
        }
    }
}
