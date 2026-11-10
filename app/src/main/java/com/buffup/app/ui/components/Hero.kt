package com.buffup.app.ui.components

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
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
internal object HeroPainter {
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
    private const val ACCESSORY_SHADES = 3
    private val cache = HashMap<Pair<HeroLook, Boolean>, ImageBitmap>()

    /** [blink] closes the eyes, for the idle animation and for a knocked-out hero. */
    fun render(res: Resources, look: HeroLook, blink: Boolean = false): ImageBitmap = cache.getOrPut(look to blink) {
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
        if (blink && look.accessory != ACCESSORY_SHADES) {
            // Eyes are the same two pixels on every body: lid the top one with the skin beside it.
            val lid = out[7 * TILE + 11]
            out[7 * TILE + 10] = lid
            out[7 * TILE + 13] = lid
        }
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

/** The hero as currently dressed, standing still. Use [HeroActor] wherever it should move. */
@Composable
fun HeroSprite(look: HeroLook, modifier: Modifier = Modifier) {
    val res = LocalContext.current.resources
    val bitmap = remember(look) { HeroPainter.render(res, look) }
    Canvas(modifier) {
        val side = min(size.width, size.height)
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(((size.width - side) / 2).roundToInt(), ((size.height - side) / 2).roundToInt()),
            dstSize = IntSize(side.roundToInt(), side.roundToInt()),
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
