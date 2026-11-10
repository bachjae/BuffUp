package com.buffup.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.isUnlocked
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Stars
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.artBitmap
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

/** Horizontal position of each stage on the winding path, as a -1..1 bias. */
private val PATH = listOf(-0.7f, -0.1f, 0.6f, 0.2f, -0.5f)

@Composable
fun AdventureScreen(save: GameSave, onStage: (Stage) -> Unit) {
    val current = save.nextStage()
    // Open on the zone the player is working through.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current.zone - 1) * 6)
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        GameData.zones.forEach { zone ->
            item(key = "zone${zone.id}") {
                Box(Modifier.fillMaxWidth().height(96.dp)) {
                    Image(
                        artBitmap(zone.art), contentDescription = null, modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop, filterQuality = FilterQuality.None,
                    )
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)))
                    Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                        Tag("ZONE ${zone.id}", Palette.Lime)
                        Label(zone.name, pixel(24.sp))
                        BodyText(zone.blurb, color = Palette.Text, size = 13)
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
    Box(Modifier.fillMaxWidth().height(132.dp).padding(horizontal = 16.dp)) {
        if (nextBias != null) {
            // A dotted trail of pixels to the next stage.
            Canvas(Modifier.matchParentSize()) {
                val dot = 6.dp.toPx()
                val from = Offset(size.width / 2 * (1 + bias * 0.72f), size.height * 0.97f)
                val to = Offset(size.width / 2 * (1 + nextBias * 0.72f), size.height * 1.02f)
                val color = if (stars > 0) Palette.Lime else Palette.Line
                for (n in 0..6) {
                    val p = from + (to - from) * (n / 6f)
                    drawRect(color, Offset(p.x - dot / 2, p.y - dot / 2), Size(dot, dot))
                }
            }
        }
        Column(
            Modifier.align(BiasAlignment(bias * 0.72f, 0f)).width(132.dp)
                .clickable(enabled = unlocked, role = Role.Button, onClickLabel = "Fight ${stage.monster.name}") { onStage(stage) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(tile).padding(top = 4.dp).background(Palette.Ink))
                Box(
                    Modifier.size(tile)
                        .background(if (unlocked) Palette.Panel else Palette.Bg)
                        .border(3.dp, when {
                            isCurrent -> Palette.Lime
                            stage.isBoss && unlocked -> Palette.Red
                            else -> Palette.Line
                        }),
                    Alignment.Center,
                ) {
                    Sprite(
                        stage.monster.art, Modifier.size(tile - 16.dp),
                        frame = if (isCurrent) null else 0,
                        tint = if (unlocked) null else Palette.Line,
                    )
                    if (!unlocked) Sprite("ic_lock", Modifier.size(28.dp), tint = Palette.TextDim)
                }
                if (isCurrent) Tag("NEXT", Palette.Lime, Modifier.align(Alignment.TopCenter))
            }
            Spacer(Modifier.height(4.dp))
            Label(
                if (unlocked) stage.monster.name else "???",
                pixel(13.sp, if (unlocked) Palette.Text else Palette.TextDim), maxLines = 1,
            )
            if (unlocked) Stars(stars, size = 14.dp)
        }
    }
}

@Composable
fun ExercisePicker(selected: Exercise, onSelect: (Exercise) -> Unit, modifier: Modifier = Modifier, weakness: Exercise? = null) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Exercise.entries.forEach { ex ->
            val on = ex == selected
            Box(
                Modifier.weight(1f).height(64.dp)
                    .background(if (on) ex.color else Palette.Ink)
                    .border(2.dp, if (on) Palette.Text else ex.color)
                    .clickable(role = Role.RadioButton, onClickLabel = ex.label) { onSelect(ex) },
                Alignment.Center,
            ) {
                Sprite(ex.art, Modifier.size(44.dp), frame = if (on) null else 0, frameMs = 500, tint = if (on) Palette.Ink else ex.color)
                if (ex == weakness) Tag("WEAK", Palette.Red, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

@Composable
fun StageDialog(save: GameSave, stage: Stage, onDismiss: () -> Unit, onFight: (Exercise) -> Unit) {
    val m = stage.monster
    var exercise by remember { mutableStateOf(m.weakness) }
    Dialog(onDismissRequest = onDismiss) {
        Panel(border = if (stage.isBoss) Palette.Red else Palette.Lime) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(if (stage.isBoss) "BOSS" else "STAGE ${stage.id}", if (stage.isBoss) Palette.Red else Palette.Lime)
                Spacer(Modifier.weight(1f))
                Stars(save.stageStars[stage.id] ?: 0)
            }
            Sprite(m.art, Modifier.align(Alignment.CenterHorizontally).size(132.dp))
            Label(m.name, pixel(24.sp), Modifier.fillMaxWidth(), align = TextAlign.Center)
            BodyText("“${m.taunt}”", Modifier.fillMaxWidth(), align = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Fact("ic_heart", "${m.maxHp}", "HP")
                Fact("ic_sword", "${m.attack}", "ATTACK")
                Fact("ic_coin", "${stage.goldReward}", "REWARD")
            }
            Spacer(Modifier.height(12.dp))
            Label("OPENING MOVE", pixel(13.sp, Palette.TextDim))
            Spacer(Modifier.height(6.dp))
            ExercisePicker(exercise, { exercise = it }, weakness = m.weakness)
            Spacer(Modifier.height(8.dp))
            MoveInfo(save, exercise, weak = exercise == m.weakness)
            Spacer(Modifier.height(12.dp))
            PixelButton("FIGHT", { onFight(exercise) }, Modifier.fillMaxWidth(), icon = "ic_sword", height = 56.dp, fontSize = 24)
        }
    }
}

@Composable
fun TrainingDialog(save: GameSave, start: Exercise, onDismiss: () -> Unit, onStart: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Panel(border = start.color) {
            Tag("FREE TRAINING", start.color)
            Sprite(start.art, Modifier.align(Alignment.CenterHorizontally).size(120.dp), frameMs = 550, tint = start.color)
            Label(start.label, pixel(24.sp), Modifier.fillMaxWidth(), align = TextAlign.Center)
            BodyText(
                "No monster, no timer. Every rep earns XP and trains your ${start.stat.lowercase()}.",
                Modifier.fillMaxWidth(), align = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            MoveInfo(save, start, weak = false)
            Spacer(Modifier.height(12.dp))
            PixelButton("START", onStart, Modifier.fillMaxWidth(), color = start.color, height = 56.dp, fontSize = 24)
        }
    }
}

@Composable
private fun MoveInfo(save: GameSave, exercise: Exercise, weak: Boolean) {
    Column(Modifier.fillMaxWidth().background(Palette.Ink).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(exercise.attack, pixel(16.sp, exercise.color), Modifier.weight(1f))
            Label("${save.baseDamage(exercise)} DMG" + if (weak) "  x1.5" else "", pixel(14.sp, if (weak) Palette.Red else Palette.Text))
        }
        BodyText("${exercise.label} · ${exercise.stat} LV ${save.statLevel(exercise)}", size = 12)
        Spacer(Modifier.height(4.dp))
        BodyText(exercise.cameraTip, size = 13, color = Palette.Text)
    }
}

@Composable
private fun Fact(icon: String, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(18.dp))
            Label(" $value", pixel(18.sp))
        }
        Label(label, pixel(11.sp, Palette.TextDim))
    }
}
