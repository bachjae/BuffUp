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
import kotlin.math.min
import kotlinx.coroutines.delay

/** Game code refers to art by name so it stays free of Android resources. */
private val ART = mapOf(
    "mob_goblin" to R.drawable.mob_goblin,
    "mob_imp" to R.drawable.mob_imp,
    "mob_boar" to R.drawable.mob_boar,
    "mob_rat" to R.drawable.mob_rat,
    "mob_troll" to R.drawable.mob_troll,
    "mob_vampire" to R.drawable.mob_vampire,
    "mob_zombie" to R.drawable.mob_zombie,
    "mob_skeleton" to R.drawable.mob_skeleton,
    "mob_pig" to R.drawable.mob_pig,
    "mob_minotaur" to R.drawable.mob_minotaur,
    "mob_drake" to R.drawable.mob_drake,
    "mob_orc" to R.drawable.mob_orc,
    "mob_franken" to R.drawable.mob_franken,
    "mob_reaper" to R.drawable.mob_reaper,
    "mob_titan" to R.drawable.mob_titan,
    "mob_dummy" to R.drawable.mob_dummy,
    "mob_sheep" to R.drawable.mob_sheep,
    "mob_rabbit" to R.drawable.mob_rabbit,
    "mob_mouse" to R.drawable.mob_mouse,
    "mob_lizard" to R.drawable.mob_lizard,
    "mob_wolf" to R.drawable.mob_wolf,
    "mob_alien" to R.drawable.mob_alien,
    "mob_moth" to R.drawable.mob_moth,
    "mob_sprite" to R.drawable.mob_sprite,
    "mob_wasp" to R.drawable.mob_wasp,
    "mob_shaman" to R.drawable.mob_shaman,
    "mob_knight" to R.drawable.mob_knight,
    "mob_ogre" to R.drawable.mob_ogre,
    "mob_ghoul" to R.drawable.mob_ghoul,
    "mob_bat" to R.drawable.mob_bat,
    "mob_warthog" to R.drawable.mob_warthog,
    "mob_lunar" to R.drawable.mob_lunar,
    "mob_golem" to R.drawable.mob_golem,
    "mob_dragon" to R.drawable.mob_dragon,
    "r_gauntlets" to R.drawable.r_gauntlets, "r_boots" to R.drawable.r_boots, "r_belt" to R.drawable.r_belt,
    "r_band" to R.drawable.r_band, "r_charm" to R.drawable.r_charm, "r_hourglass" to R.drawable.r_hourglass,
    "r_coin" to R.drawable.r_coin, "r_lens" to R.drawable.r_lens, "r_plate" to R.drawable.r_plate,
    "r_wind" to R.drawable.r_wind, "r_bracer" to R.drawable.r_bracer, "r_drum" to R.drawable.r_drum,
    "ex_pushup" to R.drawable.ex_pushup, "ex_squat" to R.drawable.ex_squat, "ex_situp" to R.drawable.ex_situp,
    "ex_jack" to R.drawable.ex_jack, "zone_meadow" to R.drawable.zone_meadow, "zone_cavern" to R.drawable.zone_cavern,
    "zone_mountain" to R.drawable.zone_mountain, "zone_cliffs" to R.drawable.zone_cliffs, "zone_works" to R.drawable.zone_works,
    "zone_crypt" to R.drawable.zone_crypt, "scene_town" to R.drawable.scene_town, "ic_coin" to R.drawable.ic_coin,
    "ic_heart" to R.drawable.ic_heart, "ic_star" to R.drawable.ic_star, "ic_star_off" to R.drawable.ic_star_off,
    "ic_flame" to R.drawable.ic_flame, "ic_bolt" to R.drawable.ic_bolt, "ic_sword" to R.drawable.ic_sword,
    "ic_trophy" to R.drawable.ic_trophy, "ic_skull" to R.drawable.ic_skull, "ic_target" to R.drawable.ic_target,
    "ic_lock" to R.drawable.ic_lock, "ic_check" to R.drawable.ic_check, "ic_pause" to R.drawable.ic_pause,
    "ic_play" to R.drawable.ic_play, "ic_camera" to R.drawable.ic_camera, "ic_sound" to R.drawable.ic_sound,
    "ic_sound_off" to R.drawable.ic_sound_off, "ic_back" to R.drawable.ic_back, "ic_close" to R.drawable.ic_close,
    "ic_home" to R.drawable.ic_home, "ic_map" to R.drawable.ic_map, "ic_hero" to R.drawable.ic_hero,
    "ic_shop" to R.drawable.ic_shop, "ty_flying" to R.drawable.ty_flying, "ty_heavy" to R.drawable.ty_heavy,
    "ty_armored" to R.drawable.ty_armored, "ty_slippery" to R.drawable.ty_slippery, "ic_chest" to R.drawable.ic_chest,
    "ic_up" to R.drawable.ic_up, "ic_down" to R.drawable.ic_down, "ic_tower" to R.drawable.ic_tower,
    "ic_clock" to R.drawable.ic_clock, "ic_dumbbell" to R.drawable.ic_dumbbell, "ic_gear" to R.drawable.ic_gear,
)

/** True when [art] names a drawable, rather than falling back to the placeholder. */
fun hasArt(art: String): Boolean = art in ART

fun artRes(art: String): Int = ART[art] ?: R.drawable.mob_dummy

/** Animation strips for monsters, keyed by the same name as their still image. */
private val STRIPS = mapOf(
    "mob_goblin" to R.drawable.mob_goblin_strip,
    "mob_imp" to R.drawable.mob_imp_strip,
    "mob_boar" to R.drawable.mob_boar_strip,
    "mob_rat" to R.drawable.mob_rat_strip,
    "mob_troll" to R.drawable.mob_troll_strip,
    "mob_vampire" to R.drawable.mob_vampire_strip,
    "mob_zombie" to R.drawable.mob_zombie_strip,
    "mob_skeleton" to R.drawable.mob_skeleton_strip,
    "mob_pig" to R.drawable.mob_pig_strip,
    "mob_minotaur" to R.drawable.mob_minotaur_strip,
    "mob_drake" to R.drawable.mob_drake_strip,
    "mob_orc" to R.drawable.mob_orc_strip,
    "mob_franken" to R.drawable.mob_franken_strip,
    "mob_reaper" to R.drawable.mob_reaper_strip,
    "mob_titan" to R.drawable.mob_titan_strip,
    "mob_dummy" to R.drawable.mob_dummy_strip,
    "mob_sheep" to R.drawable.mob_sheep_strip,
    "mob_rabbit" to R.drawable.mob_rabbit_strip,
    "mob_mouse" to R.drawable.mob_mouse_strip,
    "mob_lizard" to R.drawable.mob_lizard_strip,
    "mob_wolf" to R.drawable.mob_wolf_strip,
    "mob_alien" to R.drawable.mob_alien_strip,
    "mob_moth" to R.drawable.mob_moth_strip,
    "mob_sprite" to R.drawable.mob_sprite_strip,
    "mob_wasp" to R.drawable.mob_wasp_strip,
    "mob_shaman" to R.drawable.mob_shaman_strip,
    "mob_knight" to R.drawable.mob_knight_strip,
    "mob_ogre" to R.drawable.mob_ogre_strip,
    "mob_ghoul" to R.drawable.mob_ghoul_strip,
    "mob_bat" to R.drawable.mob_bat_strip,
    "mob_warthog" to R.drawable.mob_warthog_strip,
    "mob_lunar" to R.drawable.mob_lunar_strip,
    "mob_golem" to R.drawable.mob_golem_strip,
    "mob_dragon" to R.drawable.mob_dragon_strip,
)

fun hasStrip(art: String): Boolean = art in STRIPS

fun stripRes(art: String): Int = STRIPS[art] ?: R.drawable.mob_dummy_strip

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
