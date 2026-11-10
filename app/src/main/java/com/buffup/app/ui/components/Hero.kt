package com.buffup.app.ui.components

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.buffup.app.R
import com.buffup.app.game.HeroLook
import com.buffup.app.ui.theme.Palette
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Builds the hero from layers of the parts atlas (see tools/sprites/hero_parts.py for the
 * row layout) and outlines the result, so any combination of parts gets one clean border.
 */
private object HeroPainter {
    const val TILE = 24
    private const val ROW_BODY = 0
    private const val ROW_HAIR = 1
    private const val ROW_OUTFIT = 6
    private const val ROW_ACCESSORY = 8
    private const val ROW_WEAPON = 9
    private const val DRAWN_HAIR_STYLES = 5
    private const val OUTLINE = 0xFF181028.toInt()

    private var atlas: IntArray? = null
    private var atlasWidth = 0
    private val cache = HashMap<HeroLook, ImageBitmap>()

    fun render(res: Resources, look: HeroLook): ImageBitmap = cache.getOrPut(look) {
        val src = atlas ?: BitmapFactory.decodeResource(
            res, R.drawable.hero_parts, BitmapFactory.Options().apply { inScaled = false },
        ).let { bmp ->
            atlasWidth = bmp.width
            IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
        }.also { atlas = it }

        val out = IntArray(TILE * TILE)
        fun layer(row: Int, col: Int) {
            for (y in 0 until TILE) for (x in 0 until TILE) {
                val c = src[(row * TILE + y) * atlasWidth + col * TILE + x]
                if (c ushr 24 != 0) out[y * TILE + x] = c
            }
        }
        layer(ROW_BODY, look.body * HeroLook.SKINS + look.skin)
        layer(ROW_OUTFIT + look.body, look.outfit)
        if (look.hair < DRAWN_HAIR_STYLES) layer(ROW_HAIR + look.hair, look.hairColor)
        layer(ROW_ACCESSORY, look.accessory)
        layer(ROW_WEAPON + look.body, look.weapon)

        val body = out.copyOf()
        fun solid(x: Int, y: Int) = x in 0 until TILE && y in 0 until TILE && body[y * TILE + x] != 0
        for (y in 0 until TILE) for (x in 0 until TILE) {
            if (!solid(x, y) && (solid(x + 1, y) || solid(x - 1, y) || solid(x, y + 1) || solid(x, y - 1))) {
                out[y * TILE + x] = OUTLINE
            }
        }
        Bitmap.createBitmap(out, TILE, TILE, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/** The player's hero as currently dressed. [bob] makes it bounce on the spot. */
@Composable
fun HeroSprite(look: HeroLook, modifier: Modifier = Modifier, bob: Boolean = false, tint: Color? = null) {
    val res = LocalContext.current.resources
    val bitmap = remember(look) { HeroPainter.render(res, look) }
    val lift = if (bob) {
        val t by rememberInfiniteTransition(label = "bob").animateFloat(
            0f, 1f,
            infiniteRepeatable(keyframes { durationMillis = 900; 0f at 0; 0f at 449; 1f at 450; 1f at 900 }, RepeatMode.Restart),
            label = "lift",
        )
        t
    } else 0f
    Canvas(modifier) {
        val side = min(size.width, size.height)
        val unit = side / HeroPainter.TILE
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(((size.width - side) / 2).roundToInt(), ((size.height - side) / 2 - lift * unit).roundToInt()),
            dstSize = IntSize(side.roundToInt(), side.roundToInt()),
            colorFilter = tint?.let { androidx.compose.ui.graphics.ColorFilter.tint(it, androidx.compose.ui.graphics.BlendMode.SrcIn) },
            filterQuality = FilterQuality.None,
        )
    }
}

/**
 * A zone backdrop. It is cropped from the bottom so the ground and path are always visible;
 * content is laid out on top, with the path roughly [PATH_BIAS] of the way down.
 */
@Composable
fun Scene(art: String, modifier: Modifier = Modifier, dim: Float = 0f, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.clipToBounds()) {
        Image(
            artBitmap(art), contentDescription = null, modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter, filterQuality = FilterQuality.None,
        )
        if (dim > 0f) Canvas(Modifier.matchParentSize()) { drawRect(Color.Black.copy(alpha = dim)) }
        content()
    }
}

/** A soft oval under a character so it sits on the ground instead of floating. */
@Composable
fun GroundShadow(modifier: Modifier = Modifier) {
    Canvas(modifier) { drawOval(Palette.Ink.copy(alpha = 0.35f)) }
}
