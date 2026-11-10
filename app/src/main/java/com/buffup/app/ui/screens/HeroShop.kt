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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Cosmetic
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.currentStreak
import com.buffup.app.game.Progression.level
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Relic
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Counter
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroSprite
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.SectionTitle
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

@Composable
fun HeroScreen(
    save: GameSave,
    today: Long,
    onVoice: (Boolean) -> Unit,
    onFrontCamera: (Boolean) -> Unit,
    onLook: (HeroLook) -> Unit,
    onWear: (Cosmetic) -> Unit,
    onBuyCosmetic: (Cosmetic) -> Unit,
) {
    var wardrobe by rememberSaveable { mutableStateOf(false) }
    var credits by rememberSaveable { mutableStateOf(false) }
    if (credits) CreditsDialog { credits = false }
    if (wardrobe) {
        WardrobeScreen(save, onLook, onWear, onBuyCosmetic, onBack = { wardrobe = false })
        return
    }
    Column(Modifier.fillMaxSize()) {
        Scene("scene_town", Modifier.fillMaxWidth().height(270.dp)) { ground ->
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LevelChip(save, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Counter("ic_heart", "${save.maxHp()}")
            }
            Box(Modifier.align(BiasAlignment(-0.5f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 84.dp, height = 14.dp).offset(y = 4.dp))
                HeroActor(save.look, Modifier.size(144.dp))
            }
            Column(Modifier.align(BiasAlignment(0.85f, 0.2f)).width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Label(save.heroName, pixel(24.sp), maxLines = 1, outline = Palette.Ink)
                Spacer(Modifier.height(6.dp))
                PixelButton("CUSTOMIZE", { wardrobe = true }, Modifier.fillMaxWidth(), color = Palette.Purple, height = 44.dp, fontSize = 16)
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle("Stats")
            Panel(Modifier.fillMaxWidth()) {
                Exercise.entries.forEachIndexed { i, ex ->
                    if (i > 0) Spacer(Modifier.height(12.dp))
                    val statXp = save.statXp[ex] ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).pixelBox(Palette.Inset, bevel = false, px = 2.dp), Alignment.Center) {
                            Sprite(ex.art, Modifier.size(38.dp), frame = 1, tint = ex.color)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Label(ex.stat, pixel(17.sp), Modifier.weight(1f), outline = Palette.Ink)
                                Tag("LV ${save.statLevel(ex)}", ex.color)
                            }
                            Spacer(Modifier.height(4.dp))
                            StatBar(Progression.statProgress(statXp), ex.color, Modifier.fillMaxWidth(), height = 12.dp)
                            BodyText("${save.totalReps[ex] ?: 0} ${ex.label.lowercase()} · ${save.baseDamage(ex)} damage per rep", Modifier.padding(top = 2.dp), size = 12)
                        }
                    }
                }
            }

            SectionTitle("Records")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Record("ic_trophy", "${save.battlesWon}", "Battles won", Modifier.weight(1f))
                Record("ic_flame", "${save.bestCombo}x", "Best combo", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Record("ic_flame", "${save.currentStreak(today)} / ${save.bestStreak}", "Streak / best", Modifier.weight(1f))
                Record("ic_star", "${save.stageStars.values.sum()} / ${GameData.stages.size * 3}", "Stars", Modifier.weight(1f))
            }

            SectionTitle("Settings")
            Panel(Modifier.fillMaxWidth(), padding = 4.dp) {
                Toggle(if (save.voiceEnabled) "ic_sound" else "ic_sound_off", "Voice coach", "Calls out reps and warnings so you never have to look.", save.voiceEnabled, onVoice)
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.dp).background(Palette.PanelLo))
                Toggle("ic_camera", "Front camera", "Turn off to use the rear camera with a spotter.", save.frontCamera, onFrontCamera)
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.dp).background(Palette.PanelLo))
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { credits = true }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Sprite("ic_star", Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Label("Credits", pixel(16.sp), outline = Palette.Ink)
                        BodyText("The artists whose work appears in BuffUp.", size = 12)
                    }
                }
            }

            if (save.history.isNotEmpty()) {
                SectionTitle("Recent sessions")
                Panel(Modifier.fillMaxWidth(), padding = 4.dp) {
                    save.history.take(8).forEachIndexed { i, s ->
                        if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.dp).background(Palette.PanelLo))
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Sprite(s.art, Modifier.size(32.dp), frame = 0)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Label(s.title, pixel(15.sp), maxLines = 1, outline = Palette.Ink)
                                BodyText(
                                    when (today - s.day) { 0L -> "Today"; 1L -> "Yesterday"; else -> "${today - s.day} days ago" } +
                                        " · ${s.reps} reps",
                                    size = 12,
                                )
                            }
                            if (s.title != "Training") Tag(if (s.won) "WON" else "LOST", if (s.won) Palette.Lime else Palette.Red)
                            Label("  +${s.xp} XP", pixel(14.sp, Palette.Cyan), outline = Palette.Ink)
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

private const val OTHER_CREDITS = """Backdrops: Gothicvania Town, Warped Caves, Mountain at Dusk and Forest Background by Ansimuz, CC0 (opengameart.org).
Relic icons: generated with a port of ZzSprite by Frank Force, MIT.
Fonts: Lilita One and Nunito, SIL Open Font License.

"""

/** Attribution for every third-party asset. The LPC licences require this to ship in the app. */
@Composable
private fun CreditsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember {
        OTHER_CREDITS + runCatching { context.assets.open("lpc_credits.txt").bufferedReader().use { it.readText() } }.getOrDefault("")
    }
    Dialog(onDismissRequest = onDismiss) {
        Panel(padding = 10.dp) {
            Label("CREDITS", pixel(22.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, outline = Palette.Ink)
            Spacer(Modifier.height(8.dp))
            Inset(Modifier.fillMaxWidth().height(420.dp)) {
                BodyText(text, Modifier.verticalScroll(rememberScrollState()), size = 12, color = Palette.Text)
            }
            Spacer(Modifier.height(10.dp))
            PixelButton("CLOSE", onDismiss, Modifier.fillMaxWidth(), color = Palette.PanelHi, height = 46.dp)
        }
    }
}

@Composable
private fun Record(icon: String, value: String, label: String, modifier: Modifier) {
    Panel(modifier, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Label(value, pixel(20.sp), outline = Palette.Ink)
                BodyText(label, size = 12)
            }
        }
    }
}

@Composable
private fun Toggle(icon: String, title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!on) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(icon, Modifier.size(26.dp), tint = if (on) Palette.Lime else Palette.TextDim)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Label(title, pixel(16.sp), outline = Palette.Ink)
            BodyText(text, size = 12)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(width = 54.dp, height = 30.dp).pixelBox(if (on) Palette.Lime else Palette.Inset, bevel = false).padding(5.dp)) {
            Box(Modifier.align(if (on) Alignment.CenterEnd else Alignment.CenterStart).size(20.dp).pixelBox(Palette.Text, px = 2.dp))
        }
    }
}

@Composable
fun ShopScreen(save: GameSave, onBuy: (Relic) -> Unit) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("RELIC SHOP", pixel(28.sp, Palette.Title), Modifier.weight(1f), outline = Palette.Ink)
            Counter("ic_coin", "${save.gold}", color = Palette.Gold)
        }
        BodyText("Relics are permanent power-ups. Outfits and weapons live in Hero → Customize.")
        GameData.relics.forEach { relic ->
            val owned = relic.id in save.relics
            Panel(Modifier.fillMaxWidth(), color = if (owned) Palette.PanelLo else Palette.Panel, padding = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(60.dp).pixelBox(Palette.Inset, bevel = false), Alignment.Center) {
                        Sprite(relic.art, Modifier.size(50.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Label(relic.name, pixel(17.sp, Palette.Title), outline = Palette.Ink)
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
        Spacer(Modifier.height(2.dp))
    }
}
