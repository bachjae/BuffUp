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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.isUnlocked
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroSprite
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Stars
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

/** Horizontal position of each stage on the winding path, as a -1..1 bias. */
private val PATH = listOf(-0.5f, 0.05f, 0.55f, 0.1f, -0.45f)

@Composable
fun AdventureScreen(save: GameSave, onStage: (Stage) -> Unit) {
    val current = save.nextStage()
    // Open on the zone the player is working through.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current.zone - 1) * 6)
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        GameData.zones.forEach { zone ->
            item(key = "zone${zone.id}") {
                Scene(zone.art, Modifier.fillMaxWidth().height(170.dp), dim = 0.15f) { _ ->
                    Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        Tag("ZONE ${zone.id}", Palette.Purple)
                        Label(zone.name, pixel(26.sp), outline = Palette.Ink)
                        Label(zone.blurb, pixel(13.sp), outline = Palette.Ink)
                    }
                }
            }
            val stages = GameData.stages.filter { it.zone == zone.id }
            stages.forEachIndexed { i, stage ->
                item(key = stage.id) {
                    StageNode(
                        save, stage,
                        bias = PATH[i % PATH.size],
                        nextBias = if (i < stages.lastIndex) PATH[(i + 1) % PATH.size] else null,
                        isCurrent = stage.id == current.id && (save.stageStars[stage.id] ?: 0) == 0,
                        onStage = onStage,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StageNode(
    save: GameSave, stage: Stage, bias: Float, nextBias: Float?, isCurrent: Boolean, onStage: (Stage) -> Unit,
) {
    val unlocked = save.isUnlocked(stage.id)
    val stars = save.stageStars[stage.id] ?: 0
    val tile = if (stage.isBoss) 96.dp else 80.dp
    Box(Modifier.fillMaxWidth().height(138.dp).padding(horizontal = 16.dp)) {
        if (nextBias != null) {
            // A trail of stepping stones to the next stage.
            Canvas(Modifier.matchParentSize()) {
                val dot = 7.dp.toPx()
                val from = Offset(size.width / 2 * (1 + bias), size.height * 0.96f)
                val to = Offset(size.width / 2 * (1 + nextBias), size.height * 1.02f)
                val color = if (stars > 0) Palette.Gold else Palette.PanelLo
                for (n in 0..6) {
                    val p = from + (to - from) * (n / 6f)
                    drawRect(Palette.Ink, Offset(p.x - dot / 2 - 2, p.y - dot / 2 - 2), Size(dot + 4, dot + 4))
                    drawRect(color, Offset(p.x - dot / 2, p.y - dot / 2), Size(dot, dot))
                }
            }
        }
        Column(
            Modifier.align(BiasAlignment(bias, 0f)).width(150.dp)
                .clickable(enabled = unlocked, role = Role.Button, onClickLabel = "Fight ${stage.monster.name}") { onStage(stage) },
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
                        stage.monster.art, Modifier.size(tile - 18.dp),
                        frame = if (isCurrent) null else 0,
                        tint = if (unlocked) null else Palette.Ink,
                    )
                    if (!unlocked) Sprite("ic_lock", Modifier.size(28.dp), tint = Palette.TextDim)
                }
                if (unlocked) Sprite(stage.monster.type.art, Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp).size(24.dp))
                if (isCurrent) HeroActor(save.look, Modifier.align(Alignment.CenterStart).offset(x = (-50).dp).size(64.dp))
            }
            Spacer(Modifier.height(4.dp))
            Label(
                if (unlocked) stage.monster.name else "???",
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
fun ExercisePicker(selected: Exercise, onSelect: (Exercise) -> Unit, modifier: Modifier = Modifier, type: MonsterType? = null) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Exercise.entries.forEach { ex ->
            val on = ex == selected
            Box(
                Modifier.weight(1f).height(66.dp)
                    .pixelBox(if (on) ex.color else Palette.Inset, border = if (on) Palette.Text else Palette.Ink)
                    .clickable(role = Role.RadioButton, onClickLabel = ex.label) { onSelect(ex) },
                Alignment.Center,
            ) {
                Sprite(ex.art, Modifier.size(44.dp), frame = if (on) null else 0, frameMs = 500, tint = if (on) Palette.Ink else ex.color)
                when (type?.multiplier(ex)) {
                    1.5f -> Sprite("ic_up", Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp))
                    0.5f -> Sprite("ic_down", Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp))
                    else -> Unit
                }
            }
        }
    }
}

@Composable
fun StageDialog(save: GameSave, stage: Stage, onDismiss: () -> Unit, onFight: (Exercise) -> Unit) {
    val m = stage.monster
    var exercise by remember { mutableStateOf(m.weakness) }
    Dialog(onDismissRequest = onDismiss) {
        Panel(border = if (stage.isBoss) Palette.Red else Palette.Ink, padding = 10.dp) {
            Scene(GameData.zones[stage.zone - 1].art, Modifier.fillMaxWidth().height(170.dp).pixelBox(Palette.Ink, bevel = false).padding(3.dp)) { ground ->
                Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(
                        when { stage.isDaily -> "DAILY BOSS"; stage.isBoss -> "BOSS"; else -> "STAGE ${stage.id}" },
                        if (stage.isBoss) Palette.Red else Palette.Purple,
                    )
                    Spacer(Modifier.weight(1f))
                    if (!stage.isDaily) Stars(save.stageStars[stage.id] ?: 0)
                }
                Box(Modifier.align(BiasAlignment(-0.6f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = 44.dp, height = 8.dp))
                    HeroActor(save.look, Modifier.size(72.dp))
                }
                Box(Modifier.align(BiasAlignment(0.55f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = 60.dp, height = 8.dp))
                    MonsterActor(m.art, Modifier.size(if (stage.isBoss) 104.dp else 88.dp), flying = m.type == MonsterType.FLYING)
                }
            }
            Spacer(Modifier.height(8.dp))
            Label(m.name, pixel(24.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, outline = Palette.Ink)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Fact("ic_heart", "${m.maxHp}", "HP")
                Fact("ic_sword", "${m.attack}", "ATTACK")
                Fact("ic_coin", "${stage.goldReward}", "REWARD")
            }
            Spacer(Modifier.height(8.dp))
            Inset(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TypeBadge(m.type)
                    Spacer(Modifier.weight(1f))
                    Matchup(m.type)
                }
                BodyText(m.type.hint, Modifier.padding(top = 4.dp), color = Palette.Text, size = 13)
                m.traits.forEach { trait ->
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tag(trait.label.uppercase(), Palette.Orange)
                        BodyText("  ${trait.description}", size = 12)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Label("OPENING MOVE", pixel(12.sp, Palette.TextDim))
            Spacer(Modifier.height(4.dp))
            ExercisePicker(exercise, { exercise = it }, type = m.type)
            Spacer(Modifier.height(6.dp))
            MoveInfo(save, exercise, m.type.multiplier(exercise))
            Spacer(Modifier.height(10.dp))
            PixelButton("FIGHT", { onFight(exercise) }, Modifier.fillMaxWidth(), icon = "ic_sword", height = 56.dp, fontSize = 24)
        }
    }
}

@Composable
fun TrainingDialog(save: GameSave, start: Exercise, onDismiss: () -> Unit, onStart: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Panel {
            Tag("FREE TRAINING", start.color)
            Sprite(start.art, Modifier.align(Alignment.CenterHorizontally).size(120.dp), frameMs = 550, tint = start.color)
            Label(start.label, pixel(24.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, outline = Palette.Ink)
            BodyText(
                "No monster, no timer. Every rep earns XP and trains your ${start.stat.lowercase()}.",
                Modifier.fillMaxWidth(), align = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            MoveInfo(save, start, 1f)
            Spacer(Modifier.height(12.dp))
            PixelButton("START", onStart, Modifier.fillMaxWidth(), height = 56.dp, fontSize = 24)
        }
    }
}

@Composable
private fun MoveInfo(save: GameSave, exercise: Exercise, multiplier: Float) {
    Inset(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(exercise.attack, pixel(16.sp, exercise.color), Modifier.weight(1f), outline = Palette.Ink)
            Label(
                "${save.baseDamage(exercise)} DMG" + when (multiplier) { 1.5f -> "  x1.5"; 0.5f -> "  x0.5"; else -> "" },
                pixel(14.sp, when (multiplier) { 1.5f -> Palette.Lime; 0.5f -> Palette.Red; else -> Palette.Text }),
                outline = Palette.Ink,
            )
        }
        BodyText("${exercise.label} · ${exercise.stat} LV ${save.statLevel(exercise)}", size = 12)
        BodyText(exercise.cameraTip, Modifier.padding(top = 2.dp), size = 13, color = Palette.Text)
    }
}

@Composable
private fun Fact(icon: String, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(18.dp))
            Label(" $value", pixel(18.sp), outline = Palette.Ink)
        }
        Label(label, pixel(11.sp, Palette.TextDim))
    }
}
