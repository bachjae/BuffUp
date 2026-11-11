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
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Difficulty.targetReps
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.canClaim
import com.buffup.app.game.Progression.chestGold
import com.buffup.app.game.Progression.chestReady
import com.buffup.app.game.Progression.currentStreak
import com.buffup.app.game.Progression.dailyBossDone
import com.buffup.app.game.Progression.gauntletUnlocked
import com.buffup.app.game.Progression.level
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.questProgress
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Progression.trophyProgress
import com.buffup.app.game.Quest
import com.buffup.app.game.Stage
import com.buffup.app.game.Trophy
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Counter
import com.buffup.app.ui.components.DialogPanel
import com.buffup.app.ui.components.DialogTitle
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
 * The hub: the hero facing the next monster fills the screen, with the week so far and one card
 * about that fight underneath. Everything else sits behind the round buttons on the edges.
 */
@Composable
fun HomeScreen(
    save: GameSave,
    today: Long,
    actions: GameActions,
    onStage: (Stage) -> Unit,
    onTrain: (Exercise) -> Unit,
    onGauntlet: () -> Unit,
) {
    val stage = save.nextStage()
    val quests = Progression.dailyQuests(today, save)
    val daily = GameData.dailyBoss(today, stage.id)
    var showQuests by remember { mutableStateOf(false) }
    var showTraining by remember { mutableStateOf(false) }
    var showTrophies by remember { mutableStateOf(false) }
    var showChest by remember { mutableStateOf(false) }
    var showLocked by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Scene(GameData.zone(stage.zone).art, Modifier.fillMaxWidth().weight(1f)) { ground ->
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LevelChip(save, Modifier.weight(1f))
                Counter("ic_flame", "${save.currentStreak(today)}")
                Counter("ic_coin", "${save.gold}", color = Palette.Gold)
            }

            // One row of shortcuts under the HUD keeps the scene itself clear on any screen size.
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 6.dp, end = 6.dp, top = 56.dp),
                verticalAlignment = Alignment.Top,
            ) {
                val slot = Modifier.weight(1f)
                Bubble("ic_check", "Quests", slot, alert = quests.any { save.canClaim(it) }) { showQuests = true }
                Bubble("ic_skull", "Daily", slot, alert = !save.dailyBossDone(today)) { onStage(daily) }
                Bubble("ic_chest", "Chest", slot, alert = save.chestReady(today)) { showChest = true }
                Bubble("ic_target", "Train", slot) { showTraining = true }
                Bubble("ic_tower", "Gauntlet", slot, locked = !save.gauntletUnlocked()) {
                    if (save.gauntletUnlocked()) onGauntlet() else showLocked = true
                }
                Bubble("ic_trophy", "Trophies", slot, alert = GameData.trophies.any { save.canClaim(it) }) { showTrophies = true }
            }

            Box(Modifier.align(BiasAlignment(-0.5f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 76.dp, height = 14.dp).offset(y = 5.dp))
                HeroActor(save.look, Modifier.size(120.dp))
            }
            val big = if (stage.isBoss) 140.dp else 120.dp
            Column(
                Modifier.align(BiasAlignment(0.55f, 1f)).padding(bottom = ground)
                    .clickable(role = Role.Button, onClickLabel = "Fight ${stage.mob.name}") { onStage(stage) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TypeBadge(stage.mob.type)
                Spacer(Modifier.height(big * 0.42f))
                Box(contentAlignment = Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = big * 0.62f, height = 14.dp).offset(y = 5.dp))
                    MonsterActor(stage.mob.art, Modifier.size(big), flying = stage.mob.type == MonsterType.FLYING)
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().background(Palette.Bg).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!save.calibrated) CalibrateCard(actions.fitnessTest) else WeekStrip(save, today)
            StageCard(save, stage, onStage)
        }
    }

    if (showQuests) {
        Dialog(onDismissRequest = { showQuests = false }) {
            DialogPanel {
                DialogTitle("DAILY QUESTS") { showQuests = false }
                quests.forEach { quest ->
                    Inset(Modifier.fillMaxWidth().padding(top = 8.dp), padding = 8.dp) { QuestRow(save, quest, actions.claimQuest) }
                }
                Spacer(Modifier.height(10.dp))
                BodyText("New quests every day at midnight.", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 12)
            }
        }
    }
    if (showTraining) {
        Dialog(onDismissRequest = { showTraining = false }) {
            DialogPanel {
                DialogTitle("FREE TRAINING") { showTraining = false }
                BodyText("No monster, no timer. Practice your form.", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 13)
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
    if (showTrophies) TrophiesDialog(save, actions.claimTrophy) { showTrophies = false }
    if (showChest) ChestDialog(save, today, actions.claimChest) { showChest = false }
    if (showLocked) {
        Dialog(onDismissRequest = { showLocked = false }) {
            DialogPanel {
                DialogTitle("THE GAUNTLET") { showLocked = false }
                Sprite("ic_lock", Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).size(48.dp), tint = Palette.TextDim)
                BodyText(
                    "An endless run of monsters. Beat ${GameData.stage(GameData.GAUNTLET_UNLOCK_STAGE).mob.name}, the first zone boss, to open it.",
                    Modifier.fillMaxWidth().padding(top = 8.dp), align = TextAlign.Center, color = Palette.Text,
                )
            }
        }
    }
}

/** A round shortcut on the edge of the scene, with a red dot when it wants attention. */
@Composable
private fun Bubble(icon: String, label: String, modifier: Modifier = Modifier, alert: Boolean = false, locked: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(Modifier.size(46.dp).pixelBox(if (locked) Palette.PanelLo else Palette.Panel, px = 4.dp), Alignment.Center) {
                Sprite(icon, Modifier.size(24.dp), tint = if (locked) Palette.PanelHi else null)
            }
            if (alert) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(20.dp).pixelBox(Palette.Red, px = 2.dp), Alignment.Center) {
                    Label("!", pixel(12.sp), outline = Palette.Ink)
                }
            }
            if (locked) Sprite("ic_lock", Modifier.align(Alignment.BottomEnd).size(18.dp), tint = Palette.Gold)
        }
        Label(label.uppercase(), pixel(10.sp), Modifier.padding(top = 2.dp, start = 1.dp, end = 1.dp), maxLines = 1, outline = Palette.Ink)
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
            Label("$into/$span XP", pixel(12.sp), Modifier.align(Alignment.Center).padding(start = 12.dp), maxLines = 1, outline = Palette.Ink)
        }
        Box(Modifier.size(40.dp).pixelBox(Palette.Cyan, px = 4.dp), Alignment.Center) {
            Label("$level", pixel(18.sp), maxLines = 1, outline = Palette.Ink)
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
        Label(" ${type.label.uppercase()}", pixel(12.sp), maxLines = 1, outline = Palette.Ink)
    }
}

/** "Weak to" and "resists" as two icon groups, used wherever a monster is introduced. */
@Composable
fun Matchup(type: MonsterType, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_up", Modifier.size(16.dp))
            Sprite(type.weak.art, Modifier.size(26.dp), frame = 1, tint = type.weak.color)
            Label(" x1.5", pixel(13.sp, Palette.Lime), maxLines = 1, outline = Palette.Ink)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_down", Modifier.size(16.dp))
            Sprite(type.resist.art, Modifier.size(26.dp), frame = 1, tint = type.resist.color)
            Label(" x0.5", pixel(13.sp, Palette.Red), maxLines = 1, outline = Palette.Ink)
        }
    }
}

/** Shown until the hero has a fitness level: an invitation to the test. */
@Composable
private fun CalibrateCard(onTest: () -> Unit) {
    Panel(Modifier.fillMaxWidth(), border = Palette.Gold, padding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_dumbbell", Modifier.size(30.dp), tint = Palette.Gold)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Label("FIND YOUR LEVEL", pixel(15.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
                BodyText("A 3-minute test sizes monsters to you.", size = 12)
            }
            Spacer(Modifier.width(8.dp))
            PixelButton("TEST", onTest, Modifier.width(92.dp), color = Palette.Gold, height = 40.dp, fontSize = 16)
        }
    }
}

private val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

/** Monday of the week [day] falls in. Day 0 of the epoch was a Thursday. */
fun weekStart(day: Long): Long = day - Math.floorMod(day + 3, 7L)

/** The current week at a glance: which days had a workout, and how many reps so far. */
@Composable
fun WeekStrip(save: GameSave, today: Long, modifier: Modifier = Modifier) {
    val monday = weekStart(today)
    val reps = (0 until 7).sumOf { save.dayLog[monday + it] ?: 0 }
    Row(modifier.fillMaxWidth().pixelBox(Palette.PanelLo, px = 2.dp).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DAY_LETTERS.forEachIndexed { i, letter ->
                val day = monday + i
                val done = (save.dayLog[day] ?: 0) > 0
                Box(
                    Modifier.size(24.dp).pixelBox(
                        fill = when { done -> Palette.Lime; day > today -> Palette.Inset; else -> Palette.Panel },
                        border = if (day == today) Palette.Gold else Palette.Ink, px = 2.dp, bevel = false,
                    ),
                    Alignment.Center,
                ) {
                    if (done) Sprite("ic_check", Modifier.size(12.dp), tint = Palette.Ink)
                    else Label(letter, pixel(10.sp, if (day > today) Palette.PanelHi else Palette.TextDim), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Label("THIS WEEK", pixel(10.sp, Palette.TextDim), maxLines = 1)
            Label("$reps REPS", pixel(15.sp), maxLines = 1, outline = Palette.Ink)
        }
    }
}

@Composable
private fun StageCard(save: GameSave, stage: Stage, onStage: (Stage) -> Unit) {
    val m = stage.mob
    Panel(Modifier.fillMaxWidth().clickable(role = Role.Button) { onStage(stage) }, border = if (stage.isBoss) Palette.Red else Palette.Ink, padding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(68.dp).pixelBox(Palette.Inset, bevel = false), Alignment.Center) {
                Sprite(m.art, Modifier.size(60.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(if (stage.isBoss) "BOSS  ${stage.id}" else "STAGE ${stage.id}", if (stage.isBoss) Palette.Red else Palette.Purple)
                    Spacer(Modifier.width(6.dp))
                    Label(GameData.zone(stage.zone).name, pixel(11.sp, Palette.TextDim), Modifier.weight(1f), maxLines = 1)
                }
                Label(m.name, pixel(20.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                Label(
                    "${stage.waves.size} monsters  ·  ~${save.targetReps(stage)} reps  ·  ~${Difficulty.minutes(stage)} min",
                    pixel(12.sp, Palette.TextDim), maxLines = 1,
                )
            }
            Spacer(Modifier.width(6.dp))
            Lineup(stage)
        }
    }
}

/** The moves a stage calls for, in the order its monsters appear. */
@Composable
private fun Lineup(stage: Stage) {
    val moves = stage.waves.map { it.mob.weakness }.distinct()
    Inset(padding = 5.dp) {
        Label("MOVES", pixel(10.sp, Palette.TextDim), Modifier.align(Alignment.CenterHorizontally), maxLines = 1)
        moves.chunked(2).forEach { pair ->
            Row { pair.forEach { Sprite(it.art, Modifier.size(26.dp), frame = 1, tint = it.color) } }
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
            Label(quest.title, pixel(15.sp, if (claimed) Palette.TextDim else Palette.Text), maxLines = 1, outline = Palette.Ink)
            Spacer(Modifier.height(4.dp))
            StatBar(progress / quest.target.toFloat(), Palette.Lime, Modifier.fillMaxWidth(), height = 20.dp) {
                Label("$progress/${quest.target}", pixel(11.sp), Modifier.align(Alignment.Center), maxLines = 1, outline = Palette.Ink)
            }
        }
        Spacer(Modifier.width(10.dp))
        RewardSlot(claimed, save.canClaim(quest), quest.rewardGold) { onClaim(quest) }
    }
}

/** The right-hand end of a quest or trophy row: the prize, a claim button, or a tick. */
@Composable
private fun RewardSlot(claimed: Boolean, ready: Boolean, gold: Int, onClaim: () -> Unit) {
    Box(Modifier.width(84.dp), Alignment.Center) {
        when {
            claimed -> Sprite("ic_check", Modifier.size(28.dp), tint = Palette.Lime)
            ready -> PixelButton("+$gold", onClaim, Modifier.fillMaxWidth(), color = Palette.Gold, icon = "ic_coin", height = 40.dp, fontSize = 14)
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite("ic_coin", Modifier.size(18.dp))
                Label(" $gold", pixel(15.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
            }
        }
    }
}

/** Lifetime goals. Ones ready to claim come first, finished ones last. */
@Composable
fun TrophiesDialog(save: GameSave, onClaim: (Trophy) -> Unit, onDismiss: () -> Unit) {
    val sorted = GameData.trophies.sortedBy {
        when { save.canClaim(it) -> 0; it.id in save.trophiesClaimed -> 2; else -> 1 }
    }
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel {
            DialogTitle("TROPHIES") { onDismiss() }
            Label(
                "${save.trophiesClaimed.size} / ${GameData.trophies.size} EARNED", pixel(12.sp, Palette.TextDim),
                Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1,
            )
            sorted.forEach { t ->
                val claimed = t.id in save.trophiesClaimed
                val progress = save.trophyProgress(t)
                Inset(Modifier.fillMaxWidth().padding(top = 8.dp), padding = 8.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite(t.art, Modifier.size(28.dp), frame = 1, tint = if (t.art.startsWith("ex_") || t.art == "ic_map" || t.art == "ic_tower") Palette.Title else null)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Label(t.title, pixel(15.sp, if (claimed) Palette.TextDim else Palette.Title), maxLines = 1, outline = Palette.Ink)
                            BodyText(t.description, size = 12)
                            if (!claimed) {
                                Spacer(Modifier.height(3.dp))
                                StatBar(progress / t.target.toFloat(), Palette.Gold, Modifier.fillMaxWidth(), height = 20.dp) {
                                    Label("$progress/${t.target}", pixel(11.sp), Modifier.align(Alignment.Center), maxLines = 1, outline = Palette.Ink)
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        RewardSlot(claimed, save.canClaim(t), t.rewardGold) { onClaim(t) }
                    }
                }
            }
        }
    }
}

/** The daily chest: free gold once a day, more of it the longer the streak. */
@Composable
private fun ChestDialog(save: GameSave, today: Long, onClaim: () -> Unit, onDismiss: () -> Unit) {
    val ready = save.chestReady(today)
    val streak = save.currentStreak(today)
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel(border = if (ready) Palette.Gold else Palette.Ink) {
            DialogTitle("DAILY CHEST") { onDismiss() }
            Sprite("ic_chest", Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).size(84.dp))
            if (ready) {
                Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    Sprite("ic_coin", Modifier.size(26.dp))
                    Label(" +${save.chestGold(today)}", pixel(30.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
                }
            } else {
                Label("OPENED", pixel(24.sp, Palette.TextDim), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
            }
            BodyText(
                if (streak > 0) "Your $streak-day streak adds ${10 * streak.coerceAtMost(10)} gold. Train every day to grow it."
                else "Train today to start a streak. Each day in a row adds 10 gold to the chest.",
                Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center, color = Palette.Text, size = 13,
            )
            Spacer(Modifier.height(12.dp))
            if (ready) {
                PixelButton("OPEN", { onClaim(); onDismiss() }, Modifier.fillMaxWidth(), color = Palette.Gold, height = 54.dp, fontSize = 22)
            } else {
                BodyText("A new chest arrives at midnight.", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 12)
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
