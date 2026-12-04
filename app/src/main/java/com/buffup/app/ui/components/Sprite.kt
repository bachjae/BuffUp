package com.buffup.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import com.buffup.app.R

/**
 * Game code refers to art by name so it stays free of Android resources. All of it is vector
 * art built by tools/art/build.py: full-colour pictures for monsters, items and rewards, and
 * single-colour interface icons.
 */
private val PICTURES = mapOf(
    "mob_goblin" to R.drawable.mob_goblin, "mob_imp" to R.drawable.mob_imp, "mob_boar" to R.drawable.mob_boar,
    "mob_rat" to R.drawable.mob_rat, "mob_sheep" to R.drawable.mob_sheep,
    "mob_rabbit" to R.drawable.mob_rabbit, "mob_troll" to R.drawable.mob_troll,
    "mob_bat" to R.drawable.mob_bat, "mob_vampire" to R.drawable.mob_vampire,
    "mob_zombie" to R.drawable.mob_zombie, "mob_skeleton" to R.drawable.mob_skeleton,
    "mob_pig" to R.drawable.mob_pig, "mob_mouse" to R.drawable.mob_mouse,
    "mob_minotaur" to R.drawable.mob_minotaur, "mob_sprite" to R.drawable.mob_sprite,
    "mob_wolf" to R.drawable.mob_wolf, "mob_moth" to R.drawable.mob_moth,
    "mob_lizard" to R.drawable.mob_lizard, "mob_shaman" to R.drawable.mob_shaman,
    "mob_orc" to R.drawable.mob_orc, "mob_franken" to R.drawable.mob_franken,
    "mob_drake" to R.drawable.mob_drake, "mob_ogre" to R.drawable.mob_ogre, "mob_wasp" to R.drawable.mob_wasp,
    "mob_warthog" to R.drawable.mob_warthog, "mob_alien" to R.drawable.mob_alien,
    "mob_knight" to R.drawable.mob_knight, "mob_dragon" to R.drawable.mob_dragon,
    "mob_ghoul" to R.drawable.mob_ghoul, "mob_golem" to R.drawable.mob_golem,
    "mob_reaper" to R.drawable.mob_reaper, "mob_lunar" to R.drawable.mob_lunar,
    "mob_titan" to R.drawable.mob_titan, "mob_dummy" to R.drawable.mob_dummy,
    "r_gauntlets" to R.drawable.r_gauntlets, "r_boots" to R.drawable.r_boots, "r_belt" to R.drawable.r_belt,
    "r_band" to R.drawable.r_band, "r_charm" to R.drawable.r_charm, "r_hourglass" to R.drawable.r_hourglass,
    "r_coin" to R.drawable.r_coin, "r_wind" to R.drawable.r_wind, "r_lens" to R.drawable.r_lens,
    "r_bracer" to R.drawable.r_bracer, "r_drum" to R.drawable.r_drum, "r_plate" to R.drawable.r_plate,
    "ty_flying" to R.drawable.ty_flying, "ty_heavy" to R.drawable.ty_heavy,
    "ty_armored" to R.drawable.ty_armored, "ty_slippery" to R.drawable.ty_slippery,
   
    "ic_coin" to R.drawable.ic_coin, "ic_heart" to R.drawable.ic_heart,
    "ic_star" to R.drawable.ic_star, "ic_flame" to R.drawable.ic_flame, "ic_bolt" to R.drawable.ic_bolt,
    "ic_trophy" to R.drawable.ic_trophy, "ic_skull" to R.drawable.ic_skull, "ic_chest" to R.drawable.ic_chest,
    "ic_sword" to R.drawable.ic_sword, "ic_freeze" to R.drawable.ic_freeze, "ic_medal" to R.drawable.ic_medal,
    "ic_gem" to R.drawable.ic_gem,
)

/** Single-colour icons, drawn white unless tinted. */
private val SYMBOLS = mapOf(
    "ex_pushup" to R.drawable.ex_pushup, "ex_squat" to R.drawable.ex_squat, "ex_situp" to R.drawable.ex_situp, "ex_jack" to R.drawable.ex_jack,
    "ic_lock" to R.drawable.ic_lock, "ic_check" to R.drawable.ic_check, "ic_pause" to R.drawable.ic_pause,
    "ic_play" to R.drawable.ic_play, "ic_camera" to R.drawable.ic_camera, "ic_sound" to R.drawable.ic_sound,
    "ic_sound_off" to R.drawable.ic_sound_off, "ic_back" to R.drawable.ic_back,
    "ic_close" to R.drawable.ic_close, "ic_home" to R.drawable.ic_home, "ic_map" to R.drawable.ic_map,
    "ic_hero" to R.drawable.ic_hero, "ic_shop" to R.drawable.ic_shop, "ic_up" to R.drawable.ic_up,
    "ic_down" to R.drawable.ic_down, "ic_tower" to R.drawable.ic_tower, "ic_clock" to R.drawable.ic_clock,
    "ic_dumbbell" to R.drawable.ic_dumbbell, "ic_gear" to R.drawable.ic_gear,
    "ic_target" to R.drawable.ic_target, "ic_star_off" to R.drawable.ic_star_off,
    "ic_add" to R.drawable.ic_add, "ic_remove" to R.drawable.ic_remove, "ic_chart" to R.drawable.ic_chart,
    "ic_bell" to R.drawable.ic_bell, "ic_edit" to R.drawable.ic_edit, "ic_delete" to R.drawable.ic_delete,
    "ic_history" to R.drawable.ic_history, "ic_search" to R.drawable.ic_search,
    "ic_chevron" to R.drawable.ic_chevron, "ic_swap" to R.drawable.ic_swap, "ic_today" to R.drawable.ic_today,
)

/** True when [art] names a drawable, rather than falling back to the placeholder. */
fun hasArt(art: String): Boolean = art in PICTURES || art in SYMBOLS

fun artRes(art: String): Int = PICTURES[art] ?: SYMBOLS[art] ?: R.drawable.mob_dummy

/** True for a single-colour interface icon, which should be tinted to match its text. */
fun String.isSymbol(): Boolean = this in SYMBOLS

/**
 * Draws a piece of art by name, scaled to fit. [tint] recolours the whole shape, which suits
 * icons and silhouettes. [frame] and [frameMs] are kept for callers written for animation
 * strips; vector art has a single frame.
 */
@Composable
fun Sprite(
    art: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") frame: Int? = null,
    @Suppress("UNUSED_PARAMETER") frameMs: Long = 240,
    tint: Color? = null,
) {
    Image(
        painterResource(artRes(art)), contentDescription = null, modifier = modifier,
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}
