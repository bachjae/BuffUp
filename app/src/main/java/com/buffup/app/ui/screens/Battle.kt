package com.buffup.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import com.buffup.app.ui.components.GroundShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.buffup.app.pose.SkeletonOverlay
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.IconButton
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.iconTile
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.Mood
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel
import kotlin.math.ceil
import kotlinx.coroutines.delay

@Composable
fun BattleScreen(
    save: GameSave,
    stage: Stage?,
    startExercise: Exercise,
    sessionKey: Int,
    onFrontCamera: (Boolean) -> Unit,
    onFinished: (BattleResult, Exercise) -> Unit,
) {
    val controller = remember(sessionKey) { BattleController(BattleConfig.from(save, stage), startExercise, save.autoMove, save.repEnter) }
    CameraGate(onBack = { onFinished(controller.result(controller.state.ended()), controller.exercise) }) {
        Battle(save, controller, onFrontCamera, onFinished)
    }
}

@Composable
private fun Battle(
    save: GameSave,
    controller: BattleController,
    onFrontCamera: (Boolean) -> Unit,
    onFinished: (BattleResult, Exercise) -> Unit,
) {
    val context = LocalContext.current
    val state = controller.state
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
        when (state.phase) {
            BattlePhase.PAUSED -> controller.resume()
            BattlePhase.FIGHT, BattlePhase.REST -> controller.pause()
            BattlePhase.COUNTDOWN -> controller.end()
            else -> Unit
        }
    }

    // Everything the player needs to know is also spoken, because the phone is across the room.
    val countdown = ceil(state.countdownMs / 1000f).toInt()
    LaunchedEffect(countdown, state.phase) {
        if (state.phase == BattlePhase.COUNTDOWN && countdown in 1..3) voice.say("$countdown")
    }
    var lastPhase by remember { mutableStateOf(state.phase) }
    LaunchedEffect(state.phase) {
        val from = lastPhase
        lastPhase = state.phase
        if (state.phase == BattlePhase.FIGHT && (from == BattlePhase.COUNTDOWN || from == BattlePhase.REST)) voice.say("Go!")
    }
    LaunchedEffect(state.lastHit?.seq) {
        val hit = state.lastHit
        val w = state.windup
        when {
            hit == null || state.phase != BattlePhase.FIGHT -> Unit
            hit.counter || hit.bonus -> Unit // announced below
            hit.skill != null -> voice.say("${hit.skill.attack}!")
            // While dodging, count down the dodge rather than the reps.
            w != null && w.done > 0 -> voice.say("${w.need - w.done} more!")
            else -> voice.say("${state.totalReps}")
        }
    }
    // The fight's big moments. These come after the rep count so they are not cut off by it.
    LaunchedEffect(state.windup != null) {
        val w = state.windup ?: return@LaunchedEffect
        if (state.phase != BattlePhase.FIGHT) return@LaunchedEffect
        voice.chime()
        voice.say("${w.strike} incoming! ${state.type.dodgeVerb}: ${w.need} ${(if (w.need == 1) w.dodge.singular else w.dodge.label).lowercase()}!")
    }
    LaunchedEffect(state.dodges) { if (state.dodges > 0) voice.say("Dodged! Counter attack!") }
    LaunchedEffect(state.wardBlocks) { if (state.wardBlocks > 0) voice.say("Your ward blocked it!") }
    LaunchedEffect(state.guardBreaks) { if (state.guardBreaks > 0) voice.say("Guard broken! Hit it hard!") }
    LaunchedEffect(state.calls) {
        val call = state.call ?: return@LaunchedEffect
        voice.chime()
        voice.say("Combo call! " + call.steps.joinToString(", then ") { "${it.reps} ${it.move.label.lowercase()}" } + "!")
    }
    LaunchedEffect(state.call?.step) {
        val call = state.call ?: return@LaunchedEffect
        if (call.step > 0) voice.say("Now ${call.current.reps} ${call.current.move.label.lowercase()}!")
    }
    LaunchedEffect(state.callsWon) { if (state.callsWon > 0) voice.say("Combo landed!") }
    LaunchedEffect(state.callsMissed) { if (state.callsMissed > 0) voice.announce("Combo missed.") }
    LaunchedEffect(controller.detections) {
        if (controller.detections > 0 && state.phase == BattlePhase.FIGHT) voice.announce(controller.exercise.label)
    }
    LaunchedEffect(state.wave) {
        if (state.wave > 0 && !state.finished) {
            voice.chime()
            val move = if (state.monster.weakness.floor != state.config.waves[state.wave - 1].weakness.floor) {
                "Move the phone, then ${state.monster.weakness.label}."
            } else "${state.monster.weakness.label}."
            voice.say("Monster down! Next, ${state.monster.name}. $move")
        }
    }
    val rest = ceil(state.restMs / 1000f).toInt()
    LaunchedEffect(rest, state.phase) {
        if (state.phase == BattlePhase.REST && rest in 1..3) voice.announce("$rest")
    }
    LaunchedEffect(state.shifts) {
        if (state.shifts > 0 && state.phase == BattlePhase.FIGHT) voice.say("It changed! Use ${state.type.weak.label}.")
    }
    LaunchedEffect(state.powerReady) { if (state.powerReady) voice.announce("Skill ready! Your next move unleashes it.") }
    LaunchedEffect(state.regenerating) { if (state.regenerating) voice.say("It's healing. Keep moving!") }
    LaunchedEffect(state.enraged) { if (state.enraged) voice.announce("It's enraged!") }
    LaunchedEffect(state.monsterAttacks) { if (state.monsterAttacks > 0) voice.hurt() }
    LaunchedEffect(state.finished) {
        if (state.finished) {
            voice.say(
                when {
                    state.config.gauntlet -> "Run over. ${state.kills} monsters down."
                    state.phase == BattlePhase.WON -> "Victory!"
                    state.phase == BattlePhase.LOST -> "Defeated."
                    else -> "Nice work. ${state.totalReps} reps."
                }
            )
            delay(1600)
            onFinished(controller.result(state), controller.exercise)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        var cameraFailed by remember(save.frontCamera) { mutableStateOf(false) }
        CameraFeed(save.frontCamera, { controller.onPose(it, SystemClock.uptimeMillis()) }, Modifier.fillMaxSize(), onError = { cameraFailed = true })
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
            onSkipRest = controller::skipRest,
            onAddRep = controller::addRep,
            onRemoveRep = controller::removeRep,
            pinned = controller.pinned,
            noCamera = cameraFailed,
        )
    }
}

/** Said over a black preview when no camera opened, with the way to keep going without it. */
@Composable
fun CameraProblem(
    modifier: Modifier = Modifier,
    hint: String = "Another app may be using it. Close that app and start the fight again, or tap + to count reps by hand.",
) {
    Panel(modifier.widthIn(max = 360.dp)) {
        Label("CAMERA DIDN'T START", pixel(17.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1)
        BodyText(hint, Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center, size = 13,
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
    onSkipRest: () -> Unit = {},
    onAddRep: () -> Unit = {},
    onRemoveRep: () -> Unit = {},
    /** True when the move is held by hand; otherwise the camera detects it. */
    pinned: Boolean = false,
    /** True when no camera opened, so the player is told why the picture is black. */
    noCamera: Boolean = false,
) {
    val training = state.config.training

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
            if (!training) WaveStrip(state, exercise, Modifier.padding(top = 6.dp))
            HitText(state)

            // ---- Camera area: depth meter on the right, alerts in the middle ----
            Box(Modifier.weight(1f).fillMaxWidth()) {
                DepthMeter(depth, exercise.color, Modifier.align(Alignment.CenterEnd))
                Column(
                    Modifier.align(Alignment.TopCenter).padding(end = 34.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (state.phase == BattlePhase.FIGHT) {
                        WindupBanner(state)
                        CallBanner(state)
                    }
                    ShiftAlert(state, Modifier)
                }
                // The fight itself: the hero and the monster trade blows above the player's reps.
                if (!training && (tracking || state.phase != BattlePhase.FIGHT)) {
                    Arena(look, state, Modifier.align(Alignment.BottomCenter).padding(end = 34.dp))
                }
                if (state.phase == BattlePhase.FIGHT && noCamera) {
                    CameraProblem(Modifier.align(Alignment.Center).padding(end = 34.dp))
                } else if (state.phase == BattlePhase.FIGHT && !tracking) {
                    Panel(Modifier.align(Alignment.Center).padding(end = 34.dp), border = Palette.Gold, padding = 10.dp) {
                        Label("CAN'T SEE YOU", pixel(22.sp, Palette.Gold), Modifier.align(Alignment.CenterHorizontally), maxLines = 1, outline = Palette.Ink)
                        BodyText(exercise.cameraTip, color = Palette.Text, align = TextAlign.Center)
                        if (!training) BodyText("The monster waits while you are out of frame.", size = 12, align = TextAlign.Center)
                    }
                }
            }

            // ---- Player ----
            Row(verticalAlignment = Alignment.Bottom) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                    Label("${state.totalReps}", pixel(64.sp), maxLines = 1, outline = Palette.Ink)
                    Label(" REPS", pixel(18.sp), Modifier.padding(bottom = 12.dp), maxLines = 1, outline = Palette.Ink)
                    if (state.phase == BattlePhase.FIGHT) {
                        // Miscounts happen: a missed rep or a phantom one is a tap to fix.
                        Spacer(Modifier.width(10.dp))
                        RepFix("ic_remove", "Remove a rep", state.undoable, onRemoveRep)
                        Spacer(Modifier.width(6.dp))
                        RepFix("ic_add", "Add a rep the camera missed", true, onAddRep)
                    }
                }
                if (state.combo >= 2) {
                    Column(horizontalAlignment = Alignment.End) {
                        Label("${state.combo}x COMBO", pixel(24.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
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
                        Sprite("ic_heart", Modifier.size(30.dp))
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            StatBar(state.heroHpFraction, if (state.heroHpFraction < 0.3f) Palette.Red else Palette.Lime, Modifier.fillMaxWidth(), height = 22.dp) {
                                Label("${state.heroHp} HP", pixel(12.sp), Modifier.align(Alignment.Center), maxLines = 1, outline = Palette.Ink)
                            }
                            Spacer(Modifier.height(4.dp))
                            PowerMeter(state)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val skill = state.powerReady && !training
                    Label(
                        if (skill) "SKILL: ${exercise.attack.uppercase()}" else exercise.attack.uppercase(),
                        pixel(15.sp, if (skill) Palette.Gold else exercise.color), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink,
                    )
                    val mult = state.multiplier(exercise)
                    val dmg = state.config.damage[exercise]?.let { "%.0f DMG".format(it * mult) } ?: ""
                    if (skill) {
                        Label(skillEffect(exercise), pixel(13.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
                    } else Label(
                        when (mult) { 1.5f -> "SUPER EFFECTIVE  $dmg"; 0.5f -> "RESISTED  $dmg"; else -> dmg },
                        pixel(13.sp, when (mult) { 1.5f -> Palette.Lime; 0.5f -> Palette.Red; else -> Palette.TextDim }),
                        maxLines = 1, outline = Palette.Ink,
                    )
                }
                Spacer(Modifier.height(4.dp))
                ExercisePicker(exercise, onSelect, type = if (training) null else state.type, badge = if (pinned) "MANUAL" else "AUTO")
            }
        }

        when (state.phase) {
            BattlePhase.COUNTDOWN -> Scrim(0.85f) {
                Label("GET IN POSITION", pixel(24.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
                Label("${ceil(state.countdownMs / 1000f).toInt()}", pixel(110.sp), maxLines = 1, outline = Palette.Ink)
                Sprite(exercise.art, Modifier.size(96.dp), frameMs = 550, tint = exercise.color)
                Label(exercise.label.uppercase(), pixel(20.sp, exercise.color), maxLines = 1, outline = Palette.Ink)
                Spacer(Modifier.height(6.dp))
                BodyText(exercise.cameraTip, color = Palette.Text, size = 16, align = TextAlign.Center)
                if (!pinned) BodyText("Any move works: the camera tells which one you're doing.", size = 13, align = TextAlign.Center)
                if (!training) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TypeBadge(state.type)
                        Spacer(Modifier.width(12.dp))
                        Matchup(state.type)
                    }
                }
            }
            BattlePhase.REST -> RestCard(state, onSkipRest)
            BattlePhase.PAUSED -> Scrim {
                Panel(Modifier.widthIn(max = 300.dp)) {
                    Label("PAUSED", pixel(30.sp, Palette.Title), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
                    Spacer(Modifier.height(4.dp))
                    BodyText("Catch your breath. Your combo resets.", Modifier.fillMaxWidth(), align = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    PixelButton("RESUME", onResume, Modifier.fillMaxWidth(), icon = "ic_play")
                    Spacer(Modifier.height(10.dp))
                    PixelButton(
                        when { training -> "FINISH"; state.config.gauntlet -> "END RUN"; else -> "RETREAT" },
                        onEnd, Modifier.fillMaxWidth(), color = Palette.PanelHi,
                    )
                }
            }
            BattlePhase.WON -> Scrim { Label("VICTORY!", pixel(56.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink) }
            BattlePhase.LOST -> Scrim {
                if (state.config.gauntlet) {
                    Label("RUN OVER", pixel(52.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
                    Label("${state.kills} MONSTERS DOWN", pixel(22.sp), maxLines = 1, outline = Palette.Ink)
                } else Label("DEFEATED", pixel(52.sp, Palette.Red), maxLines = 1, outline = Palette.Ink)
            }
            BattlePhase.ENDED -> Scrim { Label("NICE WORK!", pixel(48.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink) }
            BattlePhase.FIGHT -> Unit
        }
    }
}

/**
 * The breather between two monsters: who is next, which move beats it, and whether the phone
 * has to be moved. The camera stays visible behind it so the player can line up.
 */
@Composable
private fun RestCard(state: BattleState, onSkip: () -> Unit) {
    val next = state.monster
    val move = next.weakness
    val moved = state.wave > 0 && state.config.waves[state.wave - 1].weakness.floor != move.floor
    Scrim(alpha = 0.45f) {
        Panel(Modifier.widthIn(max = 320.dp), border = Palette.Lime, padding = 12.dp) {
            Label("MONSTER DOWN!", pixel(26.sp, Palette.Lime), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1, outline = Palette.Ink)
            BodyText("You catch your breath and recover some health.", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 13)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().pixelBox(Palette.Inset, bevel = false).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp), Alignment.Center) { Sprite(next.art, Modifier.size(64.dp), frame = 0) }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Label(if (next.boss) "BOSS INCOMING" else "NEXT UP", pixel(11.sp, if (next.boss) Palette.Red else Palette.TextDim), maxLines = 1)
                    Label(next.name, pixel(18.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                    TypeBadge(state.type, Modifier.padding(top = 2.dp))
                }
                Label("${ceil(state.restMs / 1000f).toInt()}", pixel(44.sp), Modifier.padding(horizontal = 6.dp), maxLines = 1, outline = Palette.Ink)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite(move.art, Modifier.size(56.dp), frameMs = 550, tint = move.color)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Label("USE ${move.label.uppercase()}", pixel(18.sp, move.color), maxLines = 1, outline = Palette.Ink)
                    BodyText(if (moved) "Move the phone: ${move.cameraTip}" else move.cameraTip, size = 12, color = if (moved) Palette.Gold else Palette.TextDim)
                }
            }
            Spacer(Modifier.height(10.dp))
            PixelButton("GO NOW", onSkip, Modifier.fillMaxWidth(), color = Palette.PanelHi, icon = "ic_play", height = 42.dp, fontSize = 16)
        }
    }
}

/** One pip per monster in the stage: beaten, being fought, or still to come. */
@Composable
private fun WaveStrip(state: BattleState, exercise: Exercise, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (state.config.gauntlet) {
            Tag("GAUNTLET  WAVE ${state.wave + 1}", Palette.Purple)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                state.config.waves.forEachIndexed { i, m ->
                    val color = when {
                        i < state.wave || state.phase == BattlePhase.WON -> Palette.Lime
                        i == state.wave -> Palette.Gold
                        else -> Palette.Inset
                    }
                    Box(Modifier.size(width = if (m.boss) 30.dp else 22.dp, height = 14.dp).pixelBox(color, px = 2.dp, bevel = false), Alignment.Center) {
                        if (m.boss) Sprite("ic_skull", Modifier.size(10.dp))
                    }
                }
            }
            Label("  ${(state.wave + 1).coerceAtMost(state.waveCount)}/${state.waveCount}", pixel(12.sp), maxLines = 1, outline = Palette.Ink)
        }
        Spacer(Modifier.weight(1f))
        if (state.phase == BattlePhase.FIGHT) Tag("~${state.repsToGo(exercise)} REPS TO GO", Palette.PanelLo)
    }
}

/** Pips that fill with reps. When full, the next rep unleashes the skill of its move. */
@Composable
private fun PowerMeter(state: BattleState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Sprite("ic_bolt", Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(state.config.powerMax) { i ->
                val lit = i < state.power
                Box(
                    Modifier.weight(1f).height(12.dp).pixelBox(
                        when { state.powerReady -> Palette.Gold; lit -> Palette.Cyan; else -> Palette.Inset },
                        px = 2.dp, bevel = false,
                    )
                )
            }
        }
        if (state.powerReady) Label("  SKILL READY!", pixel(12.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
        if (state.ward) {
            Spacer(Modifier.width(4.dp))
            Tag("WARD", Palette.Cyan)
        }
    }
}

/** What each move's skill does, shown while the power meter is full. */
private fun skillEffect(ex: Exercise): String = when (ex) {
    Exercise.PUSHUP -> "HEAVIEST HIT"
    Exercise.SQUAT -> "STUNS IT"
    Exercise.SITUP -> "HEALS YOU"
    Exercise.JACK -> "BLOCKS NEXT HIT"
}

/**
 * The monster is winding up a big attack: which move dodges it, how many reps are left, and
 * how long there is. Finishing in time turns the last rep into a counter attack.
 */
@Composable
private fun WindupBanner(state: BattleState) {
    val w = state.windup ?: return
    val left = w.need - w.done
    Panel(Modifier.widthIn(max = 330.dp), border = Palette.Red, padding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(58.dp).iconTile(w.dodge.color, px = 2.dp), Alignment.Center) {
                Sprite(w.dodge.art, Modifier.size(50.dp), frameMs = 380)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Label("${w.strike.uppercase()} INCOMING!", pixel(19.sp, Palette.Red), maxLines = 1, outline = Palette.Ink)
                Label(
                    "${state.type.dodgeVerb.uppercase()}: $left ${(if (left == 1) w.dodge.singular else w.dodge.label).uppercase()}",
                    pixel(14.sp, w.dodge.color), maxLines = 1, outline = Palette.Ink,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(w.need) { i ->
                        Box(Modifier.size(width = 18.dp, height = 10.dp).pixelBox(if (i < w.done) w.dodge.color else Palette.Inset, px = 2.dp, bevel = false))
                    }
                }
                Spacer(Modifier.height(4.dp))
                StatBar(w.timeLeft, Palette.Red, Modifier.fillMaxWidth(), height = 8.dp, animate = false)
            }
        }
    }
}

/** A combo the monster dares the hero to finish in time, step by step. */
@Composable
private fun CallBanner(state: BattleState) {
    val call = state.call ?: return
    Panel(Modifier.widthIn(max = 330.dp), border = Palette.Gold, padding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("COMBO CALL", pixel(17.sp, Palette.Gold), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
            Label("${ceil(call.leftMs / 1000f).toInt()}s", pixel(15.sp), maxLines = 1, outline = Palette.Ink)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            call.steps.forEachIndexed { i, step ->
                val done = when { i < call.step -> step.reps; i == call.step -> call.done; else -> 0 }
                val now = i == call.step
                Row(
                    Modifier.pixelBox(if (now) Palette.PanelHi else Palette.Inset, border = if (now) step.move.color else Palette.Ink, px = 2.dp, bevel = false)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Sprite(step.move.art, Modifier.size(30.dp), frame = if (now) null else 0, frameMs = 450)
                    Spacer(Modifier.width(4.dp))
                    Label("$done/${step.reps}", pixel(15.sp, if (done == step.reps) Palette.Lime else step.move.color), maxLines = 1, outline = Palette.Ink)
                }
                if (i < call.steps.lastIndex) Label(" THEN ", pixel(11.sp, Palette.TextDim), maxLines = 1, outline = Palette.Ink)
            }
            Spacer(Modifier.weight(1f))
            Label("BIG HIT", pixel(11.sp, Palette.Gold), maxLines = 1, outline = Palette.Ink)
        }
        Spacer(Modifier.height(5.dp))
        StatBar(call.timeLeft, Palette.Gold, Modifier.fillMaxWidth(), height = 6.dp, animate = false)
    }
}

/** Pips for a guarded monster's shield: each hit chips one off, a perfect rep two. */
@Composable
private fun ShieldPips(state: BattleState) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Label("SHIELD ", pixel(11.sp, Palette.Cyan), maxLines = 1, outline = Palette.Ink)
        repeat(state.shieldMax) { i ->
            Box(Modifier.size(width = 7.dp, height = 12.dp).pixelBox(if (i < state.shield) Palette.Cyan else Palette.Inset, px = 1.dp, bevel = false))
        }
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
            Panel(modifier, border = Palette.Orange, padding = 8.dp) {
                Label("SHAPE SHIFT!", pixel(20.sp, Palette.Orange), Modifier.align(Alignment.CenterHorizontally), maxLines = 1, outline = Palette.Ink)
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
private fun MonsterPanel(state: BattleState, modifier: Modifier) {
    val monster = state.monster
    val training = state.config.training
    val danger = state.charge > 0.75f || state.enraged || state.windup != null
    // Hits and attacks are counted across the whole stage; a new monster starts from zero, so it
    // does not flinch or swing because of what happened to the one before it.
    val hitsBefore = remember(state.wave) { state.lastHit?.seq ?: 0 }
    val attacksBefore = remember(state.wave) { state.monsterAttacks + state.wardBlocks }
    Panel(modifier, border = if (state.enraged) Palette.Red else if (monster.boss) Palette.Gold else Palette.Ink, padding = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Clipped so wide art, like a bat's wings, stays inside its frame.
            Box(Modifier.size(64.dp).iconTile(if (monster.boss) Palette.Gold else Palette.Red, px = 2.dp).clip(RoundedCornerShape(8.dp)), Alignment.Center) {
                // Keyed by wave so a new monster starts fresh instead of inheriting a death pose.
                key(state.wave) {
                    MonsterActor(
                        monster.art, Modifier.size(56.dp),
                        flying = !training && state.type == MonsterType.FLYING,
                        hitKey = (state.lastHit?.seq ?: 0) - hitsBefore,
                        attackKey = state.monsterAttacks + state.wardBlocks - attacksBefore,
                        dead = state.phase == BattlePhase.WON,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!training) Sprite(state.type.art, Modifier.size(18.dp))
                    Label(" ${monster.name}", pixel(15.sp, Palette.Title), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
                }
                Spacer(Modifier.height(3.dp))
                if (training) {
                    BodyText("Free training. Reps earn a little XP.", size = 12)
                } else {
                    StatBar(state.monsterHpFraction, Palette.Red, Modifier.fillMaxWidth(), height = 20.dp) {
                        Label("${state.monsterHp}", pixel(12.sp), Modifier.align(Alignment.Center), maxLines = 1, outline = Palette.Ink)
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite("ic_sword", Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        // A wound-up attack shows as a full bar draining toward the hit.
                        StatBar(state.windup?.timeLeft ?: state.charge, if (danger) Palette.Red else Palette.Gold, Modifier.weight(1f), height = 10.dp, animate = false)
                    }
                }
            }
        }
        if (!training) {
            Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Sprite("ic_up", Modifier.size(14.dp))
                Sprite(state.type.weak.art, Modifier.size(22.dp), frame = 1, tint = state.type.weak.color)
                Sprite("ic_down", Modifier.size(14.dp))
                Sprite(state.type.resist.art, Modifier.size(22.dp), frame = 1, tint = state.type.resist.color)
                Spacer(Modifier.weight(1f))
                when {
                    state.stunned -> Tag("STUNNED", Palette.Cyan)
                    state.open -> Tag("GUARD BROKEN  x1.5", Palette.Lime)
                    state.guarding -> ShieldPips(state)
                    state.regenerating -> Tag("HEALING", Palette.Lime)
                    state.enraged -> Tag("ENRAGED", Palette.Red)
                    state.shiftInSeconds != null -> state.shiftInSeconds?.let { Tag("SHIFTS IN $it", if (it <= 5) Palette.Orange else Palette.Purple) }
                }
            }
        }
    }
}

/**
 * The hero and the monster facing off at the foot of the camera view, big enough to see the
 * hits land: the hero swings on each rep, the monster lunges when it attacks, and both react.
 * The floor fades in so the player's own body stays visible behind it.
 */
@Composable
private fun Arena(look: HeroLook, state: BattleState, modifier: Modifier) {
    val hitsBefore = remember(state.wave) { state.lastHit?.seq ?: 0 }
    val attacksBefore = remember(state.wave) { state.monsterAttacks + state.wardBlocks }
    val boss = state.monster.boss
    Box(
        modifier.fillMaxWidth().height(if (boss) 124.dp else 112.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Palette.Ink.copy(alpha = 0.6f)))),
    ) {
        Box(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 6.dp), Alignment.BottomCenter) {
            GroundShadow(Modifier.size(width = 64.dp, height = 12.dp).offset(y = 4.dp))
            HeroActor(
                look, Modifier.size(100.dp),
                attackKey = state.lastHit?.seq ?: 0,
                hurtKey = state.monsterAttacks,
                mood = when (state.phase) {
                    BattlePhase.WON -> Mood.CHEER
                    BattlePhase.LOST -> Mood.DOWN
                    else -> Mood.IDLE
                },
            )
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 6.dp), Alignment.BottomCenter) {
            val size = if (boss) 118.dp else 104.dp
            GroundShadow(Modifier.size(width = size * 0.6f, height = 12.dp).offset(y = 4.dp))
            // Keyed by wave so a new monster starts fresh instead of inheriting a death pose.
            key(state.wave) {
                MonsterActor(
                    state.monster.art, Modifier.size(size),
                    flying = state.type == MonsterType.FLYING,
                    hitKey = (state.lastHit?.seq ?: 0) - hitsBefore,
                    attackKey = state.monsterAttacks + state.wardBlocks - attacksBefore,
                    dead = state.phase == BattlePhase.WON,
                )
            }
        }
    }
}

/** Damage number that floats up and fades after each rep. */
@Composable
private fun HitText(state: BattleState) {
    Box(Modifier.fillMaxWidth().height(44.dp), Alignment.Center) {
        val hit = state.lastHit ?: return@Box
        key(hit.seq) {
            val t = remember { Animatable(0f) }
            LaunchedEffect(Unit) { t.animateTo(1f, tween(900)) }
            val color = when {
                hit.bonus -> Palette.Gold
                hit.counter -> Palette.Red
                hit.power -> Palette.Cyan
                hit.perfect -> Palette.Gold
                hit.weak -> Palette.Lime
                hit.resisted || hit.blocked -> Palette.TextDim
                else -> Palette.Text
            }
            Row(Modifier.offset(y = (12 - 24 * t.value).dp).alpha(1f - t.value * t.value), verticalAlignment = Alignment.CenterVertically) {
                Label(
                    (if (state.config.training) "+" else "-") + hit.damage,
                    pixel((if (hit.power || hit.counter || hit.bonus) 40 else if (hit.perfect) 32 else 26).sp, color), maxLines = 1, outline = Palette.Ink,
                )
                val note = listOfNotNull(
                    "COMBO CALL".takeIf { hit.bonus }, "COUNTER".takeIf { hit.counter },
                    hit.skill?.attack?.uppercase(), "PERFECT".takeIf { hit.perfect }, "OPEN".takeIf { hit.open },
                    "SUPER".takeIf { hit.weak }, "RESISTED".takeIf { hit.resisted }, "BLOCKED".takeIf { hit.blocked },
                ).take(2).joinToString(" + ")
                if (note.isNotEmpty()) Label("  $note!", pixel(15.sp, color), maxLines = 1, outline = Palette.Ink)
            }
        }
    }
}

/** A small round button beside the rep count for fixing a miscount. */
@Composable
private fun RepFix(icon: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(bottom = 12.dp).size(38.dp)
            .pixelBox(Palette.Panel.copy(alpha = if (enabled) 0.85f else 0.4f), if (enabled) Palette.PanelHi else Palette.Ink)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        Alignment.Center,
    ) { Sprite(icon, Modifier.size(18.dp), tint = if (enabled) Palette.Text else Palette.TextDim) }
}
