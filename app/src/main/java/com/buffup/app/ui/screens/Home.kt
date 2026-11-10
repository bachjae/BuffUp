package com.buffup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.canClaim
import com.buffup.app.game.Progression.currentStreak
import com.buffup.app.game.Progression.dailyBossDone
import com.buffup.app.game.Progression.level
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.questProgress
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Quest
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Counter
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Stars
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

/**
 * The hub: the hero facing the next monster fills the screen, with one card about that fight
 * underneath. Quests, the daily boss and training sit behind the round buttons on the left.
 */
@Composable
fun HomeScreen(
    save: GameSave,
    today: Long,
    onStage: (Stage) -> Unit,
    onTrain: (Exercise) -> Unit,
    onClaim: (Quest) -> Unit,
) {
    val stage = save.nextStage()
    val quests = Progression.dailyQuests(today, save.level())
    val daily = GameData.dailyBoss(today, save.level())
    var showQuests by remember { mutableStateOf(false) }
    var showTraining by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Scene(GameData.zones[stage.zone - 1].art, Modifier.fillMaxWidth().weight(1f)) { ground ->
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LevelChip(save, Modifier.weight(1f))
                Counter("ic_flame", "${save.currentStreak(today)}")
                Counter("ic_coin", "${save.gold}", color = Palette.Gold)
            }

            Column(
                Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.statusBars).padding(start = 10.dp, top = 64.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Bubble("ic_check", "Quests", alert = quests.any { save.canClaim(it) }) { showQuests = true }
                Bubble("ic_chest", "Daily", alert = !save.dailyBossDone(today)) { onStage(daily) }
                Bubble("ic_target", "Train") { showTraining = true }
            }

            Box(Modifier.align(BiasAlignment(-0.55f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 84.dp, height = 16.dp).offset(y = 6.dp))
                HeroActor(save.look, Modifier.size(132.dp))
            }
            val big = if (stage.isBoss) 156.dp else 132.dp
            Column(
                Modifier.align(BiasAlignment(0.6f, 1f)).padding(bottom = ground)
                    .clickable(role = Role.Button, onClickLabel = "Fight ${stage.monster.name}") { onStage(stage) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TypeBadge(stage.monster.type)
                Spacer(Modifier.height(big * 0.42f))
                Box(contentAlignment = Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = big * 0.62f, height = 16.dp).offset(y = 6.dp))
                    MonsterActor(stage.monster.art, Modifier.size(big), flying = stage.monster.type == MonsterType.FLYING)
                }
            }
        }

        Box(Modifier.fillMaxWidth().background(Palette.Bg).padding(horizontal = 12.dp, vertical = 10.dp)) {
            StageCard(save, stage, onStage)
        }
    }

    if (showQuests) {
        Dialog(onDismissRequest = { showQuests = false }) {
            Panel(padding = 10.dp) {
                Label("DAILY QUESTS", pixel(22.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, outline = Palette.Ink)
                Spacer(Modifier.height(6.dp))
                quests.forEach { quest ->
                    Inset(Modifier.fillMaxWidth().padding(top = 6.dp), padding = 8.dp) { QuestRow(save, quest, onClaim) }
                }
                Spacer(Modifier.height(10.dp))
                BodyText("New quests every day at midnight.", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 12)
            }
        }
    }
    if (showTraining) {
        Dialog(onDismissRequest = { showTraining = false }) {
            Panel(padding = 10.dp) {
                Label("FREE TRAINING", pixel(22.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, outline = Palette.Ink)
                BodyText("No monster, no timer. Just reps and XP.", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 13)
                Spacer(Modifier.height(4.dp))
                Exercise.entries.chunked(2).forEach { pair ->
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { ex ->
                            TrainTile(save, ex, Modifier.weight(1f)) {
                                showTraining = false
                                onTrain(ex)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A round shortcut on the edge of the scene, with a red dot when it wants attention. */
@Composable
private fun Bubble(icon: String, label: String, alert: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.width(60.dp).clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(Modifier.size(52.dp).pixelBox(Palette.Panel, px = 4.dp), Alignment.Center) { Sprite(icon, Modifier.size(28.dp)) }
            if (alert) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(20.dp).pixelBox(Palette.Red, px = 2.dp), Alignment.Center) {
                    Label("!", pixel(12.sp), outline = Palette.Ink)
                }
            }
        }
        Label(label.uppercase(), pixel(11.sp), Modifier.padding(top = 2.dp), outline = Palette.Ink)
    }
}

/** Level badge with the XP bar attached, as in the top-left of an RPG HUD. */
@Composable
fun LevelChip(save: GameSave, modifier: Modifier = Modifier) {
    val level = save.level()
    val into = save.xp - Progression.xpForLevel(level)
    val span = Progression.xpForLevel(level + 1) - Progression.xpForLevel(level)
    Box(modifier, Alignment.CenterStart) {
        StatBar(Progression.levelProgress(save.xp), Palette.Cyan, Modifier.fillMaxWidth().padding(start = 24.dp), height = 26.dp) {
            Label("$into/$span XP", pixel(12.sp), Modifier.align(Alignment.Center), outline = Palette.Ink)
        }
        Box(Modifier.size(40.dp).pixelBox(Palette.Cyan, px = 4.dp), Alignment.Center) {
            Label("$level", pixel(18.sp), outline = Palette.Ink)
        }
    }
}

@Composable
fun TypeBadge(type: MonsterType, modifier: Modifier = Modifier) {
    Row(
        modifier.pixelBox(Palette.Inset, px = 2.dp).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(type.art, Modifier.size(18.dp))
        Label(" ${type.label.uppercase()}", pixel(12.sp), outline = Palette.Ink)
    }
}

/** "Weak to" and "resists" as two icon groups, used wherever a monster is introduced. */
@Composable
fun Matchup(type: MonsterType, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_up", Modifier.size(16.dp))
            Sprite(type.weak.art, Modifier.size(26.dp), frame = 1, tint = type.weak.color)
            Label(" x1.5", pixel(13.sp, Palette.Lime), outline = Palette.Ink)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_down", Modifier.size(16.dp))
            Sprite(type.resist.art, Modifier.size(26.dp), frame = 1, tint = type.resist.color)
            Label(" x0.5", pixel(13.sp, Palette.Red), outline = Palette.Ink)
        }
    }
}

@Composable
private fun StageCard(save: GameSave, stage: Stage, onStage: (Stage) -> Unit) {
    val m = stage.monster
    val allCleared = GameData.stages.all { (save.stageStars[it.id] ?: 0) > 0 }
    Panel(Modifier.fillMaxWidth().clickable(role = Role.Button) { onStage(stage) }, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp).pixelBox(Palette.Inset, bevel = false), Alignment.Center) {
                Sprite(m.art, Modifier.size(64.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(if (stage.isBoss) "BOSS" else "STAGE ${stage.id}", if (stage.isBoss) Palette.Red else Palette.Purple)
                    Spacer(Modifier.width(6.dp))
                    Stars(save.stageStars[stage.id] ?: 0, size = 16.dp)
                }
                Label(if (allCleared) "All cleared!" else m.name, pixel(21.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                BodyText(if (allCleared) "Rematch for three stars." else "“${m.taunt}”", size = 12)
            }
            Spacer(Modifier.width(8.dp))
            Inset(padding = 6.dp) {
                Label("WEAK TO", pixel(10.sp, Palette.TextDim), Modifier.align(Alignment.CenterHorizontally))
                Sprite(m.weakness.art, Modifier.size(44.dp).align(Alignment.CenterHorizontally), frameMs = 550, tint = m.weakness.color)
            }
        }
    }
}

@Composable
private fun QuestRow(save: GameSave, quest: Quest, onClaim: (Quest) -> Unit) {
    val claimed = quest.id in save.questsClaimed
    val progress = save.questProgress(quest)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Sprite(quest.art, Modifier.size(30.dp), frame = 1)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Label(quest.title, pixel(15.sp, if (claimed) Palette.TextDim else Palette.Text), outline = Palette.Ink)
            Spacer(Modifier.height(4.dp))
            StatBar(progress / quest.target.toFloat(), Palette.Lime, Modifier.fillMaxWidth(), height = 20.dp) {
                Label("$progress/${quest.target}", pixel(11.sp), Modifier.align(Alignment.Center), outline = Palette.Ink)
            }
        }
        Spacer(Modifier.width(10.dp))
        when {
            claimed -> Sprite("ic_check", Modifier.size(28.dp), tint = Palette.Lime)
            save.canClaim(quest) -> PixelButton(
                "+${quest.rewardGold}", { onClaim(quest) }, Modifier.width(92.dp),
                color = Palette.Gold, icon = "ic_coin", height = 42.dp, fontSize = 15,
            )
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite("ic_coin", Modifier.size(18.dp))
                Label(" ${quest.rewardGold}", pixel(15.sp, Palette.Gold), outline = Palette.Ink)
            }
        }
    }
}

@Composable
private fun TrainTile(save: GameSave, exercise: Exercise, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.pixelBox(Palette.PanelLo).clickable(role = Role.Button, onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Sprite(exercise.art, Modifier.size(56.dp), frameMs = 550, tint = exercise.color)
        Label(exercise.label, pixel(14.sp), maxLines = 1, outline = Palette.Ink)
        BodyText("${exercise.stat} LV ${save.statLevel(exercise)}", size = 12)
    }
}
