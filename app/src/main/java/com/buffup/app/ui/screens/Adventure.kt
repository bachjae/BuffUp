package com.buffup.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Difficulty.repDamage
import com.buffup.app.game.Difficulty.targetReps
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression.isUnlocked
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Stage
import com.buffup.app.game.Wave
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.DialogPanel
import com.buffup.app.ui.components.DialogTitle
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Stars
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel
import kotlin.math.roundToInt
import kotlin.random.Random

/** Horizontal position of each stage on the winding path, as a -1..1 bias. */
private val PATH = listOf(-0.5f, 0.05f, 0.55f, 0.1f, -0.45f, 0f, 0.5f)

/** Rows a zone takes up in the list: its banner and its stages. */
private const val ZONE_ROWS = GameData.STAGES_PER_ZONE + 1

/**
 * The road so far and one zone beyond it. The story never ends, so the map only ever draws up
 * to the next zone the hero has yet to reach.
 */
@Composable
fun AdventureScreen(save: GameSave, onStage: (Stage) -> Unit) {
    val current = save.nextStage()
    val lastZone = current.zone + 1
    // Open on the zone the player is working through.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current.zone - 1) * ZONE_ROWS)
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        for (number in 1..lastZone) {
            val zone = GameData.zone(number)
            val first = (number - 1) * GameData.STAGES_PER_ZONE + 1
            val ids = first until first + GameData.STAGES_PER_ZONE
            val open = save.isUnlocked(first)
            item(key = "zone$number") {
                Scene(zone.art, Modifier.fillMaxWidth().height(150.dp), dim = if (open) 0.15f else 0.6f) { _ ->
                    Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Tag("ZONE $number", Palette.Purple)
                            if (open) {
                                Spacer(Modifier.width(6.dp))
                                Sprite("ic_star", Modifier.size(14.dp))
                                Label(
                                    " ${ids.sumOf { save.stageStars[it] ?: 0 }}/${GameData.STAGES_PER_ZONE * 3}",
                                    pixel(12.sp), maxLines = 1, outline = Palette.Ink,
                                )
                            }
                        }
                        Label(zone.name, pixel(26.sp), maxLines = 1, outline = Palette.Ink)
                        Label(
                            if (open) zone.blurb else "Beat ${GameData.stage(first - 1).mob.name} to enter.",
                            pixel(13.sp), maxLines = 1, outline = Palette.Ink,
                        )
                    }
                    if (!open) Sprite("ic_lock", Modifier.align(Alignment.TopEnd).padding(14.dp).size(30.dp), tint = Palette.TextDim)
                }
            }
            if (open) {
                ids.forEachIndexed { i, id ->
                    item(key = id) {
                        StageNode(
                            save, GameData.stage(id),
                            bias = PATH[i % PATH.size],
                            prevBias = if (i > 0) PATH[(i - 1) % PATH.size] else null,
                            ground = GROUND[zone.art] ?: DefaultGround,
                            nextBias = if (i < GameData.STAGES_PER_ZONE - 1) PATH[(i + 1) % PATH.size] else null,
                            isCurrent = id == current.id,
                            onStage = onStage,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** The terrain each zone's stretch of the map is painted in, matching its backdrop. */
private val GROUND = mapOf(
    "zone_meadow" to Color(0xFF5B9A48), "zone_cavern" to Color(0xFF3A3152), "zone_mountain" to Color(0xFF8E6238),
    "zone_cliffs" to Color(0xFF5B7A4E), "zone_works" to Color(0xFF4D3D35), "zone_crypt" to Color(0xFF3B3A55),
)
private val DefaultGround = Color(0xFF4A5A7A)
private val Road = Color(0xFFE9C987)
private val NodeWidth = 150.dp
private val NodeTop = 10.dp

@Composable
private fun StageNode(
    save: GameSave, stage: Stage, bias: Float, prevBias: Float?, nextBias: Float?, ground: Color,
    isCurrent: Boolean, onStage: (Stage) -> Unit,
) {
    val unlocked = save.isUnlocked(stage.id)
    val stars = save.stageStars[stage.id] ?: 0
    val tile = if (stage.isBoss) 92.dp else 76.dp
    Box(
        Modifier.fillMaxWidth().height(136.dp).drawBehind {
            drawRect(ground)
            // Tufts of grass, pebbles and shadows scattered the same way every time.
            val rnd = Random(stage.id * 7919)
            repeat(14) {
                val c = if (rnd.nextBoolean()) lerp(ground, Color.White, 0.12f) else lerp(ground, Palette.Ink, 0.22f)
                val w = (6 + rnd.nextInt(16)).dp.toPx()
                drawOval(c, Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height), Size(w, w * 0.45f))
            }
        }.padding(horizontal = 16.dp),
    ) {
        // A winding road through the stages: in from the stage above, out to the one below.
        Canvas(Modifier.matchParentSize()) {
            fun x(b: Float) = (size.width - NodeWidth.toPx()) / 2 * (1 + b) + NodeWidth.toPx() / 2
            val centre = Offset(x(bias), NodeTop.toPx() + tile.toPx() / 2)
            val road = Path().apply {
                moveTo(if (prevBias != null) (x(prevBias) + centre.x) / 2 else centre.x, 0f)
                lineTo(centre.x, centre.y)
                if (nextBias != null) lineTo((x(nextBias) + centre.x) / 2, size.height)
            }
            val done = stars > 0
            drawPath(road, Palette.Ink.copy(alpha = 0.35f), style = Stroke(26.dp.toPx(), join = StrokeJoin.Round))
            drawPath(road, lerp(Road, Palette.Ink, 0.55f), style = Stroke(21.dp.toPx(), join = StrokeJoin.Round))
            drawPath(road, if (done || isCurrent) Road else lerp(Road, ground, 0.55f), style = Stroke(16.dp.toPx(), join = StrokeJoin.Round))
            if (done) {
                drawPath(
                    road, Color.White.copy(alpha = 0.55f),
                    style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 9.dp.toPx())), cap = StrokeCap.Round),
                )
            }
        }
        Column(
            Modifier.align(BiasAlignment(bias, -1f)).padding(top = NodeTop).width(NodeWidth)
                .clickable(enabled = unlocked, role = Role.Button, onClickLabel = "Fight ${stage.mob.name}") { onStage(stage) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(tile).pixelBox(
                        fill = if (unlocked) Palette.Panel else Palette.PanelLo,
                        border = when {
                            isCurrent -> Palette.Gold
                            stage.isBoss && unlocked -> Palette.Red
                            else -> Palette.Ink
                        },
                    ),
                    Alignment.Center,
                ) {
                    Sprite(
                        stage.mob.art, Modifier.size(tile - 18.dp),
                        frame = if (isCurrent) null else 0,
                        tint = if (unlocked) null else Palette.Ink,
                    )
                    if (!unlocked) Sprite("ic_lock", Modifier.size(28.dp), tint = Palette.TextDim)
                }
                Tag("${stage.id}", if (stage.isBoss) Palette.Red else Palette.Purple, Modifier.align(Alignment.TopStart).offset(x = (-8).dp, y = (-6).dp))
                if (unlocked) Sprite(stage.mob.type.art, Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp).size(24.dp))
                if (isCurrent) HeroActor(save.look, Modifier.align(Alignment.CenterStart).offset(x = (-54).dp).size(60.dp))
            }
            Spacer(Modifier.height(4.dp))
            Label(
                if (unlocked) stage.mob.name else "???",
                pixel(13.sp, if (unlocked) Palette.Text else Palette.TextDim), maxLines = 1, outline = Palette.Ink,
            )
            if (unlocked) Stars(stars, size = 14.dp)
        }
    }
}

/**
 * The four moves as buttons. An arrow shows how each one fares against [type]: up for super
 * effective, down for resisted.
 */
@Composable
fun ExercisePicker(
    selected: Exercise,
    onSelect: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
    type: MonsterType? = null,
    /** A word on the selected tile, such as whether the camera picked it. */
    badge: String? = null,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Exercise.entries.forEach { ex ->
            val on = ex == selected
            Box(
                Modifier.weight(1f).height(62.dp)
                    .pixelBox(if (on) ex.color else Palette.Inset, border = if (on) Palette.Text else Palette.Ink)
                    .clickable(role = Role.RadioButton, onClickLabel = ex.label) { onSelect(ex) },
                Alignment.Center,
            ) {
                Sprite(ex.art, Modifier.size(42.dp), frame = if (on) null else 0, frameMs = 500, tint = if (on) Palette.Ink else ex.color)
                when (type?.multiplier(ex)) {
                    1.5f -> Sprite("ic_up", Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp))
                    0.5f -> Sprite("ic_down", Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp))
                    else -> Unit
                }
                if (on && badge != null) {
                    Label(badge, pixel(9.sp, Palette.Text), Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp), maxLines = 1, outline = Palette.Ink)
                }
            }
        }
    }
}

/** The briefing before a fight: who is waiting, in what order, and how much work it is. */
@Composable
fun StageDialog(save: GameSave, stage: Stage, onDismiss: () -> Unit, onFight: () -> Unit) {
    val m = stage.mob
    val moves = stage.waves.map { it.mob.weakness.floor }
    val movesPhone = moves.distinct().size > 1
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel(
            border = if (stage.isBoss) Palette.Red else Palette.Ink,
            footer = { PixelButton("FIGHT", onFight, Modifier.fillMaxWidth(), icon = "ic_sword", height = 54.dp, fontSize = 24) },
        ) {
            Scene(GameData.zone(stage.zone).art, Modifier.fillMaxWidth().height(150.dp).pixelBox(Palette.Ink, bevel = false).padding(3.dp)) { ground ->
                Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(
                        when { stage.isDaily -> "DAILY BOSS"; stage.isBoss -> "BOSS  ${stage.id}"; else -> "STAGE ${stage.id}" },
                        if (stage.isBoss) Palette.Red else Palette.Purple,
                    )
                    Spacer(Modifier.weight(1f))
                    if (stage.isStory) Stars(save.stageStars[stage.id] ?: 0)
                }
                Box(Modifier.align(BiasAlignment(-0.6f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = 44.dp, height = 8.dp))
                    HeroActor(save.look, Modifier.size(68.dp))
                }
                Box(Modifier.align(BiasAlignment(0.55f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = 60.dp, height = 8.dp))
                    MonsterActor(m.art, Modifier.size(if (stage.isBoss) 96.dp else 82.dp), flying = m.type == MonsterType.FLYING)
                }
            }
            Spacer(Modifier.height(6.dp))
            Label(m.name, pixel(24.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
            BodyText("“${m.taunt}”", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 12)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Fact("ic_bolt", "~${save.targetReps(stage)}", "REPS")
                Fact("ic_clock", "~${Difficulty.minutes(stage)}", "MINUTES")
                Fact("ic_heart", "${save.maxHp()}", "YOUR HP")
                Fact("ic_coin", "${stage.goldReward}", "REWARD")
            }
            Spacer(Modifier.height(8.dp))
            Label("LINEUP", pixel(12.sp, Palette.TextDim), maxLines = 1)
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                stage.waves.forEach { WaveRow(save, it) }
            }
            if (movesPhone) {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Sprite("ic_camera", Modifier.size(16.dp), tint = Palette.Gold)
                    BodyText(
                        if (moves.first()) "  Starts on the floor, then standing: you get a longer break to move the phone."
                        else "  Starts standing, then the floor: you get a longer break to move the phone.",
                        size = 12, color = Palette.Text,
                    )
                }
            }
        }
    }
}

/** One monster of a lineup: who it is, what it does, and the move and reps that beat it. */
@Composable
private fun WaveRow(save: GameSave, wave: Wave) {
    val mob = wave.mob
    val move = mob.weakness
    Row(
        Modifier.fillMaxWidth().pixelBox(Palette.Inset, border = if (wave.boss) Palette.Red else Palette.Ink, bevel = false, px = 2.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(mob.art, Modifier.size(38.dp), frame = 0)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite(mob.type.art, Modifier.size(14.dp))
                Label(" ${mob.name}", pixel(14.sp), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
            }
            if (mob.traits.isNotEmpty()) {
                Label(mob.traits.joinToString("  ·  ") { it.label }, pixel(11.sp, Palette.Orange), maxLines = 1)
            }
        }
        Spacer(Modifier.width(6.dp))
        Sprite(move.art, Modifier.size(30.dp), frame = 1, tint = move.color)
        Label("~${save.targetReps(wave)}", pixel(15.sp, move.color), Modifier.width(40.dp), align = TextAlign.End, maxLines = 1, outline = Palette.Ink)
    }
}

/** What the gauntlet is, and the record to beat. */
@Composable
fun GauntletDialog(save: GameSave, onDismiss: () -> Unit, onStart: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel(
            border = Palette.Purple,
            footer = { PixelButton("START RUN", onStart, Modifier.fillMaxWidth(), color = Palette.Purple, icon = "ic_sword", height = 54.dp, fontSize = 22) },
        ) {
            DialogTitle("THE GAUNTLET") { onDismiss() }
            Sprite("ic_tower", Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).size(64.dp), tint = Palette.Purple)
            BodyText(
                "Monsters keep coming, each tougher than the last, until you fall. " +
                    "They arrive five at a time in one posture, and every fifth is a boss.",
                Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center, color = Palette.Text,
            )
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Fact("ic_trophy", "${save.bestGauntlet}", "BEST RUN")
                Fact("ic_heart", "${save.maxHp()}", "YOUR HP")
                Fact("ic_coin", "${8 + save.nextStage().id / 4}", "PER KILL")
            }
        }
    }
}

@Composable
fun TrainingDialog(save: GameSave, start: Exercise, onDismiss: () -> Unit, onStart: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel(footer = { PixelButton("START", onStart, Modifier.fillMaxWidth(), height = 54.dp, fontSize = 24) }) {
            DialogTitle("FREE TRAINING") { onDismiss() }
            Sprite(start.art, Modifier.align(Alignment.CenterHorizontally).size(110.dp), frameMs = 550, tint = start.color)
            Label(start.label, pixel(24.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
            BodyText(
                "No monster, no timer. Practice earns a little XP; real gains come from battles.",
                Modifier.fillMaxWidth(), align = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Inset(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(start.attack, pixel(16.sp, start.color), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
                    Label("${save.repDamage(start).roundToInt()} DMG", pixel(14.sp), maxLines = 1, outline = Palette.Ink)
                }
                BodyText("${start.stat} LV ${save.statLevel(start)}", size = 12)
                BodyText(start.cameraTip, Modifier.padding(top = 2.dp), size = 13, color = Palette.Text)
            }
        }
    }
}

@Composable
private fun Fact(icon: String, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(18.dp))
            Label(" $value", pixel(18.sp), maxLines = 1, outline = Palette.Ink)
        }
        Label(label, pixel(11.sp, Palette.TextDim), maxLines = 1)
    }
}
