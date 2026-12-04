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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import com.buffup.app.game.GameData
import com.buffup.app.game.HeroLook
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** How a character carries itself when nothing else is happening. */
enum class Mood { IDLE, CHEER, DOWN }

private const val LOOP_MS = 60_000
private const val NEVER = Long.MIN_VALUE / 2
private const val ATTACK_MS = 420f
private const val HIT_MS = 340f

/** Milliseconds on a clock that wraps once a minute; every pose is derived from it. */
@Composable
private fun animationClock(): Long {
    val t by rememberInfiniteTransition(label = "actor")
        .animateFloat(0f, LOOP_MS.toFloat(), infiniteRepeatable(tween(LOOP_MS, easing = LinearEasing)), label = "ms")
    return t.toLong()
}

/** Remembers when [key] last changed to a non-zero value, so a one-shot motion can play from there. */
@Composable
private fun triggeredAt(key: Any, active: Boolean, now: Long): Long {
    var at by remember { mutableLongStateOf(NEVER) }
    val current by rememberUpdatedState(now)
    LaunchedEffect(key) { at = if (active) current else NEVER }
    // The clock wrapped since the trigger: treat the motion as long finished.
    return if (now < at) NEVER else at
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)
private fun ease(t: Float) = (1 - (1 - t.coerceIn(0f, 1f)).let { it * it })

/** Wind up, strike, recover: arm and weapon angles for a swing at progress [p]. */
private fun swing(p: Float, fists: Boolean): Pair<Float, Float> = when {
    fists -> when {
        p < 0.3f -> lerp(14f, -10f, ease(p / 0.3f)) to 30f
        p < 0.5f -> lerp(-10f, 92f, ease((p - 0.3f) / 0.2f)) to 30f
        else -> lerp(92f, 14f, ease((p - 0.5f) / 0.5f)) to 30f
    }
    p < 0.35f -> lerp(14f, 150f, ease(p / 0.35f)) to lerp(30f, -35f, ease(p / 0.35f))
    p < 0.55f -> lerp(150f, 62f, ease((p - 0.35f) / 0.2f)) to lerp(-35f, 125f, ease((p - 0.35f) / 0.2f))
    else -> lerp(62f, 14f, ease((p - 0.55f) / 0.45f)) to lerp(125f, 30f, ease((p - 0.55f) / 0.45f))
}

/** Draws [block] tinted by [filter] as one layer, so overlapping parts flash evenly. */
private inline fun DrawScope.tinted(filter: ColorFilter?, alpha: Float, block: DrawScope.() -> Unit) {
    if (filter == null && alpha >= 1f) { block(); return }
    drawIntoCanvas { canvas ->
        val paint = Paint().apply { colorFilter = filter; this.alpha = alpha }
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset(-size.width, -size.height), Size(size.width * 3, size.height * 3)), paint)
        block()
        canvas.restore()
    }
}

/**
 * The hero, drawn as vector art and animated by pose: breathes and blinks when idle, swings on
 * each [attackKey] change, flinches red on each [hurtKey] change, celebrates in [Mood.CHEER] and
 * collapses in [Mood.DOWN]. Muscles follow [LocalHeroBuild].
 */
@Composable
fun HeroActor(
    look: HeroLook,
    modifier: Modifier = Modifier,
    attackKey: Int = 0,
    hurtKey: Int = 0,
    mood: Mood = Mood.IDLE,
) {
    val build = LocalHeroBuild.current
    val now = animationClock()
    val attackAt = triggeredAt(attackKey, attackKey != 0, now)
    val hurtAt = triggeredAt(hurtKey, hurtKey != 0, now)
    val moodAt = triggeredAt(mood, true, now)
    val caster = look.weapon == GameData.WEAPON_STAFF

    Canvas(modifier) {
        val unit = size.height / 120f
        val breath = sin(now / 1000f * 2 * PI.toFloat() / 2.4f)
        var pose = Pose(armFront = 14f + breath * 2f, armBack = 12f - breath * 1.5f, bob = breath * 0.7f, blink = (now % 3800) < 120)
        var dx = 0f
        var dy = 0f
        var tilt = 0f

        val p = (now - attackAt) / ATTACK_MS
        val hurt = 1f - ((now - hurtAt) / HIT_MS).coerceIn(0f, 1f)
        when {
            mood == Mood.DOWN -> {
                val t = ((now - moodAt) / 700f).coerceIn(0f, 1f)
                tilt = -82f * ease(t)
                pose = pose.copy(mouth = Mouth.OUCH, armFront = 40f, armBack = 30f, bob = 0f)
            }
            p in 0f..1f -> {
                val (arm, weapon) = swing(p, look.weapon == 0)
                pose = if (caster) pose.copy(armFront = lerp(14f, 160f, sin(p * PI.toFloat())), weapon = lerp(30f, -5f, sin(p * PI.toFloat())), glow = sin(p * PI.toFloat()), mouth = Mouth.SHOUT)
                else pose.copy(armFront = arm, weapon = weapon, armBack = 12f + 22f * sin(p * PI.toFloat()), mouth = Mouth.SHOUT)
                dx = sin(p * PI.toFloat()) * 12f * unit
            }
            mood == Mood.CHEER -> {
                val hop = abs(sin(now / 1000f * 2 * PI.toFloat() * 1.4f))
                val wave = sin(now / 1000f * 2 * PI.toFloat() * 2.8f) * 10f
                dy = -hop * 8f * unit
                pose = pose.copy(armFront = 150f + wave, armBack = 150f - wave, weapon = -10f, mouth = Mouth.SHOUT)
            }
        }
        if (hurt > 0f && mood != Mood.DOWN) {
            dx -= (hurt * 6f + sin(hurt * 28f) * hurt * 2.5f) * unit
            pose = pose.copy(mouth = Mouth.OUCH)
        }
        val flash = if (hurt > 0.45f && mood != Mood.DOWN) ColorFilter.tint(Color(0xFFFF6B7A), BlendMode.Modulate) else null
        val fade = if (mood == Mood.DOWN) 1f - 0.4f * ((now - moodAt) / 900f).coerceIn(0f, 1f) else 1f
        translate(dx, dy) {
            rotate(tilt, Offset(size.width / 2, size.height)) {
                tinted(flash, fade) { drawHero(look, build, pose) }
            }
        }
    }
}

/**
 * A monster, animated by transform: breathes (or hovers, if [flying]), recoils and flashes
 * white on each [hitKey] change, lunges on each [attackKey] change, and topples once [dead].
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
    val painter = painterResource(artRes(art))
    val now = animationClock()
    val attackAt = triggeredAt(attackKey, attackKey != 0, now)
    val hitAt = triggeredAt(hitKey, hitKey != 0, now)
    val deadAt = triggeredAt(dead, dead, now)

    Canvas(modifier) {
        val side = minOf(size.width, size.height) * 0.9f
        val t = now / 1000f
        var dx = 0f
        var dy = 0f
        var sx = 1f
        var sy = 1f
        var angle = 0f
        var alpha = 1f
        if (dead) {
            val k = ((now - deadAt) / 700f).coerceIn(0f, 1f)
            angle = 70f * ease(k)
            dy = side * 0.15f * k
            alpha = 1f - 0.75f * k
        } else {
            val breath = sin(t * 2 * PI.toFloat() / 2f)
            if (flying) dy = (-0.08f + 0.04f * sin(t * 2 * PI.toFloat() / 1.6f)) * side
            else { sy = 1f + 0.025f * breath; sx = 1f - 0.015f * breath }
            val a = (now - attackAt) / 480f
            if (a in 0f..1f) {
                val k = sin(a * PI.toFloat())
                dx = -k * side * 0.22f
                sx *= 1f + 0.12f * k; sy *= 1f + 0.12f * k
                angle = -10f * k
            }
            val h = 1f - ((now - hitAt) / HIT_MS).coerceIn(0f, 1f)
            if (h > 0f) {
                dx += (h * 0.08f + sin(h * 30f) * h * 0.025f) * side
                sx *= 1f - 0.08f * h; sy *= 1f + 0.06f * h
            }
        }
        val hit = 1f - ((now - hitAt) / HIT_MS).coerceIn(0f, 1f)
        val flash = if (hit > 0.5f && !dead) ColorFilter.tint(Color.White, BlendMode.SrcIn) else null
        // Ground shadow, shrinking as a flier rises.
        if (!dead || alpha > 0.3f) {
            val sw = side * (if (flying) 0.5f else 0.7f)
            drawOval(Color.Black.copy(alpha = 0.25f * alpha), Offset(size.width / 2 - sw / 2 + dx, size.height - side * 0.07f), Size(sw, side * 0.1f))
        }
        val left = (size.width - side) / 2
        val top = size.height - side - side * 0.03f
        translate(left + dx, top + dy) {
            rotate(angle, Offset(side / 2, side)) {
                scale(sx, sy, Offset(side / 2, side)) {
                    with(painter) { draw(Size(side, side), alpha = alpha, colorFilter = flash) }
                }
            }
        }
    }
}
