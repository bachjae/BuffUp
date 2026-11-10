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
import com.buffup.app.game.HeroLook
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.RewardSummary
import com.buffup.app.game.Slot
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.Mood
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroSprite
import com.buffup.app.ui.components.Label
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
    val won = result.won
    val totalReps = result.reps.values.sum()
    val zone = GameData.zones[(stage?.zone ?: 1) - 1]

    Column(Modifier.fillMaxSize()) {
        // ---- The outcome, staged in the zone it happened in ----
        Scene(zone.art, Modifier.fillMaxWidth().height(300.dp), dim = if (won) 0f else 0.45f) { ground ->
            if (won) Sunburst(Color.White.copy(alpha = 0.16f), Modifier.matchParentSize())
            Column(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Label(
                    when { training -> "TRAINING DONE"; won -> "VICTORY!"; else -> "DEFEATED" },
                    pixel(44.sp, if (won) Palette.Gold else Palette.Red), outline = Palette.Ink,
                )
                if (!training && won && !stage!!.isDaily) Stars(summary.stars, size = 40.dp)
            }
            Box(Modifier.align(BiasAlignment(if (training) 0f else -0.55f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 76.dp, height = 12.dp).offset(y = 3.dp))
                HeroActor(save.look, Modifier.size(128.dp), mood = if (won) Mood.CHEER else Mood.DOWN)
            }
            if (stage != null) {
                Box(Modifier.align(BiasAlignment(0.6f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                    GroundShadow(Modifier.size(width = 70.dp, height = 12.dp).offset(y = 3.dp))
                    MonsterActor(stage.monster.art, Modifier.size(108.dp), flying = stage.monster.type == MonsterType.FLYING, dead = won)
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!won) {
                BodyText(
                    "${stage?.monster?.name} wins this round. You keep the XP from every rep, so you come back stronger. " +
                        "Tip: it is weak to ${stage?.monster?.weakness?.label?.lowercase()}.",
                    Modifier.fillMaxWidth(), color = Palette.Text, align = TextAlign.Center,
                )
            }

            summary.newItems.forEach { item ->
                Panel(Modifier.fillMaxWidth(), border = Palette.Gold, padding = 8.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(76.dp).pixelBox(Palette.Purple, bevel = false).padding(3.dp).clipToBounds(), Alignment.Center) {
                            Sunburst(Color.White.copy(alpha = 0.25f), Modifier.matchParentSize())
                            val preview = when (item.slot) {
                                Slot.OUTFIT -> save.look.copy(outfit = item.index)
                                Slot.ACCESSORY -> save.look.copy(accessory = item.index)
                                Slot.WEAPON -> save.look.copy(weapon = item.index)
                            }
                            HeroSprite(preview, Modifier.size(64.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Label("NEW ${item.slot.label.uppercase()}!", pixel(13.sp, Palette.Gold), outline = Palette.Ink)
                            Label(item.name, pixel(20.sp), outline = Palette.Ink)
                            BodyText(item.perk ?: "Put it on in Hero → Customize.", size = 12)
                        }
                    }
                }
            }

            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Reward("ic_bolt", "+${summary.xpGained}", "XP", Palette.Cyan)
                    Reward("ic_coin", "+${summary.goldGained}", if (summary.firstClear && stage?.isDaily == false) "GOLD x2" else "GOLD", Palette.Gold)
                    Reward("ic_flame", "${result.bestCombo}x", "BEST COMBO", Palette.Orange)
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
                        "LEVEL UP!  Max HP +${15 * (summary.levelAfter - summary.levelBefore)}",
                        pixel(18.sp, Palette.Lime), outline = Palette.Ink,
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
                    pixel(17.sp), outline = Palette.Ink,
                )
                Exercise.entries.filter { (result.reps[it] ?: 0) > 0 }.forEach { ex ->
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite(ex.art, Modifier.size(28.dp), frame = 1, tint = ex.color)
                        Label("  ${result.reps[ex]} ${ex.label.lowercase()}", pixel(15.sp), Modifier.weight(1f), outline = Palette.Ink)
                        summary.statLevelUps.firstOrNull { it.first == ex }?.let { Tag("${ex.stat.uppercase()} LV ${it.second}", ex.color) }
                    }
                }
                if (totalReps == 0) BodyText("No reps counted. Check that your whole body is in frame.")
            }

            if (summary.streakExtended) {
                Panel(Modifier.fillMaxWidth(), border = Palette.Orange, padding = 10.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite("ic_flame", Modifier.size(32.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Label("${summary.streak} DAY STREAK", pixel(18.sp, Palette.Orange), outline = Palette.Ink)
                            BodyText(if (summary.streak == 1) "Come back tomorrow to keep it going." else "You showed up again. Keep it burning.", size = 13)
                        }
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 12.dp, vertical = 8.dp)) {
            when {
                training -> PixelButton("TRAIN AGAIN", onRetry, Modifier.fillMaxWidth(), height = 54.dp)
                won && nextStage != null -> PixelButton("NEXT: ${nextStage.monster.name.uppercase()}", onNext, Modifier.fillMaxWidth(), icon = "ic_sword", height = 54.dp)
                !won -> PixelButton("TRY AGAIN", onRetry, Modifier.fillMaxWidth(), icon = "ic_sword", height = 54.dp)
            }
            Spacer(Modifier.height(8.dp))
            PixelButton("HOME", onHome, Modifier.fillMaxWidth(), color = Palette.PanelHi, icon = "ic_home", height = 46.dp)
        }
    }
}

@Composable
private fun Reward(icon: String, value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Sprite(icon, Modifier.size(28.dp))
        Label(value, pixel(22.sp, color), outline = Palette.Ink)
        Label(label, pixel(11.sp, Palette.TextDim))
    }
}
