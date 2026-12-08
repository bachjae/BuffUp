package com.buffup.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Exercise
import com.buffup.app.game.FitnessTest
import com.buffup.app.pose.CameraFeed
import com.buffup.app.pose.PoseFrame
import com.buffup.app.pose.RepCounter
import com.buffup.app.pose.SkeletonOverlay
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.IconButton
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel
import kotlin.math.ceil

/** Standing moves first, then the floor, so the phone is moved once. */
val TEST_ORDER = listOf(Exercise.SQUAT, Exercise.JACK, Exercise.PUSHUP, Exercise.SITUP)

/**
 * The fitness test: 30 seconds of each move, counted by the camera. The results decide how much
 * health monsters have, so a fight asks the same of a beginner as of an athlete.
 */
@Composable
fun FitnessTestScreen(
    frontCamera: Boolean,
    voiceEnabled: Boolean,
    onDone: (Map<Exercise, Int>, Map<Exercise, Float>) -> Unit,
    onCancel: () -> Unit,
    enter: Map<Exercise, Float> = emptyMap(),
) {
    CameraGate(onBack = onCancel) {
        val context = LocalContext.current
        val view = LocalView.current
        DisposableEffect(Unit) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
        val voice = remember { Voice(context).also { it.enabled = voiceEnabled } }
        DisposableEffect(Unit) { onDispose { voice.release() } }

        var index by remember { mutableIntStateOf(0) }
        var results by remember { mutableStateOf(emptyMap<Exercise, Int>()) }
        var test by remember { mutableStateOf(FitnessTest(TEST_ORDER[0])) }
        var counter by remember { mutableStateOf(RepCounter(TEST_ORDER[0], enter[TEST_ORDER[0]] ?: RepCounter.ENTER)) }
        var learned by remember { mutableStateOf(enter) }
        var pose by remember { mutableStateOf<PoseFrame?>(null) }
        var depth by remember { mutableFloatStateOf(0f) }
        var trackedAt by remember { mutableStateOf(0L) }
        var now by remember { mutableStateOf(SystemClock.uptimeMillis()) }
        val summary = index >= TEST_ORDER.size

        fun goTo(i: Int) {
            index = i
            if (i < TEST_ORDER.size) {
                test = FitnessTest(TEST_ORDER[i])
                learned = learned + (counter.exercise to counter.enter)
                // A redo starts from the depth this move has already learned.
                counter = RepCounter(TEST_ORDER[i], learned[TEST_ORDER[i]] ?: RepCounter.ENTER)
                depth = 0f
            }
        }

        LaunchedEffect(Unit) {
            var last = withFrameNanos { it }
            while (true) {
                val t = withFrameNanos { it }
                test = test.tick(((t - last) / 1_000_000).coerceAtMost(100))
                now = SystemClock.uptimeMillis()
                last = t
            }
        }
        val seconds = ceil(test.leftMs / 1000f).toInt()
        LaunchedEffect(seconds, test.phase) {
            when (test.phase) {
                FitnessTest.Phase.COUNTDOWN -> if (seconds in 1..3) voice.say("$seconds")
                FitnessTest.Phase.ACTIVE -> when (seconds) {
                    Difficulty.TEST_SECONDS -> voice.say("Go!")
                    10 -> voice.announce("Ten seconds!")
                }
                FitnessTest.Phase.DONE -> voice.say("Time! ${test.reps} ${test.exercise.label}.")
                else -> Unit
            }
        }
        LaunchedEffect(test.reps) { if (test.reps > 0 && test.phase == FitnessTest.Phase.ACTIVE) voice.say("${test.reps}") }
        BackHandler(onBack = onCancel)

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            var cameraFailed by remember(frontCamera) { mutableStateOf(false) }
            CameraFeed(
                frontCamera,
                { frame ->
                    pose = frame
                    val update = counter.update(frame, SystemClock.uptimeMillis())
                    depth = update.progress
                    if (update.tracking) trackedAt = SystemClock.uptimeMillis()
                    if (update.repCompleted) test = test.rep()
                },
                Modifier.fillMaxSize(),
                onError = { cameraFailed = true },
            )
            if (!summary) SkeletonOverlay(pose, mirrored = frontCamera, color = test.exercise.color, modifier = Modifier.fillMaxSize())
            FitnessTestHud(
                index = index,
                test = test,
                results = results,
                depth = depth,
                tracking = now - trackedAt < 800 || cameraFailed,
                onStart = { test = test.started() },
                onSkip = { goTo(index + 1) },
                onRedo = { goTo(index) },
                onNext = {
                    results = results + (test.exercise to test.reps)
                    goTo(index + 1)
                },
                onFinish = { onDone(results, learned + (counter.exercise to counter.enter)) },
                onCancel = onCancel,
            )
            if (cameraFailed) CameraProblem(
                Modifier.align(Alignment.Center).padding(24.dp),
                "The test counts reps with the camera. Close any app using it and try again, or skip the test for now.",
            )
        }
    }
}

/** Everything drawn over the camera during the test. Stateless so it can be rendered off-device. */
@Composable
fun FitnessTestHud(
    index: Int,
    test: FitnessTest,
    results: Map<Exercise, Int>,
    depth: Float,
    tracking: Boolean,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    onRedo: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
) {
    if (index >= TEST_ORDER.size) {
        TestSummary(results, onFinish)
        return
    }
    val ex = test.exercise
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton("ic_close", "Leave the test", onCancel)
                Spacer(Modifier.width(8.dp))
                Panel(Modifier.weight(1f), padding = 8.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite(ex.art, Modifier.size(34.dp), frame = 1, tint = ex.color)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Label("FITNESS TEST  ${index + 1}/${TEST_ORDER.size}", pixel(11.sp, Palette.TextDim), maxLines = 1)
                            Label(ex.label.uppercase(), pixel(18.sp, ex.color), maxLines = 1, outline = Palette.Ink)
                        }
                    }
                    if (test.phase == FitnessTest.Phase.ACTIVE) {
                        Spacer(Modifier.height(6.dp))
                        StatBar(test.leftMs / FitnessTest.ACTIVE_MS.toFloat(), Palette.Gold, Modifier.fillMaxWidth(), height = 18.dp, animate = false) {
                            Label("${ceil(test.leftMs / 1000f).toInt()}s", pixel(11.sp), Modifier.align(Alignment.Center), maxLines = 1, outline = Palette.Ink)
                        }
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (test.phase == FitnessTest.Phase.ACTIVE) {
                    DepthMeter(depth, ex.color, Modifier.align(Alignment.CenterEnd))
                    if (!tracking) {
                        Panel(Modifier.align(Alignment.Center).padding(end = 34.dp), border = Palette.Gold, padding = 10.dp) {
                            Label("CAN'T SEE YOU", pixel(22.sp, Palette.Gold), Modifier.align(Alignment.CenterHorizontally), maxLines = 1, outline = Palette.Ink)
                            BodyText(ex.cameraTip, color = Palette.Text, align = TextAlign.Center)
                        }
                    }
                }
            }
            if (test.phase == FitnessTest.Phase.ACTIVE) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Label("${test.reps}", pixel(88.sp), maxLines = 1, outline = Palette.Ink)
                    Label(" ${ex.label.uppercase()}", pixel(18.sp, ex.color), Modifier.padding(bottom = 18.dp), maxLines = 1, outline = Palette.Ink)
                }
            }
        }

        when (test.phase) {
            FitnessTest.Phase.READY -> Scrim(alpha = 0.6f) {
                Panel(Modifier.widthIn(max = 340.dp), padding = 12.dp) {
                    Tag("TEST ${index + 1} OF ${TEST_ORDER.size}", ex.color, Modifier.align(Alignment.CenterHorizontally))
                    Sprite(ex.art, Modifier.align(Alignment.CenterHorizontally).size(110.dp), frameMs = 550, tint = ex.color)
                    Label(ex.label, pixel(26.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
                    BodyText(
                        "As many as you can in ${Difficulty.TEST_SECONDS} seconds. Go at a pace you could keep up, with full reps.",
                        Modifier.fillMaxWidth(), align = TextAlign.Center, color = Palette.Text,
                    )
                    Spacer(Modifier.height(8.dp))
                    Inset(Modifier.fillMaxWidth(), padding = 8.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Sprite("ic_camera", Modifier.size(20.dp), tint = Palette.Gold)
                            BodyText("  ${ex.cameraTip}", size = 13, color = Palette.Text)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    PixelButton("START", onStart, Modifier.fillMaxWidth(), icon = "ic_play", height = 56.dp, fontSize = 24)
                    Spacer(Modifier.height(8.dp))
                    PixelButton("SKIP THIS MOVE", onSkip, Modifier.fillMaxWidth(), color = Palette.PanelHi, height = 42.dp, fontSize = 15)
                    BodyText("You get 8 seconds to step back after pressing start.", Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center, size = 12)
                }
            }
            FitnessTest.Phase.COUNTDOWN -> Scrim(alpha = 0.5f) {
                Label("GET IN POSITION", pixel(24.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
                Label("${ceil(test.leftMs / 1000f).toInt()}", pixel(120.sp), maxLines = 1, outline = Palette.Ink)
                Sprite(ex.art, Modifier.size(96.dp), frameMs = 550, tint = ex.color)
                BodyText(ex.cameraTip, color = Palette.Text, size = 16, align = TextAlign.Center)
            }
            FitnessTest.Phase.DONE -> Scrim(alpha = 0.6f) {
                Panel(Modifier.widthIn(max = 320.dp), border = Palette.Gold, padding = 12.dp) {
                    Label("TIME!", pixel(30.sp, Palette.Gold), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
                    Label("${test.reps}", pixel(84.sp), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
                    Label(ex.label.uppercase(), pixel(18.sp, ex.color), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
                    if (test.reps == 0) {
                        BodyText(
                            "Nothing was counted. Check the camera can see you, then try again or skip and we will estimate it.",
                            Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center, color = Palette.Text, size = 13,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    PixelButton(if (index == TEST_ORDER.lastIndex) "SEE RESULTS" else "NEXT MOVE", onNext, Modifier.fillMaxWidth(), height = 54.dp)
                    Spacer(Modifier.height(8.dp))
                    PixelButton("TRY AGAIN", onRedo, Modifier.fillMaxWidth(), color = Palette.PanelHi, height = 42.dp, fontSize = 15)
                }
            }
            FitnessTest.Phase.ACTIVE -> Unit
        }
    }
}

@Composable
private fun TestSummary(results: Map<Exercise, Int>, onFinish: () -> Unit) {
    val full = Difficulty.complete(results)
    Scrim(alpha = 0.8f) {
        Panel(Modifier.widthIn(max = 340.dp), border = Palette.Gold, padding = 12.dp) {
            Label("YOUR LEVEL", pixel(28.sp, Palette.Gold), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
            BodyText(
                "Monsters are now sized to you. One set is what you did in ${Difficulty.TEST_SECONDS} seconds.",
                Modifier.fillMaxWidth(), align = TextAlign.Center, size = 13,
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TEST_ORDER.forEach { ex ->
                    val measured = (results[ex] ?: 0) > 0
                    Inset(Modifier.fillMaxWidth(), padding = 8.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Sprite(ex.art, Modifier.size(30.dp), frame = 1, tint = ex.color)
                            Label("  ${ex.label}", pixel(16.sp), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
                            if (!measured) Tag("ESTIMATE", Palette.PanelHi)
                            Label("  ${full.getValue(ex)}", pixel(22.sp, ex.color), maxLines = 1, outline = Palette.Ink)
                        }
                    }
                }
            }
            BodyText(
                "BuffUp keeps tuning this as you play: easy wins make fights tougher, losses ease them off.",
                Modifier.fillMaxWidth().padding(top = 8.dp), align = TextAlign.Center, size = 12,
            )
            Spacer(Modifier.height(10.dp))
            PixelButton("LET'S FIGHT", onFinish, Modifier.fillMaxWidth(), icon = "ic_sword", height = 56.dp, fontSize = 22)
        }
    }
}
