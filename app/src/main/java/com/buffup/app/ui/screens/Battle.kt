package com.buffup.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattlePhase
import com.buffup.app.game.BattleResult
import com.buffup.app.game.BattleState
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Stage
import com.buffup.app.pose.CameraFeed
import com.buffup.app.pose.RepCounter
import com.buffup.app.pose.SkeletonOverlay
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.Mood
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.components.IconButton
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel
import kotlinx.coroutines.delay
import kotlin.math.ceil

@Composable
fun BattleScreen(
    save: GameSave,
    stage: Stage?,
    startExercise: Exercise,
    sessionKey: Int,
    onFrontCamera: (Boolean) -> Unit,
    onFinished: (BattleResult, Exercise) -> Unit,
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        asked = true
    }
    // The player may grant access from system settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    val controller = remember(sessionKey) { BattleController(BattleConfig.from(save, stage), startExercise) }
    val state = controller.state

    if (!granted) {
        BackHandler { onFinished(controller.state.ended().toResult(), controller.exercise) }
        CameraPermission(
            deniedOnce = asked,
            onAllow = { launcher.launch(Manifest.permission.CAMERA) },
            onSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                )
            },
            onBack = { onFinished(controller.state.ended().toResult(), controller.exercise) },
        )
        return
    }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val voice = remember { Voice(context) }
    voice.enabled = save.voiceEnabled
    DisposableEffect(Unit) { onDispose { voice.release() } }

    // Game clock. Frames stop while the app is hidden, so cap the step to avoid a time jump.
    LaunchedEffect(controller) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            controller.tick(((now - last) / 1_000_000).coerceAtMost(100), SystemClock.uptimeMillis())
            last = now
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { controller.pause() }
    BackHandler {
        if (state.phase == BattlePhase.PAUSED) controller.resume() else if (state.phase == BattlePhase.FIGHT) controller.pause()
        else if (state.phase == BattlePhase.COUNTDOWN) controller.end()
    }

    val countdown = ceil(state.countdownMs / 1000f).toInt()
    LaunchedEffect(countdown, state.phase) {
        if (state.phase == BattlePhase.COUNTDOWN && countdown in 1..3) voice.say("$countdown")
        if (state.phase == BattlePhase.FIGHT && state.totalReps == 0 && state.elapsedMs < 500) voice.say("Go!")
    }
    LaunchedEffect(state.lastHit?.seq) {
        val hit = state.lastHit
        if (hit != null && !state.finished) voice.say(if (hit.power) "Power strike!" else "${state.totalReps}")
    }
    // Warnings the player needs without looking at the screen.
    LaunchedEffect(state.shifts) {
        if (state.shifts > 0) voice.say("It changed! Use ${state.type.weak.label}.")
    }
    LaunchedEffect(state.regenerating) { if (state.regenerating) voice.say("It's healing. Keep moving!") }
    LaunchedEffect(state.enraged) { if (state.enraged) voice.say("It's enraged!") }
    LaunchedEffect(state.monsterAttacks) { if (state.monsterAttacks > 0) voice.hurt() }
    LaunchedEffect(state.finished) {
        if (state.finished) {
            voice.say(
                when (state.phase) {
                    BattlePhase.WON -> "Victory!"
                    BattlePhase.LOST -> "Defeated."
                    else -> "Nice work. ${state.totalReps} reps."
                }
            )
            delay(1400)
            onFinished(state.toResult(), controller.exercise)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        CameraFeed(save.frontCamera, { controller.onPose(it, SystemClock.uptimeMillis()) }, Modifier.fillMaxSize())
        SkeletonOverlay(controller.pose, mirrored = save.frontCamera, color = controller.exercise.color, modifier = Modifier.fillMaxSize())
        BattleHud(
            look = save.look,
            state = state,
            exercise = controller.exercise,
            depth = controller.depth,
            tracking = controller.tracking,
            onSelect = controller::select,
            onPause = controller::pause,
            onResume = controller::resume,
            onEnd = controller::end,
            onFlip = { onFrontCamera(!save.frontCamera) },
        )
    }
}

/** Everything drawn over the camera. Stateless so it can be previewed without one. */
@Composable
fun BattleHud(
    look: HeroLook,
    state: BattleState,
    exercise: Exercise,
    depth: Float,
    tracking: Boolean,
    onSelect: (Exercise) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    onFlip: () -> Unit,
) {
    val training = state.config.training
    val monster = state.config.monster

    // Red flash around the screen when the monster lands a hit.
    val hurt = remember { Animatable(0f) }
    LaunchedEffect(state.monsterAttacks) {
        if (state.monsterAttacks > 0) {
            hurt.snapTo(1f)
            hurt.animateTo(0f, tween(500))
        }
    }

    Box(Modifier.fillMaxSize().border((14 * hurt.value).dp, Palette.Red.copy(alpha = hurt.value))) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp)) {
            // ---- Monster ----
            Row(verticalAlignment = Alignment.Top) {
                IconButton("ic_pause", "Pause", onPause)
                Spacer(Modifier.width(6.dp))
                MonsterPanel(state, Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                IconButton("ic_camera", "Switch camera", onFlip)
            }
            HitText(state)

            // ---- Camera area: depth meter on the right, alerts in the middle ----
            Box(Modifier.weight(1f).fillMaxWidth()) {
                DepthMeter(depth, exercise.color, Modifier.align(Alignment.CenterEnd))
                ShiftAlert(state, Modifier.align(Alignment.TopCenter))
                if (state.phase == BattlePhase.FIGHT && !tracking) {
                    Panel(Modifier.align(Alignment.Center).padding(end = 34.dp), border = Palette.Gold) {
                        Label("CAN'T SEE YOU", pixel(22.sp, Palette.Gold), Modifier.align(Alignment.CenterHorizontally), outline = Palette.Ink)
                        BodyText(exercise.cameraTip, color = Palette.Text, align = TextAlign.Center)
                        if (!training) BodyText("The monster waits while you are out of frame.", size = 12, align = TextAlign.Center)
                    }
                }
            }

            // ---- Player ----
            Row(verticalAlignment = Alignment.Bottom) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                    Label("${state.totalReps}", pixel(68.sp), outline = Palette.Ink)
                    Label(" REPS", pixel(18.sp), Modifier.padding(bottom = 12.dp), outline = Palette.Ink)
                }
                if (state.combo >= 2) {
                    Column(horizontalAlignment = Alignment.End) {
                        Label("${state.combo}x COMBO", pixel(24.sp, Palette.Gold), outline = Palette.Ink)
                        StatBar(state.comboTimeLeft, Palette.Gold, Modifier.width(120.dp), height = 10.dp, animate = false)
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
            Panel(padding = 8.dp) {
                if (training) {
                    PixelButton("FINISH TRAINING", onEnd, Modifier.fillMaxWidth(), height = 44.dp, fontSize = 18)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HeroActor(
                            look, Modifier.size(52.dp),
                            attackKey = state.lastHit?.seq ?: 0,
                            hurtKey = state.monsterAttacks,
                            mood = when (state.phase) {
                                BattlePhase.WON -> Mood.CHEER
                                BattlePhase.LOST -> Mood.DOWN
                                else -> Mood.IDLE
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            StatBar(state.heroHpFraction, Palette.Lime, Modifier.fillMaxWidth(), height = 22.dp) {
                                Label("${state.heroHp} HP", pixel(12.sp), Modifier.align(Alignment.Center), outline = Palette.Ink)
                            }
                            Spacer(Modifier.height(4.dp))
                            PowerMeter(state)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(exercise.attack.uppercase(), pixel(15.sp, exercise.color), Modifier.weight(1f), outline = Palette.Ink)
                    val mult = state.multiplier(exercise)
                    Label(
                        when (mult) { 1.5f -> "SUPER EFFECTIVE"; 0.5f -> "RESISTED"; else -> "${state.config.baseDamage[exercise]} DMG" },
                        pixel(13.sp, when (mult) { 1.5f -> Palette.Lime; 0.5f -> Palette.Red; else -> Palette.TextDim }),
                        outline = Palette.Ink,
                    )
                }
                Spacer(Modifier.height(4.dp))
                ExercisePicker(exercise, onSelect, type = if (training) null else state.type)
            }
        }

        when (state.phase) {
            BattlePhase.COUNTDOWN -> Scrim {
                Label("GET IN POSITION", pixel(24.sp, Palette.Gold), outline = Palette.Ink)
                Label("${ceil(state.countdownMs / 1000f).toInt()}", pixel(120.sp), outline = Palette.Ink)
                Sprite(exercise.art, Modifier.size(96.dp), frameMs = 550, tint = exercise.color)
                Spacer(Modifier.height(8.dp))
                BodyText(exercise.cameraTip, color = Palette.Text, size = 16, align = TextAlign.Center)
                if (!training) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TypeBadge(state.type)
                        Spacer(Modifier.width(12.dp))
                        Matchup(state.type)
                    }
                }
            }
            BattlePhase.PAUSED -> Scrim {
                Panel(Modifier.width(280.dp)) {
                    Label("PAUSED", pixel(30.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, outline = Palette.Ink)
                    Spacer(Modifier.height(4.dp))
                    BodyText("Catch your breath. Your combo resets.", Modifier.fillMaxWidth(), align = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    PixelButton("RESUME", onResume, Modifier.fillMaxWidth(), icon = "ic_play")
                    Spacer(Modifier.height(10.dp))
                    PixelButton(if (training) "FINISH" else "RETREAT", onEnd, Modifier.fillMaxWidth(), color = Palette.PanelHi)
                }
            }
            BattlePhase.WON -> Scrim { Label("VICTORY!", pixel(56.sp, Palette.Gold), outline = Palette.Ink) }
            BattlePhase.LOST -> Scrim { Label("DEFEATED", pixel(52.sp, Palette.Red), outline = Palette.Ink) }
            BattlePhase.ENDED -> Scrim { Label("NICE WORK!", pixel(48.sp, Palette.Gold), outline = Palette.Ink) }
            BattlePhase.FIGHT -> Unit
        }
    }
}

/** Eight pips that fill with reps. When full, the next rep is a triple-damage power strike. */
@Composable
private fun PowerMeter(state: BattleState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Sprite("ic_bolt", Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(BattleConfig.POWER_MAX) { i ->
                val lit = i < state.power
                Box(
                    Modifier.weight(1f).height(12.dp).pixelBox(
                        when { state.powerReady -> Palette.Gold; lit -> Palette.Cyan; else -> Palette.Inset },
                        px = 2.dp, bevel = false,
                    )
                )
            }
        }
        if (state.powerReady) Label("  POWER READY!", pixel(12.sp, Palette.Gold), outline = Palette.Ink)
    }
}

/** Banner shown for a few seconds after a shape-shifter changes type. */
@Composable
private fun ShiftAlert(state: BattleState, modifier: Modifier) {
    if (state.shifts == 0) return
    key(state.shifts) {
        var visible by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(3500)
            visible = false
        }
        if (visible && state.phase == BattlePhase.FIGHT) {
            Panel(modifier.padding(end = 34.dp), border = Palette.Orange, padding = 8.dp) {
                Label("SHAPE SHIFT!", pixel(20.sp, Palette.Orange), Modifier.align(Alignment.CenterHorizontally), outline = Palette.Ink)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TypeBadge(state.type)
                    Spacer(Modifier.width(10.dp))
                    Matchup(state.type)
                }
            }
        }
    }
}

@Composable
private fun Scrim(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

@Composable
private fun MonsterPanel(state: BattleState, modifier: Modifier) {
    val monster = state.config.monster
    val training = state.config.training
    Panel(modifier, border = if (state.enraged) Palette.Red else Palette.Ink, padding = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).pixelBox(Palette.Inset, bevel = false, px = 2.dp), Alignment.Center) {
                MonsterActor(
                    monster.art, Modifier.size(56.dp),
                    flying = !training && state.type == MonsterType.FLYING,
                    hitKey = state.lastHit?.seq ?: 0,
                    attackKey = state.monsterAttacks,
                    dead = state.phase == BattlePhase.WON,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!training) Sprite(state.type.art, Modifier.size(18.dp))
                    Label(" ${monster.name}", pixel(15.sp, Palette.Title), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
                }
                Spacer(Modifier.height(3.dp))
                if (training) {
                    BodyText("Free training. Reps earn XP.", size = 12)
                } else {
                    StatBar(state.monsterHpFraction, Palette.Red, Modifier.fillMaxWidth(), height = 20.dp) {
                        Label("${state.monsterHp}", pixel(12.sp), Modifier.align(Alignment.Center), outline = Palette.Ink)
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite("ic_sword", Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        StatBar(
                            state.charge, if (state.charge > 0.75f || state.enraged) Palette.Red else Palette.Gold,
                            Modifier.weight(1f), height = 10.dp, animate = false,
                        )
                    }
                }
            }
        }
        if (!training) {
            Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Sprite("ic_up", Modifier.size(14.dp))
                Sprite(state.type.weak.art, Modifier.size(22.dp), frame = 1, tint = state.type.weak.color)
                Sprite("ic_down", Modifier.size(14.dp))
                Sprite(state.type.resist.art, Modifier.size(22.dp), frame = 1, tint = state.type.resist.color)
                Spacer(Modifier.weight(1f))
                state.shiftInSeconds?.let { Tag("SHIFTS IN $it", if (it <= 5) Palette.Orange else Palette.Purple) }
                if (state.regenerating) Tag("HEALING", Palette.Lime)
                if (state.enraged) Tag("ENRAGED", Palette.Red)
            }
        }
    }
}

/** Damage number that floats up and fades after each rep. */
@Composable
private fun HitText(state: BattleState) {
    Box(Modifier.fillMaxWidth().height(46.dp), Alignment.Center) {
        val hit = state.lastHit ?: return@Box
        key(hit.seq) {
            val t = remember { Animatable(0f) }
            LaunchedEffect(Unit) { t.animateTo(1f, tween(900)) }
            val color = when {
                hit.power -> Palette.Cyan
                hit.perfect -> Palette.Gold
                hit.weak -> Palette.Lime
                hit.resisted -> Palette.TextDim
                else -> Palette.Text
            }
            Row(Modifier.offset(y = (12 - 24 * t.value).dp).alpha(1f - t.value * t.value), verticalAlignment = Alignment.CenterVertically) {
                Label(
                    (if (state.config.training) "+" else "-") + hit.damage,
                    pixel((if (hit.power) 40 else if (hit.perfect) 32 else 26).sp, color), outline = Palette.Ink,
                )
                val note = listOfNotNull(
                    "POWER STRIKE".takeIf { hit.power }, "PERFECT".takeIf { hit.perfect },
                    "SUPER".takeIf { hit.weak }, "RESISTED".takeIf { hit.resisted },
                ).joinToString(" + ")
                if (note.isNotEmpty()) Label("  $note!", pixel(15.sp, color), outline = Palette.Ink)
            }
        }
    }
}

/** Vertical gauge of how deep the current rep is, with a notch at the depth that counts. */
@Composable
private fun DepthMeter(depth: Float, color: Color, modifier: Modifier) {
    val reached = depth >= RepCounter.ENTER
    Box(modifier.width(28.dp).height(220.dp).pixelBox(Palette.Inset, bevel = false).padding(5.dp)) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(depth.coerceIn(0f, 1f))
                .background(if (reached) Palette.Lime else color)
        )
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(1f - RepCounter.ENTER),
            contentAlignment = Alignment.BottomCenter,
        ) { Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White)) }
    }
}

@Composable
private fun CameraPermission(deniedOnce: Boolean, onAllow: () -> Unit, onSettings: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Palette.Bg).windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Sprite("ic_camera", Modifier.size(72.dp), tint = Palette.Lime)
        Spacer(Modifier.height(16.dp))
        Label("Camera needed", pixel(28.sp, Palette.Title), outline = Palette.Ink)
        Spacer(Modifier.height(8.dp))
        BodyText(
            "BuffUp watches your movement to count reps. Video stays on this phone and is never recorded or uploaded.",
            align = TextAlign.Center, size = 16,
        )
        Spacer(Modifier.height(24.dp))
        PixelButton("ALLOW CAMERA", onAllow, Modifier.fillMaxWidth(), height = 56.dp)
        if (deniedOnce) {
            Spacer(Modifier.height(10.dp))
            BodyText("If nothing happens, allow the camera for BuffUp in system settings.", align = TextAlign.Center, size = 13)
            Spacer(Modifier.height(10.dp))
            PixelButton("OPEN SETTINGS", onSettings, Modifier.fillMaxWidth(), color = Palette.PanelHi)
        }
        Spacer(Modifier.height(10.dp))
        PixelButton("BACK", onBack, Modifier.fillMaxWidth(), color = Palette.PanelHi, icon = "ic_back")
    }
}
