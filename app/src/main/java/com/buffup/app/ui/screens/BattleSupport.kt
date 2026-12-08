package com.buffup.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.buffup.app.ui.components.gameBackground
import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattleState
import com.buffup.app.game.Exercise
import com.buffup.app.pose.PoseFrame
import com.buffup.app.pose.ExerciseDetector
import com.buffup.app.pose.RepCounter
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.pixel
import java.util.Locale

/**
 * Glue between the camera, the move detector and the battle rules for one fight.
 *
 * With [autoDetect] on, the camera works out which move the hero is doing; a tap on a move pins
 * it when the camera gets it wrong, and a second tap hands control back. With it off, the move
 * is only ever picked by hand.
 */
class BattleController(
    config: BattleConfig,
    start: Exercise,
    private val autoDetect: Boolean = true,
    enter: Map<Exercise, Float> = emptyMap(),
) {
    var state by mutableStateOf(BattleState(config))
        private set
    var exercise by mutableStateOf(start)
        private set
    /** True while the move is held by hand rather than detected. */
    var pinned by mutableStateOf(!autoDetect)
        private set
    var pose by mutableStateOf<PoseFrame?>(null)
        private set
    var depth by mutableFloatStateOf(0f)
        private set
    var tracking by mutableStateOf(false)
        private set
    /** Bumped each time the camera switches the move on its own, so the screen can flash it. */
    var detections by mutableStateOf(0)
        private set

    private val detector = ExerciseDetector(start, enter).also { if (!autoDetect) it.pin(start) }

    /** The fight's result, carrying the rep depth the camera learned for this hero. */
    fun result(s: com.buffup.app.game.BattleState = state): com.buffup.app.game.BattleResult =
        s.toResult().copy(repEnter = detector.learned())
    private var lastTrackedAt = Long.MIN_VALUE / 2

    /**
     * Moves the battle on. When a new monster steps up or a boss changes type, its weakness is
     * suggested; the first rep of any move still overrides the suggestion.
     */
    private fun advance(next: BattleState) {
        val before = state
        state = next
        if (!pinned && !next.config.training && (next.wave != before.wave || next.type != before.type)) {
            detector.hint(next.type.weak)
            exercise = next.type.weak
        }
    }

    fun onPose(frame: PoseFrame?, nowMs: Long) {
        pose = frame
        val update = detector.update(frame, nowMs)
        if (update.switched && update.exercise != exercise) detections++
        exercise = update.exercise
        depth = update.progress
        if (update.tracking) lastTrackedAt = nowMs
        update.reps.forEach { perfect -> advance(state.rep(exercise, perfect)) }
    }

    fun tick(dtMs: Long, nowMs: Long) {
        tracking = nowMs - lastTrackedAt < TRACKING_GRACE_MS
        advance(state.tick(dtMs, tracking))
    }

    /** A tap on a move: pins it, or hands control back to the camera when it is already pinned. */
    fun select(ex: Exercise) {
        if (pinned && ex == exercise && autoDetect) {
            pinned = false
            detector.unpin()
            return
        }
        pinned = true
        detector.pin(ex)
        exercise = ex
        depth = 0f
    }

    fun pause() { state = state.paused() }
    fun resume() { state = state.resumed() }
    fun end() { state = state.ended() }
    fun skipRest() { state = state.skipRest() }

    /** A rep the camera missed, counted by hand. */
    fun addRep() = advance(state.rep(exercise, false))

    /** A rep the camera counted that wasn't one: the latest rep, whichever move it was. */
    fun removeRep() { state = state.undoRep() }

    private companion object {
        /** Brief dropouts are normal mid-rep; only longer gaps count as leaving the frame. */
        const val TRACKING_GRACE_MS = 800L
    }
}

/** Spoken rep counts and a couple of tones, so the game is playable without looking. */
class Voice(context: Context) {
    @Volatile private var ready = false
    private val tts = TextToSpeech(context.applicationContext) { status -> ready = status == TextToSpeech.SUCCESS }
        .also { runCatching { it.language = Locale.US } }
    private val tones = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 70) }.getOrNull()
    var enabled = true

    fun say(text: String) {
        if (enabled && ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    /** Speaks after whatever is being said, for news that must not be cut off by a rep count. */
    fun announce(text: String) {
        if (enabled && ready) tts.speak(text, TextToSpeech.QUEUE_ADD, null, text)
    }

    fun hurt() {
        if (enabled) tones?.startTone(ToneGenerator.TONE_PROP_NACK, 180)
    }

    fun chime() {
        if (enabled) tones?.startTone(ToneGenerator.TONE_PROP_ACK, 160)
    }

    fun release() {
        tts.shutdown()
        tones?.release()
    }
}

/**
 * Shows [content] once the camera may be used, and the request for it until then. Shared by
 * battles and the fitness test.
 */
@Composable
fun CameraGate(onBack: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    fun allowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(allowed()) }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        asked = true
    }
    // The player may grant access from system settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = allowed() }

    if (granted) {
        content()
        return
    }
    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().gameBackground().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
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
        PixelButton("ALLOW CAMERA", { launcher.launch(Manifest.permission.CAMERA) }, Modifier.fillMaxWidth(), height = 56.dp)
        if (asked) {
            Spacer(Modifier.height(10.dp))
            BodyText("If nothing happens, allow the camera for BuffUp in system settings.", align = TextAlign.Center, size = 13)
            Spacer(Modifier.height(10.dp))
            PixelButton(
                "OPEN SETTINGS",
                {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                },
                Modifier.fillMaxWidth(), color = Palette.PanelHi,
            )
        }
        Spacer(Modifier.height(10.dp))
        PixelButton("BACK", onBack, Modifier.fillMaxWidth(), color = Palette.PanelHi, icon = "ic_back")
    }
}

/** Vertical gauge of how deep the current rep is, with a notch at the depth that counts. */
@Composable
fun DepthMeter(depth: Float, color: Color, modifier: Modifier) {
    val reached = depth >= RepCounter.ENTER
    Box(modifier.width(28.dp).fillMaxHeight(0.85f).heightIn(max = 220.dp).pixelBox(Palette.Inset, bevel = false).padding(5.dp)) {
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

/** A dark veil over the camera with centred content, for countdowns, pauses and outcomes. */
@Composable
fun Scrim(alpha: Float = 0.7f, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = alpha)).windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) { content() }
}
