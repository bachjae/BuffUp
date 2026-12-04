package com.buffup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.buffup.app.R
import com.buffup.app.game.HeroLook
import com.buffup.app.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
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

/** Rendered 3D backdrops (tools/art/blender/scene.py). The procedural drawing above is the fallback. */
private val PAINTED = mapOf(
    "zone_meadow" to R.drawable.bg_zone_meadow, "zone_cavern" to R.drawable.bg_zone_cavern,
    "zone_mountain" to R.drawable.bg_zone_mountain, "zone_cliffs" to R.drawable.bg_zone_cliffs,
    "zone_works" to R.drawable.bg_zone_works, "zone_crypt" to R.drawable.bg_zone_crypt,
    "scene_town" to R.drawable.bg_scene_town,
)

/** Where the fight's ground point sits in a rendered backdrop, as a share of its height from the top. */
private const val PAINTED_GROUND = 0.754f

/** True when [art] names a scene backdrop. */
fun hasBackdrop(art: String): Boolean = art in BACKDROPS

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
    val res = LocalContext.current.resources
    val painted = PAINTED[art]?.let { remember(it) { FrameCache.get(res, it) } }
    BoxWithConstraints(modifier.clipToBounds()) {
        Canvas(Modifier.matchParentSize()) {
            if (painted != null) drawPainted(painted, size.height * (1 - GROUND * 0.55f)) else drawBackdrop(art)
            if (dim > 0f) drawRect(Color.Black.copy(alpha = dim))
            // A soft shade along the top keeps titles and counters readable over bright skies.
            if (painted != null) drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), 0f, size.height * 0.35f))
            // Fade the bottom into the app's background so the scene sits in the page.
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Palette.Bg.copy(alpha = 0.55f)), size.height * 0.9f, size.height))
        }
        content(maxHeight * GROUND * 0.55f)
    }
}

/** Draws [img] to cover the scene with its ground point on [footY], cropping the sides and sky. */
private fun DrawScope.drawPainted(img: ImageBitmap, footY: Float) {
    val iw = img.width.toFloat()
    val ih = img.height.toFloat()
    val g = PAINTED_GROUND * ih
    val s = maxOf(size.width / iw, footY / g, (size.height - footY) / (ih - g))
    val dw = iw * s
    val left = (size.width - dw) / 2
    val top = footY - g * s
    drawImage(
        img, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(dw.roundToInt(), (ih * s).roundToInt()), filterQuality = FilterQuality.Medium,
    )
}

/** The hero as currently dressed. */
@Composable
fun HeroSprite(look: HeroLook, modifier: Modifier = Modifier) = HeroActor(look, modifier)

/** A soft oval under a character so it sits on the ground instead of floating. */
@Composable
fun GroundShadow(modifier: Modifier = Modifier) {
    Canvas(modifier) { drawOval(Color.Black.copy(alpha = 0.3f)) }
}
