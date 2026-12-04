package com.buffup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.buffup.app.game.HeroLook
import com.buffup.app.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * How built the hero is, each 0 to 1. It follows the player's stats, so training a move
 * visibly grows the matching muscles: arms for push-ups, legs for squats, the trunk for
 * sit-ups, and an upright, springy stance for jumping jacks.
 */
data class Build(val arms: Float = 0f, val legs: Float = 0f, val core: Float = 0f, val stamina: Float = 0f) {
    companion object {
        /** Stat levels run from 1; around level 21 a muscle is fully grown. */
        fun fromLevels(arms: Int, legs: Int, core: Int, stamina: Int) = Build(
            ((arms - 1) / 20f).coerceIn(0f, 1f), ((legs - 1) / 20f).coerceIn(0f, 1f),
            ((core - 1) / 20f).coerceIn(0f, 1f), ((stamina - 1) / 20f).coerceIn(0f, 1f),
        )
    }
}

/** The player's build, provided once at the top of the app so every hero drawing shares it. */
val LocalHeroBuild = compositionLocalOf { Build() }

/** A moment of the hero's animation. Arm angles are degrees from hanging straight down. */
data class Pose(
    val armFront: Float = 14f,
    val armBack: Float = 12f,
    /** The held weapon's direction, degrees clockwise from straight up. */
    val weapon: Float = 30f,
    val bob: Float = 0f,
    val mouth: Mouth = Mouth.SMILE,
    val blink: Boolean = false,
    val glow: Float = 0f,
)

enum class Mouth { SMILE, SHOUT, OUCH }

val SkinColors = listOf(0xFFF7DECE, 0xFFE0B88A, 0xFFAF7E57, 0xFF7C533E).map(::Color)
val HairColors = listOf(0xFF6B4226, 0xFF292F33, 0xFFF2C84B, 0xFFC0452E, 0xFFE6E8EC, 0xFFFF7AB8).map(::Color)

private val EyeInk = Color(0xFF292F33)
private val Shoe = Color(0xFF1F242E)

private class Outfit(
    val top: Color,
    val bottom: Color,
    val sleeve: Float, // 0 none, 0.5 short, 1 long
    val longPants: Boolean,
    val trim: Color? = null,
    val belt: Color? = null,
)

private val OUTFITS = listOf(
    Outfit(Palette.Lime, Color(0xFF2B3240), 0f, false),
    Outfit(Color(0xFFF2F4F7), Color(0xFFE3E7EE), 0.5f, true, belt = Color(0xFF1F242E)),
    Outfit(Color(0xFFD9534F), Color(0xFF3B5B8C), 1f, true, trim = Color(0xFFB8403C)),
    Outfit(Color(0xFFAEB8C6), Color(0xFF4A5363), 0.5f, true, trim = Color(0xFFFFC24B), belt = Color(0xFF6B7585)),
    Outfit(Color(0xFF8C5A35), Color(0xFF4E3424), 0.5f, true, trim = Color(0xFF6B4226), belt = Color(0xFF3A2618)),
    Outfit(Color(0xFF2A2F3A), Color(0xFF22262F), 1f, true, belt = Color(0xFFE0454F)),
    Outfit(Color(0xFFFFC24B), Color(0xFFE8A92E), 0f, false, trim = Color(0xFFFFFFFF), belt = Color(0xFFFFFFFF)),
)

private fun shade(c: Color, by: Float = 0.18f) = lerp(c, Color.Black, by)
private fun light(c: Color, by: Float = 0.2f) = lerp(c, Color.White, by)

/** The hero's figure is drawn in a 100 x 120 box with the feet on its bottom edge. */
private const val W = 100f
private const val H = 120f

/**
 * Draws the hero standing in this scope, feet centred on the bottom edge, filling the height.
 * [facing] 1 looks right, -1 looks left.
 */
fun DrawScope.drawHero(look: HeroLook, build: Build, pose: Pose = Pose(), facing: Int = 1) {
    val s = size.height / H
    withTransform({
        translate(size.width / 2 - W / 2 * s * facing, 0f)
        scale(s * facing, s, Offset.Zero)
    }) { figure(look, build, pose) }
}

private fun DrawScope.figure(look: HeroLook, b: Build, pose: Pose) {
    val skin = SkinColors[look.skin.coerceIn(0, SkinColors.lastIndex)]
    val hair = HairColors[look.hairColor.coerceIn(0, HairColors.lastIndex)]
    val outfit = OUTFITS[look.outfit.coerceIn(0, OUTFITS.lastIndex)]
    val fem = look.body == 1
    val y = pose.bob

    // Shadow on the ground.
    drawOval(Color.Black.copy(alpha = 0.28f), Offset(24f, 114f), Size(52f, 8f))

    // Proportions that grow with the stats.
    val legW = 10.5f + 6f * b.legs
    val armW = 8.5f + 6.5f * b.arms
    val shoulder = (fem.pick(13.5f, 15f)) + 7f * b.arms + 1.5f * b.core
    val waist = (fem.pick(10f, 12f)) + 3f * b.core
    val hipY = 85f + y
    val shoulderY = 59f + y - 1.5f * b.stamina

    // Legs and shoes.
    for (side in listOf(-1, 1)) {
        val x = 50f + side * (waist * 0.48f)
        val top = Offset(x, hipY)
        val knee = Offset(x + side * 0.6f, 101f + y * 0.5f)
        val ankle = Offset(x + side * 1f, 111.5f)
        drawLine(skin, top, ankle, legW, StrokeCap.Round)
        if (b.legs > 0.25f) drawOval(light(skin, 0.08f), Offset(knee.x - legW * 0.42f, 90f + y), Size(legW * 0.84f, 12f + 4f * b.legs))
        val pantsEnd = if (outfit.longPants) Offset(ankle.x, 110f) else Offset(knee.x, 98f + y * 0.5f)
        drawLine(outfit.bottom, Offset(top.x, top.y - 2f), pantsEnd, legW + 1.5f, StrokeCap.Round)
        drawRoundRect(Shoe, Offset(ankle.x - legW * 0.55f - 0.5f, 110.5f), Size(legW + 5.5f, 7.5f), CornerRadius(4f))
        drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(ankle.x - legW * 0.55f - 0.5f, 116f), Size(legW + 5.5f, 2f), CornerRadius(1f))
    }

    // The back arm sits behind the body.
    arm(Offset(50f - shoulder + armW * 0.42f, shoulderY + 3f), -1, pose.armBack, armW, skin, outfit, b, darker = true)

    // Hood and long hair hang behind the head and shoulders.
    if (look.accessory == 6) hoodBack(y)
    else if (look.hair in BACK_HAIR) hairBack(look.hair, hair, y)

    // Torso.
    val torso = Path().apply {
        moveTo(50f - shoulder, shoulderY + 6f)
        quadraticTo(50f - shoulder, shoulderY, 50f - shoulder + 6f, shoulderY)
        lineTo(50f + shoulder - 6f, shoulderY)
        quadraticTo(50f + shoulder, shoulderY, 50f + shoulder, shoulderY + 6f)
        quadraticTo(50f + waist + 2f, hipY - 12f, 50f + waist + fem.pick(2.5f, 0f), hipY + 1f)
        lineTo(50f - waist - fem.pick(2.5f, 0f), hipY + 1f)
        quadraticTo(50f - waist - 2f, hipY - 12f, 50f - shoulder, shoulderY + 6f)
        close()
    }
    // Neck.
    drawRoundRect(shade(skin, 0.1f), Offset(45f, 48f + y), Size(10f, shoulderY - 44f - y), CornerRadius(3f))
    drawPath(torso, outfit.top)
    // Light from the upper left, shade on the far side.
    drawPath(Path().apply {
        moveTo(50f + shoulder * 0.35f, shoulderY); lineTo(50f + shoulder - 6f, shoulderY)
        quadraticTo(50f + shoulder, shoulderY, 50f + shoulder, shoulderY + 6f)
        quadraticTo(50f + waist + 2f, hipY - 12f, 50f + waist, hipY + 1f); lineTo(50f + waist * 0.3f, hipY + 1f); close()
    }, shade(outfit.top, 0.1f))
    outfitDetail(look.outfit, outfit, skin, shoulder, waist, shoulderY, hipY, b)
    if (b.core > 0.35f && look.outfit == 0) {
        // Abs show through a tank top once the core is strong.
        val a = (b.core - 0.35f) * 0.35f
        for (r in 0 until 3) for (c in listOf(-1, 1)) drawRoundRect(
            Color.Black.copy(alpha = a), Offset(50f + c * 1.2f - (if (c < 0) 6f else 0f), 70f + r * 5f + y), Size(5f, 3.6f), CornerRadius(1.5f),
        )
    }

    // Head.
    val head = Offset(50f, 33f + y)
    drawCircle(skin, 4.5f, Offset(30.5f, 36f + y))
    drawCircle(skin, 4.5f, Offset(69.5f, 36f + y))
    drawCircle(skin, 20f, head)
    face(head, pose, fem)
    if (look.accessory !in COVERS_HAIR) hairFront(look.hair, hair, y)
    accessory(look.accessory, y)

    // The front arm, holding the weapon.
    val front = Offset(50f + shoulder - armW * 0.42f, shoulderY + 3f)
    val hand = arm(front, 1, pose.armFront, armW, skin, outfit, b, darker = false)
    weapon(look.weapon, hand, pose.weapon, pose.glow)
    drawCircle(skin, armW * 0.56f + 0.8f, hand)
    if (look.weapon == 0) drawRoundRect(Color.White, Offset(hand.x - armW * 0.56f, hand.y - 1.6f), Size(armW * 1.12f, 3.2f), CornerRadius(1.5f))
}

private fun Boolean.pick(yes: Float, no: Float) = if (this) yes else no

private val BACK_HAIR = setOf(1, 3, 4)
/** Headgear that covers the whole head, so hair must not poke through it. */
private val COVERS_HAIR = setOf(5, 6)

/** Draws an arm from [shoulder] and returns where the hand is. */
private fun DrawScope.arm(
    shoulder: Offset, side: Int, angle: Float, w: Float, skin: Color, outfit: Outfit, b: Build, darker: Boolean,
): Offset {
    val a = angle * PI.toFloat() / 180f
    val len = 25f
    val dir = Offset(side * sin(a), cos(a))
    val hand = shoulder + dir * len
    val tone = if (darker) shade(skin, 0.12f) else skin
    drawLine(tone, shoulder, hand, w, StrokeCap.Round)
    // A bicep that swells with strength.
    val bulge = w * 0.5f + 3.2f * b.arms
    val c = shoulder + dir * (len * 0.32f)
    drawCircle(if (darker) tone else light(skin, 0.06f), bulge, c + Offset(side * 0.6f, 0f))
    if (outfit.sleeve > 0f) {
        val end = shoulder + dir * (len * (if (outfit.sleeve >= 1f) 0.9f else 0.36f))
        val cloth = if (darker) shade(outfit.top, 0.16f) else outfit.top
        drawLine(cloth, shoulder - dir * 2f, end, w + 3f, StrokeCap.Round)
        if (outfit.trim != null && outfit.sleeve < 1f) drawLine(outfit.trim, end - dir * 0.5f, end + dir * 1.2f, w + 3.4f, StrokeCap.Butt)
    }
    drawCircle(tone, w * 0.56f + 0.8f, hand)
    return hand
}

private fun DrawScope.face(head: Offset, pose: Pose, fem: Boolean) {
    val ey = head.y + 3f
    for (dx in listOf(-7.5f, 7.5f)) {
        if (pose.blink || pose.mouth == Mouth.OUCH) {
            drawLine(EyeInk, Offset(head.x + dx - 2.6f, ey), Offset(head.x + dx + 2.6f, ey), 1.8f, StrokeCap.Round)
        } else {
            drawOval(EyeInk, Offset(head.x + dx - 2.4f, ey - 3.3f), Size(4.8f, 6.6f))
            drawCircle(Color.White, 1.1f, Offset(head.x + dx + 0.9f, ey - 1.6f))
        }
        if (fem && !pose.blink) drawLine(EyeInk, Offset(head.x + dx + 1.6f, ey - 3.6f), Offset(head.x + dx + 3.4f, ey - 4.8f), 1f, StrokeCap.Round)
        // Determined brows.
        val inner = if (dx < 0) 2.8f else -2.8f
        drawLine(
            shade(EyeInk, 0f), Offset(head.x + dx - inner * 0.9f, ey - 7.2f), Offset(head.x + dx + inner, ey - 6f),
            1.9f, StrokeCap.Round,
        )
        drawCircle(Color(0xFFFF8C8C).copy(alpha = 0.28f), 3f, Offset(head.x + dx * 1.35f, ey + 5f))
    }
    val my = head.y + 11f
    when (pose.mouth) {
        Mouth.SMILE -> drawPath(Path().apply {
            moveTo(head.x - 4.2f, my); quadraticTo(head.x, my + 4.2f, head.x + 4.2f, my)
        }, EyeInk, style = Stroke(1.8f, cap = StrokeCap.Round))
        Mouth.SHOUT -> {
            drawOval(Color(0xFF7A2430), Offset(head.x - 3.6f, my - 1.8f), Size(7.2f, 6.2f))
            drawRect(Color.White, Offset(head.x - 2.6f, my - 1.6f), Size(5.2f, 1.5f))
        }
        Mouth.OUCH -> drawPath(Path().apply {
            moveTo(head.x - 4f, my + 2f); quadraticTo(head.x, my - 1.5f, head.x + 4f, my + 2f)
        }, EyeInk, style = Stroke(1.8f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.hairBack(style: Int, c: Color, y: Float) {
    val back = shade(c, 0.15f)
    when (style) {
        1 -> drawRoundRect(back, Offset(28f, 22f + y), Size(44f, 46f), CornerRadius(16f))
        3 -> drawRoundRect(back, Offset(27f, 18f + y), Size(46f, 33f), CornerRadius(15f))
        4 -> drawCircle(back, 28f, Offset(50f, 27f + y))
    }
}

/** The part of the hair that sits over the head, shaped per style. */
private fun DrawScope.hairFront(style: Int, c: Color, y: Float) {
    val hi = light(c, 0.16f)
    fun cap(fringe: Float): Path = Path().apply {
        // The top of the head with a hairline at [fringe].
        arcTo(Rect(Offset(50f, 33f + y), 21.5f), 180f, 180f, false)
        lineTo(71.5f, fringe + y)
        quadraticTo(60f, fringe - 4f + y, 50f, fringe - 2f + y)
        quadraticTo(38f, fringe + 1f + y, 28.5f, fringe + 6f + y)
        close()
    }
    when (style) {
        0 -> { // Short
            drawPath(cap(25f), c)
            drawRoundRect(c, Offset(28.5f, 26f + y), Size(4f, 10f), CornerRadius(2f))
            drawRoundRect(c, Offset(67.5f, 26f + y), Size(4f, 10f), CornerRadius(2f))
        }
        1 -> { // Long
            drawPath(cap(24f), c)
            drawRoundRect(c, Offset(27.5f, 24f + y), Size(7f, 30f), CornerRadius(3.5f))
            drawRoundRect(c, Offset(65.5f, 24f + y), Size(7f, 30f), CornerRadius(3.5f))
        }
        2 -> { // Mohawk
            val crest = Path().apply {
                moveTo(44f, 20f + y)
                for (i in 0..4) {
                    val x = 44f + i * 3f
                    lineTo(x + 1.5f, 1f + y + (if (i % 2 == 0) 0f else 3f))
                    lineTo(x + 3f, 14f + y)
                }
                lineTo(56f, 20f + y); close()
            }
            drawPath(crest, c)
            drawRoundRect(c, Offset(43.5f, 12f + y), Size(13f, 10f), CornerRadius(4f))
        }
        3 -> { // Bob
            drawPath(cap(27f), c)
            drawRoundRect(c, Offset(27.5f, 22f + y), Size(8f, 26f), CornerRadius(4f))
            drawRoundRect(c, Offset(64.5f, 22f + y), Size(8f, 26f), CornerRadius(4f))
        }
        4 -> { // Afro
            drawPath(cap(23f), c)
            for (i in 0 until 7) {
                val a = PI.toFloat() * (1.05f + i * 0.15f)
                drawCircle(c, 7f, Offset(50f + 21f * cos(a), 28f + y + 19f * sin(a)))
            }
        }
        5 -> { // Spiked
            drawPath(cap(25f), c)
            val spikes = Path().apply {
                moveTo(30f, 22f + y)
                listOf(32f to 6f, 39f to 16f, 43f to 2f, 50f to 13f, 55f to 1f, 61f to 14f, 67f to 5f, 70f to 22f).forEach { (x, yy) ->
                    lineTo(x, yy + y)
                }
                close()
            }
            drawPath(spikes, c)
        }
        6 -> { // Pixie
            drawPath(cap(22f), c)
            drawPath(Path().apply {
                moveTo(30f, 21f + y); quadraticTo(44f, 17f + y, 62f, 31f + y); quadraticTo(50f, 24f + y, 36f, 28f + y); close()
            }, c)
        }
        7 -> { // Curly
            drawPath(cap(24f), c)
            for (i in 0 until 9) {
                val a = PI.toFloat() * (1.0f + i * 0.125f)
                drawCircle(c, 5.2f, Offset(50f + 20f * cos(a), 31f + y + 19f * sin(a)))
            }
        }
        else -> return // Bald
    }
    // A sheen across the crown.
    if (style != 8) drawArc(hi, 215f, 50f, false, Offset(36f, 15f + y), Size(28f, 20f), style = Stroke(2.2f, cap = StrokeCap.Round))
}

private fun DrawScope.hoodBack(y: Float) {
    val hood = Color(0xFF3A3F4E)
    drawRoundRect(hood, Offset(25f, 8f + y), Size(50f, 58f), CornerRadius(24f))
}

private fun DrawScope.accessory(index: Int, y: Float) {
    when (index) {
        1 -> { // Headband
            drawRoundRect(Palette.Red, Offset(29f, 20f + y), Size(42f, 6f), CornerRadius(3f))
            drawLine(Palette.Red, Offset(30f, 23f + y), Offset(21f, 31f + y), 3.4f, StrokeCap.Round)
            drawLine(Palette.Red, Offset(30f, 23f + y), Offset(22f, 25f + y), 3.4f, StrokeCap.Round)
        }
        2 -> { // Bandana
            val blue = Color(0xFF3A7BD5)
            drawPath(Path().apply {
                arcTo(Rect(Offset(50f, 33f + y), 22f), 180f, 180f, false)
                lineTo(72f, 26f + y); lineTo(28f, 26f + y); close()
            }, blue)
            for ((dx, dy) in listOf(0f to 0f, 9f to 4f, 4f to 9f)) drawCircle(Color.White.copy(alpha = 0.8f), 1.2f, Offset(42f + dx, 17f + dy + y))
            drawLine(blue, Offset(29f, 28f + y), Offset(20f, 37f + y), 4f, StrokeCap.Round)
        }
        3 -> { // Cap
            val brown = Color(0xFF7A5230)
            drawPath(Path().apply { arcTo(Rect(Offset(50f, 30f + y), 21f), 180f, 180f, false); close() }, brown)
            drawRoundRect(shade(brown), Offset(48f, 26f + y), Size(30f, 5f), CornerRadius(2.5f))
            drawCircle(light(brown), 2f, Offset(50f, 10f + y))
        }
        4 -> { // Crown
            val gold = Palette.Gold
            drawPath(Path().apply {
                moveTo(34f, 18f + y); lineTo(34f, 4f + y); lineTo(42f, 11f + y); lineTo(50f, 1f + y)
                lineTo(58f, 11f + y); lineTo(66f, 4f + y); lineTo(66f, 18f + y); close()
            }, gold)
            drawRect(shade(gold, 0.12f), Offset(34f, 15f + y), Size(32f, 3f))
            drawCircle(Palette.Red, 2f, Offset(50f, 10f + y))
            drawCircle(Palette.Cyan, 1.5f, Offset(40f, 13f + y))
            drawCircle(Palette.Cyan, 1.5f, Offset(60f, 13f + y))
        }
        5 -> { // Horned helm
            val steel = Color(0xFF9AA6B5)
            val horn = Color(0xFFF2EBDD)
            for (side in listOf(-1, 1)) drawPath(Path().apply {
                moveTo(50f + side * 17f, 22f + y)
                quadraticTo(50f + side * 30f, 18f + y, 50f + side * 30f, 2f + y)
                quadraticTo(50f + side * 24f, 14f + y, 50f + side * 14f, 15f + y); close()
            }, horn)
            drawPath(Path().apply {
                arcTo(Rect(Offset(50f, 33f + y), 22f), 180f, 180f, false)
                lineTo(72f, 31f + y); lineTo(28f, 31f + y); close()
            }, steel)
            drawRect(shade(steel), Offset(28f, 27f + y), Size(44f, 4f))
            drawRoundRect(shade(steel), Offset(47.5f, 27f + y), Size(5f, 12f), CornerRadius(2f))
            drawArc(light(steel, 0.35f), 210f, 60f, false, Offset(34f, 15f + y), Size(32f, 20f), style = Stroke(2f, cap = StrokeCap.Round))
        }
        6 -> { // Hood front
            val hood = Color(0xFF3A3F4E)
            drawPath(Path().apply {
                arcTo(Rect(Offset(50f, 33f + y), 24f), 180f, 180f, false)
                lineTo(74f, 50f + y); lineTo(68f, 50f + y)
                lineTo(68f, 33f + y); arcTo(Rect(Offset(50f, 33f + y), 18f), 0f, -180f, false)
                lineTo(32f, 50f + y); lineTo(26f, 50f + y); close()
            }, hood)
        }
        7 -> { // Wizard hat
            val purple = Color(0xFF6E4BD8)
            drawPath(Path().apply {
                moveTo(32f, 20f + y); lineTo(56f, -14f + y); lineTo(62f, -8f + y); lineTo(68f, 20f + y); close()
            }, purple)
            drawRoundRect(shade(purple, 0.25f), Offset(24f, 17f + y), Size(52f, 6f), CornerRadius(3f))
            drawCircle(Palette.Gold, 2.2f, Offset(52f, 4f + y))
            drawCircle(Palette.Gold, 1.4f, Offset(60f, 12f + y))
        }
    }
}

private fun DrawScope.outfitDetail(index: Int, o: Outfit, skin: Color, shoulder: Float, waist: Float, top: Float, hip: Float, b: Build) {
    when (index) {
        0 -> { // Tank: a scooped neck shows the collarbone.
            drawPath(Path().apply {
                moveTo(42f, top); quadraticTo(50f, top + 9f, 58f, top); close()
            }, skin)
        }
        1 -> { // Gi: crossed lapels.
            drawLine(shade(o.top, 0.12f), Offset(43f, top), Offset(53f, top + 18f), 2.4f, StrokeCap.Round)
            drawLine(shade(o.top, 0.12f), Offset(57f, top), Offset(50f, top + 12f), 2.4f, StrokeCap.Round)
        }
        2 -> { // Sweater: a ribbed collar and hem.
            drawRoundRect(o.trim!!, Offset(43f, top - 1f), Size(14f, 4f), CornerRadius(2f))
            drawRect(o.trim, Offset(50f - waist, hip - 3f), Size(waist * 2, 4f))
        }
        3 -> { // Plate: a polished breastplate and pauldrons.
            drawRoundRect(light(o.top, 0.3f), Offset(42f, top + 4f), Size(16f, 14f), CornerRadius(6f))
            for (side in listOf(-1, 1)) drawCircle(o.trim!!, 5f + 2f * b.arms, Offset(50f + side * (shoulder - 3f), top + 3f))
        }
        4 -> { // Leather: a diagonal strap with a buckle.
            drawLine(o.trim!!, Offset(50f - shoulder + 4f, top + 1f), Offset(50f + waist, hip - 4f), 3.4f)
            drawRect(Palette.Gold, Offset(48f, top + 12f), Size(4f, 4f))
        }
        5 -> { // Garb: a wrapped collar.
            drawRoundRect(shade(o.top, 0.3f), Offset(41f, top - 1f), Size(18f, 5f), CornerRadius(2.5f))
        }
        6 -> { // Champion: a star on the chest.
            val star = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) 6f else 2.6f
                val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5
                val p = Offset(50f + r * cos(a), top + 11f + r * sin(a))
                if (i == 0) star.moveTo(p.x, p.y) else star.lineTo(p.x, p.y)
            }
            star.close()
            drawPath(star, o.trim!!)
        }
    }
    if (o.belt != null) {
        drawRect(o.belt, Offset(50f - waist - 0.5f, hip - 5f), Size(waist * 2 + 1f, 4f))
        if (index == 1) drawLine(o.belt, Offset(46f, hip - 3f), Offset(43f, hip + 5f), 2.4f, StrokeCap.Round)
    }
}

/** Draws the held weapon from [hand], pointing [angle] degrees clockwise from straight up. */
private fun DrawScope.weapon(index: Int, hand: Offset, angle: Float, glow: Float) {
    if (index == 0) return
    val wood = Color(0xFF8A5A33)
    val steel = Color(0xFFD5DCE6)
    val dark = Color(0xFF4A5363)
    rotate(angle, hand) {
        val x = hand.x
        val y = hand.y
        when (index) {
            1 -> { // Dagger
                drawRoundRect(dark, Offset(x - 1.6f, y - 3f), Size(3.2f, 9f), CornerRadius(1.5f))
                drawRect(Palette.Gold, Offset(x - 4.5f, y - 5f), Size(9f, 2.4f))
                drawPath(Path().apply { moveTo(x - 2.6f, y - 5f); lineTo(x, y - 22f); lineTo(x + 2.6f, y - 5f); close() }, steel)
            }
            2 -> { // Longsword
                drawRoundRect(dark, Offset(x - 1.6f, y - 3f), Size(3.2f, 10f), CornerRadius(1.5f))
                drawCircle(Palette.Gold, 2.2f, Offset(x, y + 7.5f))
                drawRoundRect(Palette.Gold, Offset(x - 7f, y - 6f), Size(14f, 3f), CornerRadius(1.5f))
                drawPath(Path().apply { moveTo(x - 3f, y - 6f); lineTo(x - 3f, y - 38f); lineTo(x, y - 43f); lineTo(x + 3f, y - 38f); lineTo(x + 3f, y - 6f); close() }, steel)
                drawLine(shade(steel, 0.12f), Offset(x + 0.8f, y - 7f), Offset(x + 0.8f, y - 39f), 1.4f)
            }
            3 -> { // Axe
                drawLine(wood, Offset(x, y + 8f), Offset(x, y - 30f), 3.4f, StrokeCap.Round)
                drawPath(Path().apply {
                    moveTo(x + 1f, y - 28f); quadraticTo(x + 16f, y - 34f, x + 15f, y - 18f)
                    quadraticTo(x + 8f, y - 22f, x + 1f, y - 18f); close()
                }, steel)
                drawPath(Path().apply { moveTo(x - 1f, y - 27f); lineTo(x - 8f, y - 24f); lineTo(x - 1f, y - 20f); close() }, shade(steel))
            }
            4 -> { // Mace
                drawLine(wood, Offset(x, y + 7f), Offset(x, y - 24f), 3.4f, StrokeCap.Round)
                for (i in 0 until 8) {
                    val a = i * PI.toFloat() / 4
                    drawLine(dark, Offset(x, y - 29f), Offset(x + 10f * cos(a), y - 29f + 10f * sin(a)), 2.6f, StrokeCap.Round)
                }
                drawCircle(steel, 7f, Offset(x, y - 29f))
            }
            5 -> { // Staff
                drawLine(wood, Offset(x, y + 18f), Offset(x, y - 34f), 3.4f, StrokeCap.Round)
                drawCircle(Brush.radialGradient(listOf(Palette.Cyan.copy(alpha = 0.55f + 0.4f * glow), Color.Transparent), Offset(x, y - 38f), 11f + 6f * glow), 11f + 6f * glow, Offset(x, y - 38f))
                drawCircle(light(Palette.Cyan, 0.3f), 5f, Offset(x, y - 38f))
            }
            6 -> { // Scythe
                drawLine(Color(0xFF3B2F2A), Offset(x, y + 16f), Offset(x, y - 34f), 3.2f, StrokeCap.Round)
                drawPath(Path().apply {
                    moveTo(x, y - 34f); quadraticTo(x - 14f, y - 42f, x - 26f, y - 28f)
                    quadraticTo(x - 13f, y - 34f, x, y - 29f); close()
                }, Color(0xFFB9C3D0))
            }
            7 -> { // Flail
                drawLine(wood, Offset(x, y + 6f), Offset(x, y - 12f), 3.4f, StrokeCap.Round)
                for (i in 0 until 4) drawCircle(dark, 1.4f, Offset(x + i * 1.6f, y - 14f - i * 3.2f))
                for (i in 0 until 8) {
                    val a = i * PI.toFloat() / 4
                    drawLine(dark, Offset(x + 7f, y - 31f), Offset(x + 7f + 9f * cos(a), y - 31f + 9f * sin(a)), 2.4f, StrokeCap.Round)
                }
                drawCircle(steel, 6f, Offset(x + 7f, y - 31f))
            }
            8 -> { // Saber, a curved glowing blade
                drawRoundRect(dark, Offset(x - 1.6f, y - 3f), Size(3.2f, 9f), CornerRadius(1.5f))
                drawArc(Palette.Gold, 180f, 180f, false, Offset(x - 4f, y - 2f), Size(8f, 10f), style = Stroke(1.6f))
                val blade = Path().apply { moveTo(x - 2f, y - 4f); quadraticTo(x - 2f, y - 26f, x + 8f, y - 40f); quadraticTo(x + 3f, y - 24f, x + 2.2f, y - 4f); close() }
                drawPath(blade, Palette.Cyan.copy(alpha = 0.35f), style = Stroke(5f))
                drawPath(blade, light(Palette.Cyan, 0.55f))
            }
        }
    }
}

// ---- Scenes ---------------------------------------------------------------------------------

private class Backdrop(
    val skyTop: Color, val skyBottom: Color,
    val far: Color, val near: Color, val ground: Color,
    val shape: Int, // 0 hills, 1 cave, 2 pines, 3 cliffs, 4 factory, 5 graves, 6 town
    val glow: Color? = null,
)

private val BACKDROPS = mapOf(
    "zone_meadow" to Backdrop(Color(0xFF3D7AB0), Color(0xFFA7D3EC), Color(0xFF6FAE73), Color(0xFF45875A), Color(0xFF2F6141), 0, Color(0xFFFFF1B8)),
    "zone_cavern" to Backdrop(Color(0xFF130F1E), Color(0xFF2A2140), Color(0xFF2B2340), Color(0xFF1E182E), Color(0xFF15111F), 1, Palette.Cyan),
    "zone_mountain" to Backdrop(Color(0xFF34254A), Color(0xFFE07C5E), Color(0xFF4A2F4F), Color(0xFF2A1C33), Color(0xFF22172A), 2, Color(0xFFFFC27A)),
    "zone_cliffs" to Backdrop(Color(0xFF5A93C2), Color(0xFFD6E8F3), Color(0xFF9C8A79), Color(0xFF76665A), Color(0xFF5A4C42), 3, Color.White),
    "zone_works" to Backdrop(Color(0xFF1E1D25), Color(0xFF5A4236), Color(0xFF2B2830), Color(0xFF1C1A20), Color(0xFF151418), 4, Palette.Orange),
    "zone_crypt" to Backdrop(Color(0xFF0D0B17), Color(0xFF2E2350), Color(0xFF2A2245), Color(0xFF1C1730), Color(0xFF130F21), 5, Color(0xFFE8E4F5)),
    "scene_town" to Backdrop(Color(0xFF152038), Color(0xFF3E4F7A), Color(0xFF23304C), Color(0xFF19233A), Color(0xFF121A2B), 6, Palette.Gold),
)

/** Share of the scene's height taken by the ground characters stand on. */
private const val GROUND = 0.16f

/** Deterministic noise so silhouettes are the same on every frame. */
private fun wave(x: Float, seed: Int) =
    (sin(x * 0.013f + seed) * 0.5f + sin(x * 0.031f + seed * 2.1f) * 0.3f + sin(x * 0.071f + seed * 0.7f) * 0.2f)

fun DrawScope.drawBackdrop(art: String) {
    val d = BACKDROPS[art] ?: BACKDROPS.getValue("zone_meadow")
    val w = size.width
    val h = size.height
    val groundY = h * (1 - GROUND)
    val u = h / 216f
    drawRect(Brush.verticalGradient(listOf(d.skyTop, d.skyBottom), 0f, groundY))

    fun ridge(base: Float, amp: Float, seed: Int, color: Color, step: Float = 6f) {
        val p = Path().apply {
            moveTo(0f, h)
            var x = 0f
            while (x <= w + step) {
                lineTo(x, base + amp * wave(x / u, seed)); x += step
            }
            lineTo(w, h); close()
        }
        drawPath(p, color)
    }

    when (d.shape) {
        0 -> {
            drawCircle(d.glow!!.copy(alpha = 0.9f), 18f * u, Offset(w * 0.8f, h * 0.22f))
            drawCircle(d.glow.copy(alpha = 0.2f), 34f * u, Offset(w * 0.8f, h * 0.22f))
            for (i in 0 until 3) drawRoundRect(Color.White.copy(alpha = 0.75f), Offset(w * (0.12f + i * 0.3f), h * (0.15f + 0.07f * (i % 2))), Size(48f * u, 12f * u), CornerRadius(6f * u))
            ridge(groundY - 60f * u, 18f * u, 1, d.far)
            ridge(groundY - 28f * u, 12f * u, 4, d.near)
        }
        1 -> {
            ridge(groundY - 70f * u, 30f * u, 2, d.far)
            ridge(groundY - 30f * u, 16f * u, 5, d.near)
            for (i in 0 until 9) {
                val x = w * ((i * 0.137f + 0.05f) % 1f)
                val len = (30f + 40f * ((i * 37) % 7) / 7f) * u
                drawPath(Path().apply { moveTo(x - 9f * u, 0f); lineTo(x, len); lineTo(x + 9f * u, 0f); close() }, d.near)
            }
            for (i in 0 until 6) {
                val x = w * ((i * 0.23f + 0.1f) % 1f)
                val y = groundY - (10f + 22f * (i % 3)) * u
                drawCircle(d.glow!!.copy(alpha = 0.25f), 10f * u, Offset(x, y))
                drawPath(Path().apply { moveTo(x - 4f * u, y + 6f * u); lineTo(x, y - 10f * u); lineTo(x + 4f * u, y + 6f * u); close() }, d.glow.copy(alpha = 0.85f))
            }
        }
        2 -> {
            drawCircle(d.glow!!.copy(alpha = 0.9f), 26f * u, Offset(w * 0.3f, groundY - 60f * u))
            ridge(groundY - 80f * u, 22f * u, 3, d.far)
            var x = -10f * u
            var i = 0
            while (x < w + 20f * u) {
                val th = (50f + 30f * (((i * 53) % 11) / 11f)) * u
                val tw = th * 0.42f
                val base = groundY + 2f * u
                drawPath(Path().apply { moveTo(x - tw / 2, base); lineTo(x, base - th); lineTo(x + tw / 2, base); close() }, d.near)
                x += tw * 0.7f; i++
            }
        }
        3 -> {
            drawCircle(Color.White.copy(alpha = 0.7f), 14f * u, Offset(w * 0.18f, h * 0.2f))
            ridge(groundY - 90f * u, 40f * u, 6, d.far, step = 18f * u)
            ridge(groundY - 40f * u, 20f * u, 8, d.near, step = 14f * u)
        }
        4 -> {
            ridge(groundY - 40f * u, 6f * u, 9, d.far)
            var x = 0f
            var i = 0
            while (x < w) {
                val bw = (40f + 20f * (i % 3)) * u
                val bh = (50f + 26f * ((i * 7) % 4)) * u
                drawRect(d.near, Offset(x, groundY - bh), Size(bw - 4f * u, bh))
                if (i % 2 == 0) {
                    drawRect(d.near, Offset(x + bw * 0.6f, groundY - bh - 30f * u), Size(8f * u, 30f * u))
                    drawCircle(Color.White.copy(alpha = 0.08f), 12f * u, Offset(x + bw * 0.6f + 4f * u, groundY - bh - 40f * u))
                }
                for (r in 0 until 3) drawRect(
                    d.glow!!.copy(alpha = if ((i + r) % 3 == 0) 0.85f else 0.25f),
                    Offset(x + 8f * u, groundY - bh + (12f + r * 14f) * u), Size(8f * u, 6f * u),
                )
                x += bw; i++
            }
        }
        5 -> {
            drawCircle(d.glow!!, 16f * u, Offset(w * 0.78f, h * 0.2f))
            drawCircle(d.glow.copy(alpha = 0.12f), 34f * u, Offset(w * 0.78f, h * 0.2f))
            for (i in 0 until 30) drawCircle(Color.White.copy(alpha = 0.5f), (0.8f + (i % 3) * 0.4f) * u, Offset(w * ((i * 0.379f) % 1f), h * 0.5f * ((i * 0.617f) % 1f)))
            ridge(groundY - 36f * u, 14f * u, 7, d.far)
            for (i in 0 until 7) {
                val x = w * (0.06f + i * 0.145f)
                val th = (20f + 8f * (i % 3)) * u
                drawRoundRect(d.near, Offset(x, groundY - th), Size(14f * u, th + 4f * u), CornerRadius(7f * u, 7f * u))
            }
        }
        6 -> {
            for (i in 0 until 24) drawCircle(Color.White.copy(alpha = 0.45f), (0.8f + (i % 3) * 0.4f) * u, Offset(w * ((i * 0.379f) % 1f), h * 0.45f * ((i * 0.617f) % 1f)))
            ridge(groundY - 70f * u, 16f * u, 11, d.far)
            var x = -6f * u
            var i = 0
            while (x < w) {
                val bw = (34f + 14f * (i % 3)) * u
                val bh = (34f + 20f * ((i * 5) % 3)) * u
                drawRect(d.near, Offset(x, groundY - bh), Size(bw - 3f * u, bh))
                drawPath(Path().apply { moveTo(x - 3f * u, groundY - bh); lineTo(x + bw / 2 - 1.5f * u, groundY - bh - 16f * u); lineTo(x + bw, groundY - bh); close() }, d.near)
                drawRect(d.glow!!.copy(alpha = if (i % 2 == 0) 0.8f else 0.35f), Offset(x + bw * 0.35f, groundY - bh + 10f * u), Size(7f * u, 8f * u))
                x += bw; i++
            }
        }
    }
    // The ground and a lighter path along it.
    drawRect(d.ground, Offset(0f, groundY), Size(w, h - groundY))
    drawRect(lerp(d.ground, Color.White, 0.08f), Offset(0f, groundY), Size(w, 3f * u))
    drawRect(Color.Black.copy(alpha = 0.12f), Offset(0f, h - (h - groundY) * 0.35f), Size(w, (h - groundY) * 0.35f))
}

/**
 * A backdrop drawn to fit any size. [content] gets the height of the ground above the bottom
 * edge: pad characters by it and they stand on the ground whatever size the scene is drawn at.
 */
@Composable
fun Scene(art: String, modifier: Modifier = Modifier, dim: Float = 0f, content: @Composable BoxScope.(ground: Dp) -> Unit) {
    BoxWithConstraints(modifier.clipToBounds()) {
        Canvas(Modifier.matchParentSize()) {
            drawBackdrop(art)
            if (dim > 0f) drawRect(Color.Black.copy(alpha = dim))
            // Fade the bottom into the app's background so the scene sits in the page.
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Palette.Bg.copy(alpha = 0.55f)), size.height * 0.9f, size.height))
        }
        content(maxHeight * GROUND * 0.55f)
    }
}

/** The hero as currently dressed, standing still. Use [HeroActor] wherever it should move. */
@Composable
fun HeroSprite(look: HeroLook, modifier: Modifier = Modifier) {
    val build = LocalHeroBuild.current
    Canvas(modifier) { drawHero(look, build) }
}

/** A soft oval under a character so it sits on the ground instead of floating. */
@Composable
fun GroundShadow(modifier: Modifier = Modifier) {
    Canvas(modifier) { drawOval(Color.Black.copy(alpha = 0.3f)) }
}
