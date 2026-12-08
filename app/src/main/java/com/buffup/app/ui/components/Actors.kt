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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import com.buffup.app.game.GameData
import com.buffup.app.game.HeroLook
import kotlin.math.PI
import kotlin.math.roundToInt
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

/** Decoded frames, shared by every actor on screen so a strip is read from disk once. */
internal object FrameCache {
    private val cache = object : LruCache<Int, ImageBitmap>(64 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height * 4
    }
    fun get(resources: Resources, id: Int): ImageBitmap =
        cache.get(id) ?: BitmapFactory.decodeResource(resources, id).asImageBitmap().also { cache.put(id, it) }
}

/** The bitmaps of [strip], decoded once per strip. */
@Composable
private fun frames(strip: Strip): List<ImageBitmap> {
    val resources = LocalContext.current.resources
    return remember(strip) { strip.frames.map { FrameCache.get(resources, it) } }
}

/** Picks a frame from [sequence] by elapsed time, each held [ms] milliseconds; loops unless [hold]. */
private fun step(sequence: IntArray, elapsed: Long, ms: Long, hold: Boolean = false): Int {
    val i = (elapsed / ms).toInt()
    return sequence[if (hold) i.coerceAtMost(sequence.size - 1) else i.mod(sequence.size)]
}

/**
 * Draws [image] so the character's feet land on the bottom of the box and its middle on the
 * centre line, scaled so the character stands [fill] of the box's height.
 */
private fun DrawScope.drawCharacter(
    image: ImageBitmap,
    strip: Strip,
    fill: Float,
    dx: Float = 0f,
    dy: Float = 0f,
    alpha: Float = 1f,
    filter: ColorFilter? = null,
) {
    val side = size.height * fill / strip.height
    val left = size.width / 2 - strip.centerX * side + dx
    val top = size.height - strip.foot * side + dy
    drawImage(
        image, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()), dstSize = IntSize(side.roundToInt(), side.roundToInt()),
        alpha = alpha, colorFilter = filter, filterQuality = FilterQuality.Medium,
    )
}

// Frame layout of a hero strip: idle 0-3, attack 4-6, hit 7, cheer 8-10, fall 11-12.
private val HERO_IDLE = intArrayOf(0, 1, 2, 3, 2, 1)
private val HERO_ATTACK = intArrayOf(4, 5, 5, 6, 6)
private val HERO_CHEER = intArrayOf(8, 9, 10, 9)
private val HERO_FALL = intArrayOf(11, 12)
// Frame layout of a monster strip: idle 0-3, attack 4-6, hit 7, fall 8-9.
private val MOB_IDLE = intArrayOf(0, 1, 2, 3)
private val MOB_ATTACK = intArrayOf(4, 5, 5, 6, 6)
private val MOB_FALL = intArrayOf(8, 9)

/**
 * The hero, rendered in 3D and played back frame by frame: breathes when idle, swings on each
 * [attackKey] change, flinches red on each [hurtKey] change, celebrates in [Mood.CHEER] and
 * falls in [Mood.DOWN]. Class and weapon come from [look].
 */
@Composable
fun HeroActor(
    look: HeroLook,
    modifier: Modifier = Modifier,
    attackKey: Int = 0,
    hurtKey: Int = 0,
    mood: Mood = Mood.IDLE,
) {
    val strip = Strips.all.getValue(GameData.heroStrip(look))
    val images = frames(strip)
    val now = animationClock()
    val attackAt = triggeredAt(attackKey, attackKey != 0, now)
    val hurtAt = triggeredAt(hurtKey, hurtKey != 0, now)
    val moodAt = triggeredAt(mood, true, now)

    Canvas(modifier) {
        val attack = now - attackAt
        val hurt = now - hurtAt
        var dx = 0f
        val frame = when {
            mood == Mood.DOWN -> step(HERO_FALL, now - moodAt, 160, hold = true)
            attack in 0L..ATTACK_MS.toLong() -> {
                dx = sin(attack / ATTACK_MS * PI.toFloat()) * size.width * 0.06f
                step(HERO_ATTACK, attack, (ATTACK_MS / HERO_ATTACK.size).toLong(), hold = true)
            }
            hurt in 0L..HIT_MS.toLong() -> {
                dx = -(1f - hurt / HIT_MS) * size.width * 0.05f
                7
            }
            mood == Mood.CHEER -> step(HERO_CHEER, now - moodAt, 170)
            else -> step(HERO_IDLE, now, 170)
        }
        val flash = if (hurt in 0L..140L && mood != Mood.DOWN) ColorFilter.tint(Color(0xFFFF6B7A), BlendMode.Modulate) else null
        val fade = if (mood == Mood.DOWN) 1f - 0.35f * ((now - moodAt) / 900f).coerceIn(0f, 1f) else 1f
        drawCharacter(images[frame.coerceIn(0, images.lastIndex)], strip, fill = 0.92f, dx = dx, alpha = fade, filter = flash)
    }
}

/**
 * A monster, rendered in 3D and played back frame by frame: idles, lunges on each [attackKey]
 * change, recoils and flashes white on each [hitKey] change, and falls once [dead].
 */
@Composable
fun MonsterActor(
    art: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") flying: Boolean = false,
    hitKey: Int = 0,
    attackKey: Int = 0,
    dead: Boolean = false,
) {
    val strip = Strips.all[art] ?: Strips.all.getValue("mob_dummy")
    val images = frames(strip)
    val now = animationClock()
    val attackAt = triggeredAt(attackKey, attackKey != 0, now)
    val hitAt = triggeredAt(hitKey, hitKey != 0, now)
    val deadAt = triggeredAt(dead, dead, now)

    Canvas(modifier) {
        val attack = now - attackAt
        val hit = now - hitAt
        var dx = 0f
        var alpha = 1f
        val frame = when {
            dead -> {
                alpha = 1f - 0.7f * ((now - deadAt - 500) / 600f).coerceIn(0f, 1f)
                step(MOB_FALL, now - deadAt, 200, hold = true)
            }
            attack in 0L..480L -> {
                dx = -sin(attack / 480f * PI.toFloat()) * size.width * 0.12f
                step(MOB_ATTACK, attack, 96, hold = true)
            }
            hit in 0L..HIT_MS.toLong() -> {
                dx = (1f - hit / HIT_MS) * size.width * 0.06f
                7
            }
            else -> step(MOB_IDLE, now, 190)
        }
        val flash = if (hit in 0L..120L && !dead) ColorFilter.tint(Color.White.copy(alpha = 0.85f), BlendMode.SrcAtop) else null
        drawCharacter(images[frame.coerceIn(0, images.lastIndex)], strip, fill = 0.9f, dx = dx, alpha = alpha, filter = flash)
    }
}

/** The hero standing still, for tiles and lists where a moving hero would be too busy. */
@Composable
fun HeroStill(look: HeroLook, modifier: Modifier = Modifier, fill: Float = 0.92f) {
    val strip = Strips.all.getValue(GameData.heroStrip(look))
    val resources = LocalContext.current.resources
    val image = remember(strip) { FrameCache.get(resources, strip.frames[0]) }
    Canvas(modifier) { drawCharacter(image, strip, fill) }
}
