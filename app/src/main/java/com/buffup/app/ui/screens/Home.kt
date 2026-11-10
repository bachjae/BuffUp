package com.buffup.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.canClaim
import com.buffup.app.game.Progression.currentStreak
import com.buffup.app.game.Progression.level
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.questProgress
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Quest
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Counter
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.ScreenPadding
import com.buffup.app.ui.components.SectionTitle
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.artBitmap
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

@Composable
fun HomeScreen(
    save: GameSave,
    today: Long,
    onStage: (Stage) -> Unit,
    onTrain: (Exercise) -> Unit,
    onClaim: (Quest) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("BUFFUP", pixel(30.sp, Palette.Lime), Modifier.weight(1f))
            Counter("ic_flame", "${save.currentStreak(today)}")
            Spacer(Modifier.width(8.dp))
            Counter("ic_coin", "${save.gold}", color = Palette.Gold)
        }
        HeroCard(save)
        NextBattleCard(save, onStage)
        SectionTitle("Daily quests")
        Panel(padding = 0.dp) {
            Progression.dailyQuests(today, save.level()).forEachIndexed { i, quest ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Line))
                QuestRow(save, quest, onClaim)
            }
        }
        SectionTitle("Free training")
        Exercise.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { TrainTile(save, it, Modifier.weight(1f)) { onTrain(it) } }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun HeroCard(save: GameSave, modifier: Modifier = Modifier) {
    val level = save.level()
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(84.dp).background(Palette.Ink).border(2.dp, Palette.Line), Alignment.Center) {
                Sprite("hero", Modifier.size(72.dp), frameMs = 700)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(save.heroName, pixel(22.sp), Modifier.weight(1f, fill = false), maxLines = 1)
                    Spacer(Modifier.width(8.dp))
                    Tag("LV $level", Palette.Lime)
                }
                Spacer(Modifier.height(8.dp))
                StatBar(Progression.levelProgress(save.xp), Palette.Cyan, Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Row {
                    val into = save.xp - Progression.xpForLevel(level)
                    val span = Progression.xpForLevel(level + 1) - Progression.xpForLevel(level)
                    BodyText("$into / $span XP", Modifier.weight(1f), size = 12)
                    Sprite("ic_heart", Modifier.size(14.dp))
                    BodyText(" ${save.maxHp()} HP", size = 12)
                }
            }
        }
    }
}

@Composable
private fun NextBattleCard(save: GameSave, onStage: (Stage) -> Unit) {
    val stage = save.nextStage()
    val zone = GameData.zones[stage.zone - 1]
    val allCleared = GameData.stages.all { (save.stageStars[it.id] ?: 0) > 0 }
    Panel(padding = 0.dp, border = Palette.Lime) {
        Box(Modifier.fillMaxWidth().height(132.dp)) {
            Image(
                artBitmap(zone.art), contentDescription = null, modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop, filterQuality = FilterQuality.None,
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.25f)))
            Sprite(stage.monster.art, Modifier.align(Alignment.Center).size(if (stage.isBoss) 124.dp else 104.dp))
            Tag(
                if (stage.isBoss) "BOSS" else "STAGE ${stage.id}",
                if (stage.isBoss) Palette.Red else Palette.Lime,
                Modifier.align(Alignment.TopStart).padding(8.dp),
            )
        }
        Column(Modifier.padding(14.dp)) {
            Label(if (allCleared) "All monsters defeated!" else stage.monster.name, pixel(22.sp))
            BodyText(if (allCleared) "Rematch the Titan, or chase three stars on the map." else "“${stage.monster.taunt}”")
            Spacer(Modifier.height(12.dp))
            PixelButton("FIGHT", { onStage(stage) }, Modifier.fillMaxWidth(), icon = "ic_sword", height = 56.dp, fontSize = 24)
        }
    }
}

@Composable
private fun QuestRow(save: GameSave, quest: Quest, onClaim: (Quest) -> Unit) {
    val claimed = quest.id in save.questsClaimed
    val progress = save.questProgress(quest)
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Sprite(quest.art, Modifier.size(32.dp), frame = 1)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Label(quest.title, pixel(16.sp, if (claimed) Palette.TextDim else Palette.Text))
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatBar(progress / quest.target.toFloat(), Palette.Lime, Modifier.weight(1f), height = 10.dp)
                BodyText("  $progress/${quest.target}", size = 12)
            }
        }
        Spacer(Modifier.width(12.dp))
        when {
            claimed -> Sprite("ic_check", Modifier.size(28.dp), tint = Palette.Lime)
            save.canClaim(quest) -> PixelButton(
                "+${quest.rewardGold}", { onClaim(quest) }, Modifier.width(96.dp),
                color = Palette.Gold, icon = "ic_coin", height = 44.dp, fontSize = 16,
            )
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite("ic_coin", Modifier.size(16.dp))
                Label(" ${quest.rewardGold}", pixel(15.sp, Palette.Gold))
            }
        }
    }
}

@Composable
private fun TrainTile(save: GameSave, exercise: Exercise, modifier: Modifier, onClick: () -> Unit) {
    Panel(modifier.clickable(role = Role.Button, onClick = onClick), border = exercise.color, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(exercise.art, Modifier.size(44.dp), frameMs = 550, tint = exercise.color)
            Spacer(Modifier.width(8.dp))
            Column {
                Label(exercise.label, pixel(15.sp), maxLines = 1)
                BodyText("${exercise.stat} LV ${save.statLevel(exercise)}", size = 12)
            }
        }
    }
}
