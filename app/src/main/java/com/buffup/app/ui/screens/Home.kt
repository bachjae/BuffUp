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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Counter
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroSprite
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.SectionTitle
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Stars
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

/** Where characters' feet sit in a [Scene], as a vertical bias. Matches the path in the art. */
val PATH_BIAS = 0.72f

@Composable
fun HomeScreen(
    save: GameSave,
    today: Long,
    onStage: (Stage) -> Unit,
    onTrain: (Exercise) -> Unit,
    onClaim: (Quest) -> Unit,
) {
    val stage = save.nextStage()
    Column(Modifier.fillMaxSize()) {
        // ---- The world: hero and the next monster, facing off ----
        Scene(GameData.zones[stage.zone - 1].art, Modifier.fillMaxWidth().height(300.dp)) {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LevelChip(save, Modifier.weight(1f))
                Counter("ic_flame", "${save.currentStreak(today)}")
                Counter("ic_coin", "${save.gold}", color = Palette.Gold)
            }
            Box(Modifier.align(BiasAlignment(-0.62f, PATH_BIAS)), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 70.dp, height = 14.dp).offset(y = 4.dp))
                HeroActor(save.look, Modifier.size(120.dp))
            }
            val big = if (stage.isBoss) 132.dp else 108.dp
            Column(
                Modifier.align(BiasAlignment(0.62f, PATH_BIAS)).clickable(role = Role.Button, onClickLabel = "Fight") { onStage(stage) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TypeBadge(stage.monster.type)
                Box(contentAlignment = Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = big * 0.7f, height = 14.dp).offset(y = 2.dp))
                    MonsterActor(stage.monster.art, Modifier.size(big), flying = stage.monster.type == MonsterType.FLYING)
                }
            }
        }

        // ---- Everything else scrolls under the scene ----
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StageCard(save, stage, onStage)
            DailyBossCard(save, today, onStage)
            SectionTitle("Daily quests")
            Panel(padding = 4.dp) {
                Progression.dailyQuests(today, save.level()).forEachIndexed { i, quest ->
                    if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.dp).background(Palette.PanelLo))
                    QuestRow(save, quest, onClaim)
                }
            }
            SectionTitle("Free training")
            Exercise.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { TrainTile(save, it, Modifier.weight(1f)) { onTrain(it) } }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/** Level badge with the XP bar attached, as in the top-left of an RPG HUD. */
@Composable
fun LevelChip(save: GameSave, modifier: Modifier = Modifier) {
    val level = save.level()
    val into = save.xp - Progression.xpForLevel(level)
    val span = Progression.xpForLevel(level + 1) - Progression.xpForLevel(level)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).pixelBox(Palette.Cyan, px = 2.dp), Alignment.Center) {
            Label("$level", pixel(18.sp), outline = Palette.Ink)
        }
        StatBar(Progression.levelProgress(save.xp), Palette.Cyan, Modifier.weight(1f).offset(x = (-3).dp), height = 24.dp) {
            Label("$into/$span XP", pixel(12.sp), Modifier.align(Alignment.Center), outline = Palette.Ink)
        }
    }
}

@Composable
fun TypeBadge(type: MonsterType, modifier: Modifier = Modifier) {
    Row(
        modifier.pixelBox(Palette.Inset, px = 2.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(type.art, Modifier.size(18.dp))
        Label(" ${type.label.uppercase()}", pixel(12.sp), outline = Palette.Ink)
    }
}

/** "Weak to" and "resists" as two icon rows, used wherever a monster is introduced. */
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
            Box(Modifier.size(64.dp).pixelBox(Palette.Inset, bevel = false), Alignment.Center) {
                Sprite(m.art, Modifier.size(52.dp), frame = 0)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(if (stage.isBoss) "BOSS" else "STAGE ${stage.id}", if (stage.isBoss) Palette.Red else Palette.Purple)
                    Spacer(Modifier.width(6.dp))
                    Stars(save.stageStars[stage.id] ?: 0, size = 14.dp)
                }
                Label(if (allCleared) "All cleared!" else m.name, pixel(20.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                BodyText(if (allCleared) "Rematch for three stars." else "“${m.taunt}”", size = 12)
            }
            Spacer(Modifier.width(8.dp))
            Inset(padding = 6.dp) {
                Label("WEAK TO", pixel(10.sp, Palette.TextDim), Modifier.align(Alignment.CenterHorizontally))
                Sprite(m.weakness.art, Modifier.size(40.dp).align(Alignment.CenterHorizontally), frameMs = 550, tint = m.weakness.color)
            }
        }
    }
}

@Composable
private fun DailyBossCard(save: GameSave, today: Long, onStage: (Stage) -> Unit) {
    val boss = GameData.dailyBoss(today, save.level())
    val done = save.dailyBossDone(today)
    Panel(Modifier.fillMaxWidth(), color = if (done) Palette.PanelLo else Palette.Panel, border = if (done) Palette.Ink else Palette.Gold, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_chest", Modifier.size(40.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Label("DAILY BOSS", pixel(12.sp, Palette.Gold), outline = Palette.Ink)
                Label(boss.monster.name, pixel(18.sp), maxLines = 1, outline = Palette.Ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sprite(boss.monster.type.art, Modifier.size(14.dp))
                    BodyText(" ${boss.monster.type.label} · ", size = 12)
                    Sprite("ic_coin", Modifier.size(14.dp))
                    BodyText(" ${boss.goldReward}", size = 12, color = Palette.Gold)
                }
            }
            if (done) {
                Sprite("ic_check", Modifier.size(28.dp), tint = Palette.Lime)
            } else {
                PixelButton("FIGHT", { onStage(boss) }, Modifier.width(104.dp), color = Palette.Gold, height = 44.dp, fontSize = 17)
            }
        }
    }
}

@Composable
private fun QuestRow(save: GameSave, quest: Quest, onClaim: (Quest) -> Unit) {
    val claimed = quest.id in save.questsClaimed
    val progress = save.questProgress(quest)
    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Sprite(quest.art, Modifier.size(30.dp), frame = 1)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Label(quest.title, pixel(15.sp, if (claimed) Palette.TextDim else Palette.Text), outline = Palette.Ink)
            Spacer(Modifier.height(4.dp))
            StatBar(progress / quest.target.toFloat(), Palette.Lime, Modifier.fillMaxWidth(), height = 18.dp) {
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
    Panel(modifier.clickable(role = Role.Button, onClick = onClick), padding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).pixelBox(Palette.Inset, bevel = false, px = 2.dp), Alignment.Center) {
                Sprite(exercise.art, Modifier.size(38.dp), frameMs = 550, tint = exercise.color)
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Label(exercise.label, pixel(14.sp), maxLines = 1, outline = Palette.Ink)
                BodyText("${exercise.stat} LV ${save.statLevel(exercise)}", size = 12)
            }
        }
    }
}
