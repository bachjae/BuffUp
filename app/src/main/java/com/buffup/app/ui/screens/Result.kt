package com.buffup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.Progression
import com.buffup.app.game.RewardSummary
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Stars
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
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
    val stage = result.stageId?.let(GameData::stage)
    val training = stage == null
    val won = result.won
    val accent = if (won) Palette.Lime else Palette.Red
    val totalReps = result.reps.values.sum()

    Column(
        Modifier.fillMaxSize().background(Palette.Bg).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Label(
                when {
                    training -> "TRAINING DONE"
                    won -> "VICTORY!"
                    else -> "DEFEATED"
                },
                pixel(44.sp, accent),
            )
            if (!training && won) Stars(summary.stars, size = 44.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite("hero", Modifier.size(112.dp), frame = if (won) 1 else 0)
                if (stage != null) {
                    Label(if (won) "  beat  " else "  vs  ", pixel(16.sp, Palette.TextDim))
                    Sprite(stage.monster.art, Modifier.size(96.dp).alpha(if (won) 0.35f else 1f), frame = 0)
                }
            }
            if (!won) BodyText("${stage?.monster?.name} wins this round. You keep the XP from every rep, so you come back stronger.", align = TextAlign.Center)

            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Reward("ic_bolt", "+${summary.xpGained}", "XP", Palette.Cyan)
                    Reward("ic_coin", "+${summary.goldGained}", if (summary.firstClear) "GOLD x2" else "GOLD", Palette.Gold)
                    Reward("ic_flame", "${result.bestCombo}x", "BEST COMBO", Palette.Orange)
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag("LV ${summary.levelAfter}", Palette.Lime)
                    Spacer(Modifier.width(8.dp))
                    StatBar(Progression.levelProgress(save.xp), Palette.Cyan, Modifier.weight(1f))
                }
                if (summary.levelAfter > summary.levelBefore) {
                    Spacer(Modifier.height(8.dp))
                    Label("LEVEL UP!  Max HP +${15 * (summary.levelAfter - summary.levelBefore)}", pixel(18.sp, Palette.Lime))
                }
            }

            Panel(Modifier.fillMaxWidth()) {
                Label("$totalReps REPS" + if (result.perfects > 0) "  ·  ${result.perfects} PERFECT" else "", pixel(18.sp))
                Exercise.entries.filter { (result.reps[it] ?: 0) > 0 }.forEach { ex ->
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite(ex.art, Modifier.size(28.dp), frame = 1, tint = ex.color)
                        Label("  ${result.reps[ex]} ${ex.label.lowercase()}", pixel(15.sp), Modifier.weight(1f))
                        summary.statLevelUps.firstOrNull { it.first == ex }?.let { Tag("${ex.stat.uppercase()} LV ${it.second}", ex.color) }
                    }
                }
                if (totalReps == 0) BodyText("No reps counted. Check that your whole body is in frame.")
            }

            if (summary.streakExtended) {
                Panel(Modifier.fillMaxWidth(), border = Palette.Orange) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite("ic_flame", Modifier.size(32.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Label("${summary.streak} DAY STREAK", pixel(18.sp, Palette.Orange))
                            BodyText(if (summary.streak == 1) "Come back tomorrow to keep it going." else "You showed up again. Keep it burning.", size = 13)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            training -> PixelButton("TRAIN AGAIN", onRetry, Modifier.fillMaxWidth(), height = 56.dp)
            won && nextStage != null -> PixelButton("NEXT: ${nextStage.monster.name.uppercase()}", onNext, Modifier.fillMaxWidth(), icon = "ic_sword", height = 56.dp)
            !won -> PixelButton("TRY AGAIN", onRetry, Modifier.fillMaxWidth(), icon = "ic_sword", height = 56.dp)
        }
        Spacer(Modifier.height(10.dp))
        PixelButton("HOME", onHome, Modifier.fillMaxWidth(), color = Palette.PanelHi, textColor = Palette.Text, icon = "ic_home")
    }
}

@Composable
private fun Reward(icon: String, value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Sprite(icon, Modifier.size(28.dp))
        Label(value, pixel(22.sp, color))
        Label(label, pixel(11.sp, Palette.TextDim))
    }
}
