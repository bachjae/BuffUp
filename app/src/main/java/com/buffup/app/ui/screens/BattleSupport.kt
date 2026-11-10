package com.buffup.app.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattleState
import com.buffup.app.game.Exercise
import com.buffup.app.pose.PoseFrame
import com.buffup.app.pose.RepCounter
import java.util.Locale

/** Glue between the camera, the rep counter and the battle rules for one fight. */
class BattleController(config: BattleConfig, start: Exercise) {
    var state by mutableStateOf(BattleState(config))
        private set
    var exercise by mutableStateOf(start)
        private set
    var pose by mutableStateOf<PoseFrame?>(null)
        private set
    var depth by mutableFloatStateOf(0f)
        private set
    var tracking by mutableStateOf(false)
        private set

    private var counter = RepCounter(start)
    private var lastTrackedAt = Long.MIN_VALUE / 2

    fun onPose(frame: PoseFrame?, nowMs: Long) {
        pose = frame
        val update = counter.update(frame, nowMs)
        depth = update.progress
        if (update.tracking) lastTrackedAt = nowMs
        if (update.repCompleted) state = state.rep(exercise, update.perfect)
    }

    fun tick(dtMs: Long, nowMs: Long) {
        tracking = nowMs - lastTrackedAt < TRACKING_GRACE_MS
        state = state.tick(dtMs, tracking)
    }

    fun select(ex: Exercise) {
        if (ex == exercise) return
        exercise = ex
        counter = RepCounter(ex)
        depth = 0f
    }

    fun pause() { state = state.paused() }
    fun resume() { state = state.resumed() }
    fun end() { state = state.ended() }

    private companion object {
        /** Brief dropouts are normal mid-rep; only longer gaps count as leaving the frame. */
        const val TRACKING_GRACE_MS = 800L
    }
}

/** Spoken rep counts and a couple of tones, so the game is playable without looking. */
class Voice(context: Context) {
    private var ready = false
    private val tts = TextToSpeech(context.applicationContext) { status -> ready = status == TextToSpeech.SUCCESS }
        .also { runCatching { it.language = Locale.US } }
    private val tones = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 70) }.getOrNull()
    var enabled = true

    fun say(text: String) {
        if (enabled && ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    fun hurt() {
        if (enabled) tones?.startTone(ToneGenerator.TONE_PROP_NACK, 180)
    }

    fun release() {
        tts.shutdown()
        tones?.release()
    }
}
