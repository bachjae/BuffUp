package com.buffup.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import com.buffup.app.game.GameData
import com.buffup.app.game.HeroLook
import kotlin.math.PI
import kotlin.math.sin

/** How a character carries itself when nothing else is happening. */
enum class Mood { IDLE, CHEER, DOWN }

private const val LOOP_MS = 60_000
private const val NEVER = Long.MIN_VALUE / 2

/** Milliseconds on a clock that wraps once a minute; all frame choices are derived from it. */
@Composable
private fun animationClock(): Long {
    val t by rememberInfiniteTransition(label = "actor")
        .animateFloat(0f, LOOP_MS.toFloat(), infiniteRepeatable(tween(LOOP_MS, easing = LinearEasing)), label = "ms")
    return t.toLong()
}

/** Remembers when [key] last changed to a non-zero value, so a one-shot clip can play from there. */
@Composable
private fun triggeredAt(key: Any, active: Boolean, now: Long): Long {
    var at by remember { mutableLongStateOf(NEVER) }
    val current by rememberUpdatedState(now)
    LaunchedEffect(key) { at = if (active) current else NEVER }
    // The clock wrapped since the trigger: treat the clip as long finished.
    return if (now < at) NEVER else at
}

private val CHEER = listOf(15, 16, 17, 18, 19, 20, 21, 20, 19, 18, 17, 16)
private const val SLASH_MS = 70
private const val HURT_MS = 110

/**
 * Picks the strip frame for a character: collapsing wins over attacking, which wins over the
 * mood's idle loop. Returns the frame and a vertical bob in sprite pixels.
 */
private fun frameFor(now: Long, mood: Mood, moodAt: Long, attackAt: Long, attack: IntRange): Pair<Int, Int> {
    if (mood == Mood.DOWN) {
        val i = ((now - moodAt) / HURT_MS).coerceIn(0, 5).toInt()
        return Strip.HURT.first + i to 0
    }
    val swing = (now - attackAt) / SLASH_MS
    if (swing in 0..5) return (attack.first + swing.toInt()).coerceAtMost(attack.last) to 0
    return when (mood) {
        Mood.CHEER -> CHEER[((now / 100) % CHEER.size).toInt()] to if ((now / 300) % 2 == 0L) -3 else 0
        else -> Strip.STAND to if ((now / 550) % 2 == 0L) 0 else 1 // slow breathing bob
    }
}

/**
 * The hero, animated from LPC frames: breathes when idle, swings on each [attackKey] change,
 * flinches red on each [hurtKey] change, celebrates in [Mood.CHEER] and collapses in [Mood.DOWN].
 */
@Composable
fun HeroActor(
    look: HeroLook,
    modifier: Modifier = Modifier,
    attackKey: Int = 0,
    hurtKey: Int = 0,
    mood: Mood = Mood.IDLE,
) {
    val context = LocalContext.current
    val strip = remember(look) { HeroPainter.strip(context, look) }
    // A staff has no swing drawn for it, so the hero casts with it instead.
    val attack = if (look.weapon == GameData.WEAPON_STAFF) Strip.CAST else Strip.SLASH
    Actor(strip, modifier, facing = 1, attackKey = attackKey, hitKey = hurtKey, mood = mood, hitTint = Color(0xFFFF7080), attack = attack)
}

/**
 * A monster, animated from LPC frames: breathes (or hovers, if [flying]), recoils white on
 * each [hitKey] change, swings on each [attackKey] change, and collapses once [dead].
 */
@Composable
fun MonsterActor(
    art: String,
    modifier: Modifier = Modifier,
    flying: Boolean = false,
    hitKey: Int = 0,
    attackKey: Int = 0,
    dead: Boolean = false,
) {
    val strip = ImageBitmap.imageResource(stripRes(art))
    Actor(
        strip, modifier, facing = -1, attackKey = attackKey, hitKey = hitKey,
        mood = if (dead) Mood.DOWN else Mood.IDLE, hitTint = null, flying = flying, fadeWhenDown = true,
    )
}

@Composable
private fun Actor(
    strip: ImageBitmap,
    modifier: Modifier,
    facing: Int,
    attackKey: Int,
    hitKey: Int,
    mood: Mood,
    hitTint: Color?,
    flying: Boolean = false,
    fadeWhenDown: Boolean = false,
    attack: IntRange = Strip.SLASH,
) {
    val now = animationClock()
    val attackAt = triggeredAt(attackKey, attackKey != 0, now)
    val hitAt = triggeredAt(hitKey, hitKey != 0, now)
    val moodAt = triggeredAt(mood, true, now)

    Canvas(modifier) {
        val unit = minOf(size.width, size.height) * Strip.ZOOM / Strip.CELL
        val (frame, bob) = frameFor(now, mood, moodAt, attackAt, attack)
        val down = mood == Mood.DOWN

        var dx = 0f
        var dy = bob * unit
        if (flying && !down) dy = (-6 + 3 * sin(now / 1000f * 2 * PI)).toFloat() * unit

        // Step toward the opponent while swinging.
        val swing = (now - attackAt).toFloat() / (6 * SLASH_MS)
        if (swing in 0f..1f && !down) dx += facing * sin(swing * PI).toFloat() * 10 * unit

        // Knocked back and shaking for a moment after being hit.
        val hit = 1f - ((now - hitAt) / 320f).coerceIn(0f, 1f)
        if (hit > 0f && !down) dx -= facing * (hit * 4 + sin(hit * 28f) * hit * 2) * unit

        val filter = when {
            hit > 0.55f && !down -> if (hitTint != null) ColorFilter.tint(hitTint, BlendMode.Modulate)
            else ColorFilter.tint(Color.White, BlendMode.SrcIn)
            else -> null
        }
        val fallen = ((now - moodAt) / 900f).coerceIn(0f, 1f)
        translate(dx, dy) {
            drawStripFrame(strip, frame, colorFilter = filter, alpha = if (down && fadeWhenDown) 1f - 0.5f * fallen else 1f)
        }
    }
}
