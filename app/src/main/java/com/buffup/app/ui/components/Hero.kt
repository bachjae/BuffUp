package com.buffup.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.buffup.app.game.HeroLook
import com.buffup.app.ui.theme.Palette
import kotlin.math.roundToInt

/**
 * Layout of every character strip produced by tools/lpc/build.py: square frames, with the
 * character in the middle [CELL] pixels and room around it for weapon swings.
 */
object Strip {
    const val FRAME = 160
    const val CELL = 64
    const val STAND = 0
    val WALK = 1..8
    val SLASH = 9..14
    val CAST = 15..21
    val HURT = 22..27
    const val COUNT = 28

    /** How much larger than its box a character is drawn, so the figure fills the box. */
    const val ZOOM = 1.35f
    /** Where the feet are within the cell, top to bottom. */
    const val FEET = 62f / 64f
}

/**
 * Draws one frame of a character strip so that the character's cell fills the canvas, anchored
 * at the feet. Weapon swings may spill outside the box; that is intended.
 */
fun DrawScope.drawStripFrame(
    strip: ImageBitmap,
    frame: Int,
    frameSize: Int = strip.height,
    colorFilter: ColorFilter? = null,
    alpha: Float = 1f,
) {
    val box = minOf(size.width, size.height)
    val scale = box * Strip.ZOOM / Strip.CELL
    val side = (frameSize * scale).roundToInt()
    val pad = (frameSize - Strip.CELL) / 2f
    // Put the cell's feet on the bottom-centre of the box.
    val left = size.width / 2 - (pad + Strip.CELL / 2f) * scale
    val top = size.height - (pad + Strip.CELL * Strip.FEET) * scale
    drawImage(
        image = strip,
        srcOffset = IntOffset(frame * frameSize, 0),
        srcSize = IntSize(frameSize, frameSize),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(side, side),
        colorFilter = colorFilter,
        alpha = alpha,
        filterQuality = FilterQuality.None,
    )
}

/**
 * Builds the hero from the layer strips in assets/hero. Layers are drawn back to front:
 * weapon parts behind the body, body, outfit, hair, headgear, weapon parts in front.
 */
internal object HeroPainter {
    private const val BALD = 8
    /** Headgear that covers the whole head, so hair must not poke through it. */
    private val COVERS_HAIR = setOf(5, 6)

    private val strips = LruCache<HeroLook, ImageBitmap>(3)
    private val stills = LruCache<HeroLook, ImageBitmap>(64)

    private fun layers(look: HeroLook): List<String> = buildList {
        if (look.weapon > 0) add("weapon_${look.weapon}_behind")
        add("body_${look.body}_${look.skin}")
        add("outfit_${look.body}_${look.outfit}")
        if (look.hair < BALD && look.accessory !in COVERS_HAIR) add("hair_${look.hair}_${look.hairColor}")
        if (look.accessory > 0) add("hat_${look.accessory}")
        if (look.weapon > 0) add("weapon_${look.weapon}_front")
    }

    private fun compose(context: Context, look: HeroLook, frames: Int): ImageBitmap {
        val out = Bitmap.createBitmap(frames * Strip.FRAME, Strip.FRAME, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        val area = Rect(0, 0, out.width, out.height)
        for (name in layers(look)) {
            val layer = runCatching {
                context.assets.open("hero/$name.png").use { BitmapFactory.decodeStream(it) }
            }.getOrNull() ?: continue
            canvas.drawBitmap(layer, area, area, null)
            layer.recycle()
        }
        return out.asImageBitmap()
    }

    /** Every animation frame. Large, so only a few looks are kept. */
    fun strip(context: Context, look: HeroLook): ImageBitmap =
        strips.get(look) ?: compose(context.applicationContext, look, Strip.COUNT).also { strips.put(look, it) }

    /** Just the standing frame, for wardrobe tiles and other places with many heroes at once. */
    fun still(context: Context, look: HeroLook): ImageBitmap =
        stills.get(look) ?: compose(context.applicationContext, look, 1).also { stills.put(look, it) }
}

/** The hero as currently dressed, standing still. Use [HeroActor] wherever it should move. */
@Composable
fun HeroSprite(look: HeroLook, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(look) { HeroPainter.still(context, look) }
    Canvas(modifier) { drawStripFrame(bitmap, 0) }
}

/** Size of every backdrop made by tools/scenes/build.py, and where its walking path is. */
private const val SCENE_W = 384f
private const val SCENE_H = 216f
private const val SCENE_PATH_FROM_BOTTOM = 26f

/**
 * A backdrop. It is cropped from the bottom so the ground is always visible. [content] gets
 * the height of the walking path above the bottom edge: pad characters by it and they stand
 * on the path whatever size the scene is drawn at.
 */
@Composable
fun Scene(art: String, modifier: Modifier = Modifier, dim: Float = 0f, content: @Composable BoxScope.(ground: Dp) -> Unit) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val scale = maxOf(maxWidth.value / SCENE_W, maxHeight.value / SCENE_H)
        Image(
            artBitmap(art), contentDescription = null, modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter, filterQuality = FilterQuality.None,
        )
        if (dim > 0f) Canvas(Modifier.matchParentSize()) { drawRect(Color.Black.copy(alpha = dim)) }
        content((SCENE_PATH_FROM_BOTTOM * scale).dp)
    }
}

/** A soft oval under a character so it sits on the ground instead of floating. */
@Composable
fun GroundShadow(modifier: Modifier = Modifier) {
    Canvas(modifier) { drawOval(Palette.Ink.copy(alpha = 0.35f)) }
}
