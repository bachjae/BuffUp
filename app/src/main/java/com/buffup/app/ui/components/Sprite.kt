package com.buffup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.buffup.app.R
import kotlinx.coroutines.delay
import kotlin.math.min

/** Game code refers to art by name so it stays free of Android resources. */
private val ART = mapOf(
    "m_slime" to R.drawable.m_slime, "m_bat" to R.drawable.m_bat, "m_shroom" to R.drawable.m_shroom,
    "m_crab" to R.drawable.m_crab, "m_golem" to R.drawable.m_golem, "m_spider" to R.drawable.m_spider,
    "m_jelly" to R.drawable.m_jelly, "m_ghost" to R.drawable.m_ghost, "m_goblin" to R.drawable.m_goblin,
    "m_dragon" to R.drawable.m_dragon, "m_snowman" to R.drawable.m_snowman, "m_ogre" to R.drawable.m_ogre,
    "m_sloth" to R.drawable.m_sloth, "m_wraith" to R.drawable.m_wraith, "m_titan" to R.drawable.m_titan,
    "m_dummy" to R.drawable.m_dummy,
    "r_gauntlets" to R.drawable.r_gauntlets, "r_boots" to R.drawable.r_boots, "r_belt" to R.drawable.r_belt,
    "r_band" to R.drawable.r_band, "r_charm" to R.drawable.r_charm, "r_hourglass" to R.drawable.r_hourglass,
    "r_coin" to R.drawable.r_coin, "r_lens" to R.drawable.r_lens, "r_plate" to R.drawable.r_plate,
    "ex_pushup" to R.drawable.ex_pushup, "ex_squat" to R.drawable.ex_squat,
    "ex_situp" to R.drawable.ex_situp, "ex_jack" to R.drawable.ex_jack,
    "zone_meadow" to R.drawable.zone_meadow, "zone_cavern" to R.drawable.zone_cavern,
    "zone_mountain" to R.drawable.zone_mountain,
    "ic_coin" to R.drawable.ic_coin, "ic_heart" to R.drawable.ic_heart, "ic_star" to R.drawable.ic_star,
    "ic_star_off" to R.drawable.ic_star_off, "ic_flame" to R.drawable.ic_flame, "ic_bolt" to R.drawable.ic_bolt,
    "ic_sword" to R.drawable.ic_sword, "ic_trophy" to R.drawable.ic_trophy, "ic_skull" to R.drawable.ic_skull,
    "ic_target" to R.drawable.ic_target, "ic_lock" to R.drawable.ic_lock, "ic_check" to R.drawable.ic_check,
    "ic_pause" to R.drawable.ic_pause, "ic_play" to R.drawable.ic_play, "ic_camera" to R.drawable.ic_camera,
    "ic_sound" to R.drawable.ic_sound, "ic_sound_off" to R.drawable.ic_sound_off, "ic_back" to R.drawable.ic_back,
    "ic_close" to R.drawable.ic_close, "ic_home" to R.drawable.ic_home, "ic_map" to R.drawable.ic_map,
    "ic_hero" to R.drawable.ic_hero, "ic_shop" to R.drawable.ic_shop,
    "ty_flying" to R.drawable.ty_flying, "ty_heavy" to R.drawable.ty_heavy,
    "ty_armored" to R.drawable.ty_armored, "ty_slippery" to R.drawable.ty_slippery,
    "ic_chest" to R.drawable.ic_chest, "ic_up" to R.drawable.ic_up, "ic_down" to R.drawable.ic_down,
)

fun artRes(art: String): Int = ART[art] ?: R.drawable.m_dummy

@Composable
fun artBitmap(art: String): ImageBitmap = ImageBitmap.imageResource(artRes(art))

/**
 * Draws pixel art with hard edges. Art wider than it is tall is a strip of square animation
 * frames, which loop unless a fixed [frame] is given.
 */
@Composable
fun Sprite(
    art: String,
    modifier: Modifier = Modifier,
    frame: Int? = null,
    frameMs: Long = 240,
    tint: Color? = null,
) {
    val bitmap = artBitmap(art)
    val frames = (bitmap.width / bitmap.height).coerceAtLeast(1)
    var tick by remember(art) { mutableIntStateOf(0) }
    if (frame == null && frames > 1) {
        LaunchedEffect(art, frameMs) {
            while (true) {
                delay(frameMs)
                tick = (tick + 1) % frames
            }
        }
    }
    val index = (frame ?: tick).coerceIn(0, frames - 1)
    Canvas(modifier) {
        val side = min(size.width, size.height).toInt()
        drawImage(
            image = bitmap,
            srcOffset = IntOffset(index * bitmap.height, 0),
            srcSize = IntSize(bitmap.height, bitmap.height),
            dstOffset = IntOffset(((size.width - side) / 2).toInt(), ((size.height - side) / 2).toInt()),
            dstSize = IntSize(side, side),
            colorFilter = tint?.let { ColorFilter.tint(it, BlendMode.SrcIn) },
            filterQuality = FilterQuality.None,
        )
    }
}
