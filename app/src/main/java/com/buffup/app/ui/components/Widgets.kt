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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.buffup.app.ui.theme.onColor
import com.buffup.app.ui.theme.overArt
import com.buffup.app.ui.theme.pixel
import kotlin.math.cos
import kotlin.math.sin

/** Base unit of the UI frame; corner radii and insets are multiples of it. */
val Px = 3.dp

/**
 * Text. [outline] is a hint that the text sits over artwork; it gets a soft shadow there
 * rather than a stroke.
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
    var base = if (align != null) style.copy(textAlign = align) else style
    if (outline != null && style.shadow == null) base = base.overArt()
    val fit = if (maxLines == 1) {
        TextAutoSize.StepBased(minFontSize = base.fontSize * 0.55f, maxFontSize = base.fontSize, stepSize = 0.5.sp)
    } else null
    BasicText(text, modifier, style = base, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fit)
}

/**
 * The surface every card, button and chip shares: a flat rounded fill with a hairline edge a
 * shade lighter, so layers read without heavy shadows. [bevel] off gives a recessed well
 * instead: a shade darker, no edge.
 */
fun Modifier.pixelBox(
    fill: Color,
    border: Color = Palette.Ink,
    bevel: Boolean = true,
    px: Dp = Px,
): Modifier = drawBehind {
    val r = CornerRadius(px.toPx() * 4.5f)
    val edge = 1.dp.toPx()
    val highlight = border != Palette.Ink
    drawRoundRect(if (bevel) fill else lerp(fill, Color.Black, 0.18f), cornerRadius = r)
    val line = when {
        highlight -> border
        bevel -> lerp(fill, Color.White, 0.09f)
        else -> null
    }
    if (line != null) {
        val w = if (highlight) edge * 2 else edge
        drawRoundRect(
            line, Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
            CornerRadius(r.x - w / 2), style = Stroke(w),
        )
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

/** A solid pill button that dips slightly while pressed. */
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
    val face = if (enabled) color else Palette.PanelHi
    val ink = if (enabled) face.onColor() else Palette.TextDim
    val scale by animateFloatAsState(if (pressed && enabled) 0.96f else 1f, tween(90), label = "press")
    Row(
        modifier
            .defaultMinSize(minWidth = 48.dp)
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind { drawRoundRect(face, cornerRadius = CornerRadius(size.height / 2)) }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Sprite(icon, Modifier.size((fontSize + 2).dp), tint = iconTint ?: if (icon.isSymbol()) ink else null)
            if (text.isNotEmpty()) Spacer(Modifier.width(8.dp))
        }
        if (text.isNotEmpty()) {
            Label(text.uppercase(), pixel(fontSize.sp, ink).copy(letterSpacing = 0.8.sp), maxLines = 1)
        }
    }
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
            drawRoundRect(Palette.Line, cornerRadius = r)
            if (shown > 0f) {
                val w = (size.width * shown).coerceAtLeast(size.height)
                drawRoundRect(color, size = Size(w, size.height), cornerRadius = r)
            }
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** An icon and a value in a pill, e.g. gold or streak. */
@Composable
fun Counter(icon: String, text: String, modifier: Modifier = Modifier, color: Color = Palette.Text) {
    Row(
        modifier.height(34.dp).pixelBox(Palette.Panel, px = 2.dp).padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(icon, Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Label(text, pixel(16.sp, color), maxLines = 1)
    }
}

/** A small tinted chip. */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Label(
        text.uppercase(), pixel(11.sp, lerp(color, Color.White, 0.25f)).copy(letterSpacing = 0.6.sp), maxLines = 1,
        modifier = modifier
            .drawBehind { drawRoundRect(color.copy(alpha = 0.2f), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Label(
        text.uppercase(), body(12.sp, Palette.TextDim, bold = true).copy(letterSpacing = 1.2.sp),
        modifier.padding(top = 8.dp, bottom = 2.dp), maxLines = 1,
    )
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
    Box(
        modifier.size(44.dp).drawBehind { drawCircle(Palette.PanelHi.copy(alpha = 0.85f)) }
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Sprite(icon, Modifier.size(22.dp), tint = if (icon.isSymbol()) tint else null) }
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
        Label(text.uppercase(), pixel(22.sp, Palette.Title), Modifier.padding(horizontal = 44.dp), maxLines = 1)
        Box(
            Modifier.align(Alignment.CenterEnd).size(36.dp).drawBehind { drawCircle(Palette.PanelHi) }
                .clickable(onClickLabel = "Close", role = Role.Button, onClick = onClose),
            Alignment.Center,
        ) { Sprite("ic_close", Modifier.size(18.dp), tint = Palette.TextDim) }
    }
}

/** A thin rule between rows of a list. */
@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(1.dp).drawBehind { drawRect(Palette.Line) })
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
