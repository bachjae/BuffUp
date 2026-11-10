package com.buffup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Exercise
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

@Composable
fun OnboardingScreen(onDone: (String) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) {
                Box(Modifier.size(width = 28.dp, height = 6.dp).background(if (it <= step) Palette.Lime else Palette.PanelHi))
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (step) {
                0 -> {
                    Sprite("hero", Modifier.size(176.dp), frameMs = 600)
                    Spacer(Modifier.height(12.dp))
                    Label("BUFFUP", pixel(52.sp, Palette.Lime))
                    Spacer(Modifier.height(12.dp))
                    Label("Your reps are your weapons.", pixel(22.sp), align = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    BodyText(
                        "Fight monsters with real push-ups, squats, sit-ups and jumping jacks. " +
                            "Your camera counts every rep.",
                        align = TextAlign.Center, size = 16,
                    )
                }
                1 -> {
                    Label("How to fight", pixel(30.sp))
                    Spacer(Modifier.height(16.dp))
                    Step("1", "Prop up your phone", "Lean it against a wall or a water bottle, screen facing you.")
                    Step("2", "Step back", "Stand where the camera sees your whole body.")
                    Step("3", "Start moving", "Every rep hits the monster. Slow down and it hits back.")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Exercise.entries.forEach {
                            Box(Modifier.size(64.dp).background(Palette.Panel).border(2.dp, it.color), Alignment.Center) {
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
                else -> {
                    Sprite("hero", Modifier.size(128.dp), frameMs = 600)
                    Spacer(Modifier.height(12.dp))
                    Label("Name your hero", pixel(30.sp))
                    Spacer(Modifier.height(16.dp))
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it.take(14) },
                        singleLine = true,
                        textStyle = pixel(26.sp).copy(textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(Palette.Lime),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onDone(name) }),
                        modifier = Modifier.fillMaxWidth().background(Palette.Ink).border(2.dp, Palette.Lime).padding(16.dp),
                        decorationBox = { field ->
                            Box(contentAlignment = Alignment.Center) {
                                if (name.isEmpty()) Label("Hero", pixel(26.sp, Palette.Line))
                                field()
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    BodyText("You can leave this blank.", size = 13)
                }
            }
        }
        PixelButton(
            text = when (step) { 0 -> "LET'S GO"; 1 -> "GOT IT"; else -> "START ADVENTURE" },
            onClick = { if (step < 2) step++ else onDone(name) },
            modifier = Modifier.fillMaxWidth(),
            height = 60.dp, fontSize = 22,
        )
    }
}

@Composable
private fun Step(number: String, title: String, text: String) {
    Panel(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(Palette.Lime), Alignment.Center) { Label(number, pixel(22.sp, Palette.Ink)) }
            Spacer(Modifier.width(12.dp))
            Column {
                Label(title, pixel(18.sp))
                BodyText(text)
            }
        }
    }
}
