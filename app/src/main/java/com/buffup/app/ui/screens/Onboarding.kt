package com.buffup.app.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Slot
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.HeroStill
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Mood
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

private const val STEPS = 4

/**
 * Welcome, how to play, hero creation, then the fitness level. [onDone] gets the preset the
 * player picked, or null when they chose to take the test.
 */
@Composable
fun OnboardingScreen(startStep: Int = 0, onDone: (String, HeroLook, Difficulty.Preset?) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    // -1 is the fitness test; anything else indexes Difficulty.Preset.
    var level by rememberSaveable { mutableIntStateOf(-1) }
    var name by rememberSaveable { mutableStateOf("") }
    var hero by rememberSaveable { mutableIntStateOf(0) }
    val look = HeroLook(outfit = hero, weapon = 1)
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(STEPS) {
                Box(Modifier.size(width = 32.dp, height = 10.dp).pixelBox(if (it <= step) Palette.Lime else Palette.PanelLo, px = 2.dp, bevel = false))
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (step) {
                0 -> {
                    HeroActor(look, Modifier.size(176.dp), mood = Mood.CHEER)
                    Spacer(Modifier.height(4.dp))
                    Label("BUFFUP", pixel(56.sp, Palette.Gold), outline = Palette.Ink)
                    Spacer(Modifier.height(12.dp))
                    Label("Your reps are your weapons.", pixel(22.sp), align = TextAlign.Center, outline = Palette.Ink)
                    Spacer(Modifier.height(8.dp))
                    BodyText(
                        "Fight monsters with real push-ups, squats, sit-ups and jumping jacks. " +
                            "Your camera counts every rep, and gym sets you log count too.",
                        align = TextAlign.Center, size = 16,
                    )
                }
                1 -> {
                    Label("How to fight", pixel(30.sp, Palette.Title), outline = Palette.Ink)
                    Spacer(Modifier.height(16.dp))
                    Step("1", "Prop up your phone", "Lean it against a wall or a water bottle, screen facing you.")
                    Step("2", "Step back", "Stand where the camera sees your whole body.")
                    Step("3", "Start moving", "Do any of the four moves. The camera spots which one, and every rep hits.")
                    Step("4", "Dodge and counter", "When a monster winds up, do the move it calls for in time to dodge and strike back.")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Exercise.entries.forEach {
                            Box(Modifier.size(64.dp).pixelBox(Palette.Inset), Alignment.Center) {
                                Sprite(it.art, Modifier.size(48.dp), frameMs = 550, tint = it.color)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    BodyText(
                        "Video is analysed on your phone and never recorded or uploaded.",
                        align = TextAlign.Center, size = 13,
                    )
                }
                3 -> {
                    Label("Find your level", pixel(30.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                    Spacer(Modifier.height(6.dp))
                    BodyText(
                        "Monsters are sized to what you can do, so fights are a real workout for anyone.",
                        align = TextAlign.Center, size = 15,
                    )
                    Spacer(Modifier.height(14.dp))
                    LevelOption(
                        "ic_dumbbell", "Take the fitness test", "Recommended. 30 seconds of each move, about 3 minutes.",
                        selected = level == -1, accent = Palette.Gold,
                    ) { level = -1 }
                    Difficulty.Preset.entries.forEachIndexed { i, preset ->
                        LevelOption("ic_bolt", preset.label, preset.blurb, selected = level == i, accent = Palette.Lime) { level = i }
                    }
                    BodyText("You can retake the test or change this any time from the Hero tab.", align = TextAlign.Center, size = 13)
                }
                else -> {
                    Label("Create your hero", pixel(30.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                    Spacer(Modifier.height(14.dp))
                    GameData.heroClasses.indices.chunked(2).forEach { row ->
                        Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { i ->
                                val picked = hero == i
                                Column(
                                    Modifier.clickable(role = Role.RadioButton) { hero = i },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        Modifier.size(132.dp).pixelBox(Palette.Inset, border = if (picked) Palette.Lime else Palette.Ink).padding(6.dp),
                                    ) {
                                        if (picked) HeroActor(HeroLook(outfit = i, weapon = 1), Modifier.fillMaxSize(), mood = Mood.CHEER)
                                        else HeroStill(HeroLook(outfit = i, weapon = 1), Modifier.fillMaxSize())
                                    }
                                    Label(
                                        GameData.cosmetics(Slot.OUTFIT)[i].name.uppercase(), pixel(14.sp, if (picked) Palette.Lime else Palette.Text),
                                        Modifier.padding(top = 4.dp), outline = Palette.Ink,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    BodyText("Switch heroes and weapons any time in the Armory.", align = TextAlign.Center, size = 13)
                    Spacer(Modifier.height(14.dp))
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it.take(14) },
                        singleLine = true,
                        textStyle = pixel(26.sp).copy(textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(Palette.Lime),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { step = 3 }),
                        modifier = Modifier.fillMaxWidth().pixelBox(Palette.Inset, bevel = false).padding(16.dp),
                        decorationBox = { field ->
                            Box(contentAlignment = Alignment.Center) {
                                if (name.isEmpty()) Label("Hero name", pixel(26.sp, Palette.PanelHi))
                                field()
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    BodyText("You can leave the name blank.", size = 13)
                }
            }
        }
        PixelButton(
            text = when (step) { 0 -> "LET'S GO"; 1 -> "GOT IT"; 2 -> "NEXT"; else -> if (level == -1) "START THE TEST" else "START ADVENTURE" },
            onClick = { if (step < STEPS - 1) step++ else onDone(name, look, Difficulty.Preset.entries.getOrNull(level)) },
            modifier = Modifier.fillMaxWidth(),
            height = 60.dp, fontSize = 22,
        )
    }
}

@Composable
private fun LevelOption(icon: String, title: String, text: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Panel(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable(role = Role.RadioButton, onClick = onClick),
        color = if (selected) Palette.Panel else Palette.PanelLo, border = if (selected) accent else Palette.Ink, padding = 10.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(30.dp), tint = if (icon == "ic_dumbbell") accent else null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Label(title, pixel(18.sp, if (selected) accent else Palette.Text), maxLines = 1, outline = Palette.Ink)
                BodyText(text, size = 13)
            }
            if (selected) Sprite("ic_check", Modifier.size(22.dp), tint = accent)
        }
    }
}

@Composable
private fun Step(number: String, title: String, text: String) {
    Panel(Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).pixelBox(Palette.Purple, px = 2.dp), Alignment.Center) { Label(number, pixel(20.sp), outline = Palette.Ink) }
            Spacer(Modifier.width(12.dp))
            Column {
                Label(title, pixel(18.sp), maxLines = 1, outline = Palette.Ink)
                BodyText(text)
            }
        }
    }
}
