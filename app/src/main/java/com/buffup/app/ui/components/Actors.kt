package com.buffup.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.buffup.app.game.HeroLook
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** How a character carries itself when nothing else is happening. */
enum class Mood { IDLE, CHEER, DOWN }

/** A looping 0..1 clock that all idle motion is derived from, so loops stay in step. */
@Composable
private fun idleClock(periodMs: Int): Float {
    val t by rememberInfiniteTransition(label = "idle")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "clock")
    return t
}

/** Runs 1 -> 0 each time [key] changes to a new non-zero value: the envelope of a one-shot move. */
@Composable
private fun pulse(key: Int, durationMs: Int): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(key) {
        if (key != 0) {
            a.snapTo(1f)
            a.animateTo(0f, tween(durationMs, easing = LinearEasing))
        }
    }
    return a.value
}

/**
 * The hero, alive: breathes and blinks when idle, lunges when [attackKey] changes, flinches
 * red when [hurtKey] changes, jumps for joy in [Mood.CHEER] and lies flat in [Mood.DOWN].
 * Motion snaps to whole sprite pixels so it reads as hand-animated frames.
 */
@Composable
fun HeroActor(
    look: HeroLook,
    modifier: Modifier = Modifier,
    attackKey: Int = 0,
    hurtKey: Int = 0,
    mood: Mood = Mood.IDLE,
) {
    val res = LocalContext.current.resources
    val open = remember(look) { HeroPainter.render(res, look, blink = false) }
    val shut = remember(look) { HeroPainter.render(res, look, blink = true) }
    val clock = idleClock(3200)
    val attack = pulse(attackKey, 280)
    val hurt = pulse(hurtKey, 450)

    Canvas(modifier) {
        val side = min(size.width, size.height)
        val unit = side / HeroPainter.TILE
        val feet = Offset(size.width / 2, (size.height + side) / 2 - unit)
        val beat = (clock * 4) % 1f // four breaths per loop

        var dx = 0f
        var dy = 0f
        var squash = 1f
        var tilt = 0f
        when (mood) {
            Mood.IDLE -> squash = if (beat > 0.5f) 1f - 1f / HeroPainter.TILE else 1f
            Mood.CHEER -> {
                val hop = abs(sin(beat * PI)).toFloat()
                dy = -(hop * 4).roundToInt() * unit
                squash = if (hop < 0.15f) 1f - 1f / HeroPainter.TILE else 1f
            }
            Mood.DOWN -> tilt = -90f
        }
        // Lunge out and back, leaning into the swing.
        val swing = sin(attack * PI).toFloat()
        dx += (swing * 4).roundToInt() * unit
        tilt += swing * 14f
        // Knocked back and shaking.
        dx -= (hurt * 2).roundToInt() * unit + (sin(hurt * 30f) * hurt * 1.5f).roundToInt() * unit

        val blinking = mood != Mood.DOWN && clock > 0.95f
        translate(dx, dy) {
            rotate(tilt, feet) {
                scale(1f, squash, feet) {
                    drawImage(
                        image = if (blinking || mood == Mood.DOWN) shut else open,
                        dstOffset = IntOffset(((size.width - side) / 2).roundToInt(), ((size.height - side) / 2).roundToInt()),
                        dstSize = IntSize(side.roundToInt(), side.roundToInt()),
                        // Modulate keeps the sprite's shape and shading while washing it red.
                        colorFilter = if (hurt > 0.55f) ColorFilter.tint(Color(0xFFFF7080), BlendMode.Modulate) else null,
                        alpha = if (mood == Mood.DOWN) 0.85f else 1f,
                        filterQuality = FilterQuality.None,
                    )
                }
            }
        }
    }
}

/**
 * A monster, alive: cycles its breathing frames, hovers if [flying] or squashes if not,
 * recoils white when [hitKey] changes, lunges at the hero when [attackKey] changes, and
 * topples and fades once [dead].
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
    val bitmap = artBitmap(art)
    val frames = (bitmap.width / bitmap.height).coerceAtLeast(1)
    val clock = idleClock(3840)
    val hit = pulse(hitKey, 300)
    val attack = pulse(attackKey, 420)
    val fall = remember { Animatable(0f) }
    LaunchedEffect(dead) { if (dead) fall.animateTo(1f, tween(900)) else fall.snapTo(0f) }

    Canvas(modifier) {
        val side = min(size.width, size.height)
        val unit = side / bitmap.height
        val feet = Offset(size.width / 2, (size.height + side) / 2 - 2 * unit)
        val beat = (clock * 4) % 1f

        var dx = 0f
        var dy = 0f
        var squash = 1f
        if (flying) {
            dy = -(1 + sin(clock * 4 * PI).toFloat()).times(1.5f).roundToInt() * unit - unit
        } else if (beat > 0.5f) {
            squash = 1f - 1f / bitmap.height
        }
        dx += (sin(hit * 22f) * hit * 2).roundToInt() * unit
        // Wind up away from the hero, then lunge toward the left where the hero stands.
        val lunge = sin(attack * PI).toFloat()
        dx -= (lunge * 5).roundToInt() * unit
        val grow = 1f + 0.18f * lunge
        dy += fall.value * 3 * unit

        val frame = if (dead) 0 else (clock * 16).toInt() % frames
        translate(dx, dy) {
            rotate(fall.value * 80f, feet) {
                scale(grow, grow * squash, feet) {
                    drawImage(
                        image = bitmap,
                        srcOffset = IntOffset(frame * bitmap.height, 0),
                        srcSize = IntSize(bitmap.height, bitmap.height),
                        dstOffset = IntOffset(((size.width - side) / 2).roundToInt(), ((size.height - side) / 2).roundToInt()),
                        dstSize = IntSize(side.roundToInt(), side.roundToInt()),
                        colorFilter = when {
                            hit > 0.6f -> ColorFilter.tint(Color.White, BlendMode.SrcIn)
                            lunge > 0.5f -> ColorFilter.tint(Color(0xFFFF9090), BlendMode.Modulate)
                            else -> null
                        },
                        alpha = 1f - fall.value * 0.75f,
                        filterQuality = FilterQuality.None,
                    )
                }
            }
        }
    }
}
