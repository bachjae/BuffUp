package com.buffup.app.ui.screens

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.currentStreak
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Relic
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
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

@Composable
fun HeroScreen(save: GameSave, today: Long, onVoice: (Boolean) -> Unit, onFrontCamera: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Label("HERO", pixel(30.sp, Palette.Lime))
        HeroCard(save)

        SectionTitle("Stats")
        Panel {
            Exercise.entries.forEachIndexed { i, ex ->
                if (i > 0) Spacer(Modifier.height(14.dp))
                val statXp = save.statXp[ex] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sprite(ex.art, Modifier.size(40.dp), frame = 1, tint = ex.color)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(ex.stat, pixel(17.sp), Modifier.weight(1f))
                            Tag("LV ${save.statLevel(ex)}", ex.color)
                        }
                        Spacer(Modifier.height(5.dp))
                        StatBar(Progression.statProgress(statXp), ex.color, Modifier.fillMaxWidth(), height = 10.dp)
                        Spacer(Modifier.height(3.dp))
                        BodyText("${save.totalReps[ex] ?: 0} ${ex.label.lowercase()} · ${save.baseDamage(ex)} damage per rep", size = 12)
                    }
                }
            }
        }

        SectionTitle("Records")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Record("ic_trophy", "${save.battlesWon}", "Battles won", Modifier.weight(1f))
            Record("ic_flame", "${save.bestCombo}x", "Best combo", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Record("ic_flame", "${save.currentStreak(today)} / ${save.bestStreak}", "Streak / best", Modifier.weight(1f))
            Record("ic_star", "${save.stageStars.values.sum()} / ${GameData.stages.size * 3}", "Stars", Modifier.weight(1f))
        }

        SectionTitle("Settings")
        Panel(padding = 0.dp) {
            Toggle(if (save.voiceEnabled) "ic_sound" else "ic_sound_off", "Voice rep counter", "Calls out reps so you never have to look.", save.voiceEnabled, onVoice)
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Line))
            Toggle("ic_camera", "Front camera", "Turn off to use the rear camera with a spotter.", save.frontCamera, onFrontCamera)
        }

        if (save.history.isNotEmpty()) {
            SectionTitle("Recent sessions")
            Panel(padding = 0.dp) {
                save.history.take(8).forEachIndexed { i, s ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Line))
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sprite(s.art, Modifier.size(32.dp), frame = 0)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Label(s.title, pixel(15.sp), maxLines = 1)
                            BodyText(
                                when (today - s.day) { 0L -> "Today"; 1L -> "Yesterday"; else -> "${today - s.day} days ago" } +
                                    " · ${s.reps} reps",
                                size = 12,
                            )
                        }
                        if (s.title != "Training") Tag(if (s.won) "WON" else "LOST", if (s.won) Palette.Lime else Palette.Red)
                        Label("  +${s.xp} XP", pixel(14.sp, Palette.Cyan))
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun Record(icon: String, value: String, label: String, modifier: Modifier) {
    Panel(modifier, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Label(value, pixel(20.sp))
                BodyText(label, size = 12)
            }
        }
    }
}

@Composable
private fun Toggle(icon: String, title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!on) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(icon, Modifier.size(26.dp), tint = if (on) Palette.Lime else Palette.TextDim)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Label(title, pixel(16.sp))
            BodyText(text, size = 12)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(width = 52.dp, height = 28.dp).background(Palette.Ink).border(2.dp, if (on) Palette.Lime else Palette.Line).padding(4.dp)) {
            Box(Modifier.align(if (on) Alignment.CenterEnd else Alignment.CenterStart).size(20.dp).background(if (on) Palette.Lime else Palette.TextDim))
        }
    }
}

@Composable
fun ShopScreen(save: GameSave, onBuy: (Relic) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("RELIC SHOP", pixel(30.sp, Palette.Lime), Modifier.weight(1f))
            Counter("ic_coin", "${save.gold}", color = Palette.Gold)
        }
        BodyText("Relics are permanent. Earn gold by winning battles and finishing daily quests.")
        GameData.relics.forEach { relic ->
            val owned = relic.id in save.relics
            Panel(border = if (owned) Palette.Lime else Palette.Line, padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(60.dp).background(Palette.Ink).border(2.dp, Palette.Line), Alignment.Center) {
                        Sprite(relic.art, Modifier.size(52.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Label(relic.name, pixel(17.sp))
                        BodyText(relic.description, size = 13)
                    }
                    Spacer(Modifier.width(10.dp))
                    if (owned) {
                        Tag("OWNED", Palette.Lime)
                    } else {
                        PixelButton(
                            "${relic.price}", { onBuy(relic) }, Modifier.width(104.dp),
                            color = Palette.Gold, enabled = save.gold >= relic.price,
                            icon = "ic_coin", height = 44.dp, fontSize = 17,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
