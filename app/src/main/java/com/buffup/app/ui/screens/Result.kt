package com.buffup.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.RewardSummary
import com.buffup.app.game.Slot
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.HeroSprite
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.Mood
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Stars
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Sunburst
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

@Composable
fun ResultScreen(
    summary: RewardSummary,
    save: GameSave,
    nextStage: Stage?,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onHome: () -> Unit,
) {
    val result = summary.result
    val stage = result.stage
    val training = stage == null
    val gauntlet = stage?.isGauntlet == true
    val won = result.won
    // A gauntlet always ends with the hero down, but a run is something to be proud of.
    val happy = won || gauntlet
    val totalReps = result.reps.values.sum()
    val zone = GameData.zone(stage?.zone ?: 1)
    // The monster that was standing at the end: the one that won, or the last one beaten.
    val foe = stage?.waves?.getOrNull(result.kills.coerceAtMost(stage.waves.lastIndex))?.mob

    Column(Modifier.fillMaxSize()) {
        // ---- The outcome, staged in the zone it happened in ----
        Scene(zone.art, Modifier.fillMaxWidth().height(250.dp), dim = if (happy) 0f else 0.45f) { ground ->
            if (happy) Sunburst(Color.White.copy(alpha = 0.16f), Modifier.matchParentSize())
            Column(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 8.dp, start = 12.dp, end = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Label(
                    when { training -> "TRAINING DONE"; gauntlet -> "RUN OVER"; won -> "VICTORY!"; else -> "DEFEATED" },
                    pixel(40.sp, if (happy) Palette.Gold else Palette.Red), maxLines = 1, outline = Palette.Ink,
                )
                when {
                    gauntlet -> Label(
                        "${result.kills} MONSTERS DOWN" + if (summary.newRecord) "  ·  NEW BEST!" else "  ·  BEST ${save.bestGauntlet}",
                        pixel(16.sp, if (summary.newRecord) Palette.Lime else Palette.Text), maxLines = 1, outline = Palette.Ink,
                    )
                    !training && won && stage?.isStory == true -> Stars(summary.stars, size = 34.dp)
                    !training && !won -> Label(
                        "${result.kills} OF ${result.waves} MONSTERS DOWN", pixel(15.sp), maxLines = 1, outline = Palette.Ink,
                    )
                }
            }
            Box(Modifier.align(BiasAlignment(if (training) 0f else -0.55f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 68.dp, height = 12.dp).offset(y = 3.dp))
                HeroActor(save.look, Modifier.size(108.dp), mood = if (won) Mood.CHEER else Mood.DOWN)
            }
            if (foe != null) {
                Box(Modifier.align(BiasAlignment(0.6f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = 64.dp, height = 12.dp).offset(y = 3.dp))
                    MonsterActor(foe.art, Modifier.size(96.dp), flying = foe.type == MonsterType.FLYING, dead = won)
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!happy && foe != null) {
                BodyText(
                    "${foe.name} wins this round. You keep the XP from every rep, and the next attempt is eased off a little. " +
                        "Tip: it is weak to ${foe.weakness.label.lowercase()}.",
                    Modifier.fillMaxWidth(), color = Palette.Text, align = TextAlign.Center,
                )
            }

            summary.newItems.forEach { item ->
                Panel(Modifier.fillMaxWidth(), border = Palette.Gold, padding = 8.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(72.dp).pixelBox(Palette.Purple, bevel = false).padding(3.dp).clipToBounds(), Alignment.Center) {
                            Sunburst(Color.White.copy(alpha = 0.25f), Modifier.matchParentSize())
                            val preview = when (item.slot) {
                                Slot.OUTFIT -> save.look.copy(outfit = item.index)
                                Slot.ACCESSORY -> save.look.copy(accessory = item.index)
                                Slot.WEAPON -> save.look.copy(weapon = item.index)
                            }
                            HeroSprite(preview, Modifier.size(60.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Label("NEW ${item.slot.label.uppercase()}!", pixel(13.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
                            Label(item.name, pixel(20.sp), maxLines = 1, outline = Palette.Ink)
                            BodyText(item.perk ?: "Put it on in Hero → Customize.", size = 12)
                        }
                    }
                }
            }

            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Reward("ic_bolt", "+${summary.xpGained}", "XP", Palette.Cyan)
                    Reward("ic_coin", "+${summary.goldGained}", if (summary.firstClear && stage?.isStory == true) "GOLD x2" else "GOLD", Palette.Gold)
                    Reward("ic_flame", "${result.bestCombo}x", "BEST COMBO", Palette.Orange)
                    Reward("ic_clock", clock(result.durationMs), "TIME", Palette.Text)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag("LV ${summary.levelAfter}", Palette.Cyan)
                    Spacer(Modifier.width(8.dp))
                    StatBar(Progression.levelProgress(save.xp), Palette.Cyan, Modifier.weight(1f))
                }
                if (summary.levelAfter > summary.levelBefore) {
                    Spacer(Modifier.height(8.dp))
                    Label(
                        "LEVEL UP!  Max HP +${Progression.HP_PER_LEVEL * (summary.levelAfter - summary.levelBefore)}",
                        pixel(18.sp, Palette.Lime), maxLines = 1, outline = Palette.Ink,
                    )
                }
            }

            Panel(Modifier.fillMaxWidth()) {
                Label(
                    listOfNotNull(
                        "$totalReps REPS",
                        "${result.perfects} PERFECT".takeIf { result.perfects > 0 },
                        "${result.powerStrikes} POWER".takeIf { result.powerStrikes > 0 },
                    ).joinToString("  ·  "),
                    pixel(17.sp), maxLines = 1, outline = Palette.Ink,
                )
                Exercise.entries.filter { (result.reps[it] ?: 0) > 0 }.forEach { ex ->
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite(ex.art, Modifier.size(28.dp), frame = 1, tint = ex.color)
                        Label("  ${result.reps[ex]} ${ex.label.lowercase()}", pixel(15.sp), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
                        summary.statLevelUps.firstOrNull { it.first == ex }?.let { Tag("${ex.stat.uppercase()} LV ${it.second}", ex.color) }
                    }
                }
                if (totalReps == 0) BodyText("No reps counted. Check that your whole body is in frame.")
                if (training && totalReps > 0) BodyText("Practice pays a fraction of battle XP. Fight monsters to grow your stats.", Modifier.padding(top = 6.dp), size = 12)
            }

            if (summary.ratingAfter != summary.ratingBefore) {
                val up = summary.ratingAfter > summary.ratingBefore
                Notice(
                    if (up) "ic_up" else "ic_down",
                    if (up) "CHALLENGE UP" else "CHALLENGE EASED",
                    if (up) "That looked comfortable. The next monsters are a little tougher."
                    else "The next monsters are a little weaker, to match how that went.",
                    if (up) Palette.Lime else Palette.Cyan,
                )
            }

            summary.newTrophies.forEach { trophy ->
                Notice("ic_trophy", "TROPHY: ${trophy.title.uppercase()}", "${trophy.description}. Claim ${trophy.rewardGold} gold from Trophies on the home screen.", Palette.Gold)
            }

            if (summary.streakExtended) {
                Notice(
                    "ic_flame", "${summary.streak} DAY STREAK",
                    if (summary.streak == 1) "Come back tomorrow to keep it going." else "You showed up again. Tomorrow's chest just got richer.",
                    Palette.Orange,
                )
            }
        }

        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 12.dp, vertical = 8.dp)) {
            when {
                training -> PixelButton("TRAIN AGAIN", onRetry, Modifier.fillMaxWidth(), height = 54.dp)
                gauntlet -> PixelButton("RUN AGAIN", onRetry, Modifier.fillMaxWidth(), color = Palette.Purple, icon = "ic_sword", height = 54.dp)
                won && nextStage != null -> PixelButton("NEXT: ${nextStage.mob.name.uppercase()}", onNext, Modifier.fillMaxWidth(), icon = "ic_sword", height = 54.dp)
                !won -> PixelButton("TRY AGAIN", onRetry, Modifier.fillMaxWidth(), icon = "ic_sword", height = 54.dp)
            }
            Spacer(Modifier.height(8.dp))
            PixelButton("HOME", onHome, Modifier.fillMaxWidth(), color = Palette.PanelHi, icon = "ic_home", height = 46.dp)
        }
    }
}

private fun clock(ms: Long): String = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

/** A one-line piece of news with an icon: a streak, a trophy, a change in difficulty. */
@Composable
private fun Notice(icon: String, title: String, text: String, color: Color) {
    Panel(Modifier.fillMaxWidth(), border = color, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Label(title, pixel(17.sp, color), maxLines = 1, outline = Palette.Ink)
                BodyText(text, size = 13)
            }
        }
    }
}

@Composable
private fun Reward(icon: String, value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Sprite(icon, Modifier.size(26.dp))
        Label(value, pixel(20.sp, color), maxLines = 1, outline = Palette.Ink)
        Label(label, pixel(11.sp, Palette.TextDim), maxLines = 1)
    }
}
