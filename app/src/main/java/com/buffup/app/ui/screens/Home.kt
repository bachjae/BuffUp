package com.buffup.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.buffup.app.game.Daily
import com.buffup.app.game.Daily.currentStreak
import com.buffup.app.game.Daily.goalMet
import com.buffup.app.game.Daily.goalProgress
import com.buffup.app.game.Daily.lootReady
import com.buffup.app.game.Daily.raidDone
import com.buffup.app.game.Daily.raidDown
import com.buffup.app.game.Daily.raidDrop
import com.buffup.app.game.Daily.raidGold
import com.buffup.app.game.Daily.raidHp
import com.buffup.app.game.Daily.raidReady
import com.buffup.app.game.Daily.setsOn
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Difficulty.targetReps
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.Slot
import com.buffup.app.game.Loot
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.canClaim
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
import com.buffup.app.ui.components.IconButton
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.iconTile
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.SectionTitle
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Sunburst
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.body
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel
import kotlin.math.ceil

/**
 * The hub. The hero faces the next monster at the top; under it, today's goal comes first, since
 * hitting it is what keeps the streak, opens the loot and hurts the weekly raid boss.
 */
@Composable
fun HomeScreen(
    save: GameSave,
    today: Long,
    actions: GameActions,
    onStage: (Stage) -> Unit,
    onTrain: (Exercise) -> Unit,
    onGauntlet: () -> Unit,
    onLog: () -> Unit = {},
) {
    val stage = save.nextStage()
    val quests = Progression.dailyQuests(today, save)
    val daily = GameData.dailyBoss(today, stage.id)
    var showQuests by remember { mutableStateOf(false) }
    var showTraining by remember { mutableStateOf(false) }
    var showTrophies by remember { mutableStateOf(false) }
    var showLocked by remember { mutableStateOf(false) }
    var loot by remember { mutableStateOf<Loot?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Scene(GameData.zone(stage.zone).art, Modifier.fillMaxWidth().height(330.dp)) { ground ->
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LevelChip(save, Modifier.weight(1f))
                Counter("ic_flame", "${save.currentStreak(today)}")
                Counter("ic_coin", "${save.gold}", color = Palette.Gold)
            }

            // Two shortcuts under the HUD, badged only when there is a reward to collect. The
            // other fights sit under "Next fight", so the scene stays clear.
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 8.dp, end = 8.dp, top = 60.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                val slot = Modifier.width(72.dp)
                Bubble("ic_check", "Quests", slot, alert = quests.any { save.canClaim(it) }) { showQuests = true }
                Bubble("ic_trophy", "Trophies", slot, alert = GameData.trophies.any { save.canClaim(it) }) { showTrophies = true }
            }

            Box(Modifier.align(BiasAlignment(-0.5f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 76.dp, height = 14.dp).offset(y = 5.dp))
                HeroActor(save.look, Modifier.size(126.dp))
            }
            val big = if (stage.isBoss) 132.dp else 112.dp
            Column(
                Modifier.align(BiasAlignment(0.55f, 1f)).padding(bottom = ground)
                    .clickable(role = Role.Button, onClickLabel = "Fight ${stage.mob.name}") { onStage(stage) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TypeBadge(stage.mob.type)
                Spacer(Modifier.height(big * 0.3f))
                Box(contentAlignment = Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = big * 0.62f, height = 14.dp).offset(y = 5.dp))
                    MonsterActor(stage.mob.art, Modifier.size(big), flying = stage.mob.type == MonsterType.FLYING)
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (save.freezeNotice > 0) FreezeNotice(save, actions.dismissFreezeNotice)
            TodayCard(save, today, onFight = { onStage(stage) }, onLog = onLog, onLoot = { loot = actions.claimLoot() })
            if (!save.calibrated) CalibrateCard(actions.fitnessTest)
            SectionTitle("Next fight", color = Palette.Red)
            StageCard(save, stage, onStage)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val dailyDone = save.dailyBossDone(today)
                PixelButton(
                    "DAILY", { onStage(daily) }, Modifier.weight(1f),
                    color = if (dailyDone) Palette.PanelHi else Palette.Red, icon = if (dailyDone) "ic_check" else "ic_skull", height = 44.dp, fontSize = 14,
                )
                PixelButton(
                    "GAUNTLET", { if (save.gauntletUnlocked()) onGauntlet() else showLocked = true }, Modifier.weight(1f),
                    color = Palette.PanelHi, icon = if (save.gauntletUnlocked()) "ic_tower" else "ic_lock", height = 44.dp, fontSize = 14,
                )
                PixelButton("TRAIN", { showTraining = true }, Modifier.weight(0.8f), color = Palette.PanelHi, icon = "ic_target", height = 44.dp, fontSize = 14)
            }
            SectionTitle("Weekly raid", color = Palette.Purple)
            RaidCard(save, today, actions.claimRaid)
            // The week's chart lives on the Hero tab; Home keeps to what to do today.
            Spacer(Modifier.height(4.dp))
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
    loot?.let { LootDialog(it) { loot = null } }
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

/** Sets as people say them: "3", or "2.5" when a plank or a run counted for part of one. */
fun setsText(sets: Float): String = if (sets % 1f == 0f) "${sets.toInt()}" else "%.1f".format(sets)

/** Today's goal as a ring, with what it takes to keep the streak and the one thing to do next. */
@Composable
fun TodayCard(save: GameSave, today: Long, onFight: () -> Unit, onLog: () -> Unit, onLoot: () -> Unit) {
    val done = save.setsOn(today)
    val goal = save.goalSets
    val left = ceil(goal - done).toInt().coerceAtLeast(0)
    val streak = save.currentStreak(today)
    val (headline, sub) = when {
        save.lootReady(today) -> "GOAL HIT" to "Your loot is ready to open."
        save.goalMet(today) -> "DONE FOR TODAY" to
            if (streak > 1) "$streak days in a row. Extra sets still hit the raid boss." else "Streak started. Come back tomorrow to grow it."
        streak > 0 -> "$left ${if (left == 1) "SET" else "SETS"} TO KEEP IT" to "Your $streak-day streak ends at midnight. A fight or a logged workout both count."
        else -> "$left ${if (left == 1) "SET" else "SETS"} TO GO" to "Hit today's goal to start a streak and open the daily loot."
    }
    Panel(Modifier.fillMaxWidth(), border = if (save.lootReady(today)) Palette.Gold else Palette.Ink) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoalRing(save.goalProgress(today), Modifier.size(88.dp)) {
                // Whole sets in the ring: the ring's fill shows part of a set, and past the goal it reads full.
                Label("${minOf(done.toInt(), goal)}/$goal", pixel(22.sp), maxLines = 1)
                Label("SETS", body(10.sp, Palette.TextDim, bold = true), maxLines = 1)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Label("TODAY", body(11.sp, Palette.TextDim, bold = true).copy(letterSpacing = 1.2.sp), maxLines = 1)
                Label(headline, pixel(22.sp, if (save.goalMet(today)) Palette.Lime else Palette.Title), maxLines = 1)
                BodyText(sub, size = 13)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (save.lootReady(today)) {
            PixelButton("OPEN TODAY'S LOOT", onLoot, Modifier.fillMaxWidth(), color = Palette.Gold, icon = "ic_chest", height = 50.dp, fontSize = 18)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("FIGHT", onFight, Modifier.weight(1f), icon = "ic_play", height = 48.dp, fontSize = 17)
                PixelButton(if (save.draftLog != null) "RESUME LOG" else "LOG WORKOUT", onLog, Modifier.weight(1.3f), color = if (save.draftLog != null) Palette.Lime else Palette.PanelHi, icon = "ic_dumbbell", height = 48.dp, fontSize = 17)
            }
        }
    }
}

/** A progress ring with its value in the middle. */
@Composable
fun GoalRing(progress: Float, modifier: Modifier = Modifier, color: Color = Palette.Lime, content: @Composable ColumnScope.() -> Unit) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "ring")
    Box(
        modifier.drawBehind {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(Palette.Line, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            if (shown > 0f) drawArc(color, -90f, 360f * shown, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        },
        Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

/** Shown once after a freeze covered a missed day, so the streak surviving is no mystery. */
@Composable
private fun FreezeNotice(save: GameSave, onDismiss: () -> Unit) {
    val days = save.freezeNotice
    Panel(Modifier.fillMaxWidth(), border = Palette.Cyan, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_freeze", Modifier.size(36.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Label("STREAK SAVED", pixel(17.sp, Palette.Cyan), maxLines = 1)
                BodyText(
                    "A freeze covered ${if (days == 1) "the day" else "$days days"} you missed. " +
                        "${save.freezes} left. You earn one every ${Daily.FREEZE_EVERY} days in a row.",
                    size = 12,
                )
            }
            IconButton("ic_close", "Dismiss", onDismiss, Modifier.size(36.dp))
        }
    }
}

/** This week's raid boss: every set anyone logs or fights this week chips at its health. */
@Composable
fun RaidCard(save: GameSave, today: Long, onClaim: () -> Unit) {
    val boss = Daily.raidBoss(today)
    val hp = save.raidHp()
    val left = (hp - save.raidDone(today)).coerceAtLeast(0f)
    val daysLeft = 7 - Math.floorMod(today + 3, 7L).toInt()
    Panel(Modifier.fillMaxWidth(), border = if (save.raidReady(today)) Palette.Gold else Palette.Ink, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(70.dp).iconTile(Palette.Purple), Alignment.Center) {
                MonsterActor(boss.art, Modifier.size(58.dp), dead = save.raidDown(today))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(boss.name, pixel(19.sp), Modifier.weight(1f), maxLines = 1)
                    Label(if (save.raidDown(today)) "DEFEATED" else "${daysLeft}D LEFT", body(11.sp, Palette.TextDim, bold = true), maxLines = 1)
                }
                Spacer(Modifier.height(6.dp))
                StatBar(left / hp, Palette.Red, Modifier.fillMaxWidth(), height = 18.dp) {
                    Label("${setsText(left)} / ${setsText(hp)} HP", body(11.sp, Palette.Text, bold = true), maxLines = 1)
                }
                Spacer(Modifier.height(6.dp))
                BodyText(
                    when {
                        save.raidReady(today) -> "Down! Claim ${save.raidGold()} gold${save.raidDrop()?.let { " and ${it.name}" } ?: ""}."
                        save.raidDown(today) -> "Beaten. A new boss arrives Monday."
                        else -> "Each set you do this week deals 1 damage. Hit your goal ${Daily.RAID_GOAL_DAYS} days to bring it down."
                    },
                    size = 12,
                )
            }
        }
        if (save.raidReady(today)) {
            Spacer(Modifier.height(10.dp))
            PixelButton("CLAIM +${save.raidGold()}", onClaim, Modifier.fillMaxWidth(), color = Palette.Gold, icon = "ic_coin", height = 46.dp, fontSize = 17)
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

/** The current week at a glance: which days hit the goal, and how many sets so far. */
@Composable
fun WeekStrip(save: GameSave, today: Long, modifier: Modifier = Modifier) {
    val monday = weekStart(today)
    val sets = (0 until 7).sumOf { save.setsOn(monday + it).toDouble() }.toFloat()
    Row(
        modifier.fillMaxWidth().pixelBox(Palette.Panel).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            DAY_LETTERS.forEachIndexed { i, letter ->
                val day = monday + i
                val met = save.goalMet(day)
                val some = !met && save.setsOn(day) > 0f
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(28.dp).drawBehind {
                            when {
                                met -> drawCircle(Palette.Lime)
                                some -> drawCircle(Palette.Lime.copy(alpha = 0.25f))
                                else -> drawCircle(if (day > today) Palette.Inset else Palette.PanelHi)
                            }
                            if (day == today) drawCircle(Palette.Text, style = Stroke(2.dp.toPx()), radius = size.minDimension / 2 - 1.dp.toPx())
                        },
                        Alignment.Center,
                    ) {
                        if (met) Sprite("ic_check", Modifier.size(16.dp), tint = Palette.Ink)
                    }
                    Label(letter, body(10.sp, if (day == today) Palette.Text else Palette.TextDim, bold = true), Modifier.padding(top = 3.dp), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Label("${setsText(sets)}", pixel(22.sp), maxLines = 1)
            Label("SETS", body(10.sp, Palette.TextDim, bold = true), maxLines = 1)
        }
    }
}

@Composable
private fun StageCard(save: GameSave, stage: Stage, onStage: (Stage) -> Unit) {
    val m = stage.mob
    Panel(Modifier.fillMaxWidth().clickable(role = Role.Button) { onStage(stage) }, border = if (stage.isBoss) Palette.Red else Palette.Ink, padding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(68.dp).iconTile(if (stage.isBoss) Palette.Red else Palette.Orange), Alignment.Center) {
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
        Box(Modifier.size(42.dp).iconTile(quest.exercise?.color ?: Palette.PanelHi, px = 2.dp), Alignment.Center) {
            Sprite(quest.art, Modifier.size(34.dp), frame = 1)
        }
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

/** What today's loot box held, revealed with a little ceremony. */
@Composable
fun LootDialog(loot: Loot, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel(border = Palette.Gold) {
            DialogTitle(if (loot.jackpot) "JACKPOT!" else "DAILY LOOT") { onDismiss() }
            Box(Modifier.fillMaxWidth().height(150.dp), Alignment.Center) {
                Sunburst(Palette.Gold, Modifier.matchParentSize())
                Sprite("ic_chest", Modifier.size(96.dp))
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LootRow("ic_coin", "+${loot.gold} gold", Palette.Gold)
                LootRow("ic_star", "+${loot.xp} XP", Palette.Cyan)
                if (loot.freeze) LootRow("ic_freeze", "+1 streak freeze", Palette.Cyan)
                loot.item?.let { LootRow(if (it.slot == Slot.WEAPON) "ic_sword" else "ic_hero", "New gear: ${it.name}", Palette.Purple) }
            }
            Spacer(Modifier.height(14.dp))
            PixelButton("NICE", onDismiss, Modifier.fillMaxWidth(), color = Palette.Gold, height = 50.dp, fontSize = 20)
            BodyText("Hit tomorrow's goal for another.", Modifier.fillMaxWidth().padding(top = 8.dp), align = TextAlign.Center, size = 12)
        }
    }
}

@Composable
private fun LootRow(icon: String, text: String, color: Color) {
    Row(Modifier.fillMaxWidth().pixelBox(Palette.Inset, bevel = false).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Sprite(icon, Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Label(text, pixel(18.sp, color), maxLines = 1)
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
