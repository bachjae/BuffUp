package com.buffup.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.Progression.isUnlocked
import com.buffup.app.game.RewardSummary
import com.buffup.app.game.Stage
import com.buffup.app.ui.screens.BattleScreen
import com.buffup.app.ui.screens.MainTabs
import com.buffup.app.ui.screens.OnboardingScreen
import com.buffup.app.ui.screens.ResultScreen
import com.buffup.app.ui.theme.BuffUpTheme
import com.buffup.app.ui.theme.Palette

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { BuffUpTheme { App(vm) } }
    }
}

/** What is covering the tabs: a fight in progress, or its results. */
private sealed interface Overlay {
    data class Battle(val stage: Stage?, val exercise: Exercise, val attempt: Int = 0) : Overlay
    data class Result(val summary: RewardSummary, val exercise: Exercise) : Overlay
}

@Composable
private fun App(vm: GameViewModel) {
    val save by vm.save.collectAsStateWithLifecycle()
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var tab by rememberSaveable { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        vm.refreshDay()
        onPauseOrDispose { }
    }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        val current = save ?: return@Box
        if (!current.onboarded) {
            OnboardingScreen(onDone = vm::finishOnboarding)
            return@Box
        }
        when (val o = overlay) {
            null -> MainTabs(
                save = current,
                today = vm.today(),
                tab = tab,
                onTab = { tab = it },
                onFight = { stage, exercise -> overlay = Overlay.Battle(stage, exercise) },
                onClaim = vm::claim,
                onBuy = vm::buy,
                onVoice = vm::setVoice,
                onFrontCamera = vm::setFrontCamera,
                onLook = vm::setLook,
                onWear = vm::wear,
                onBuyCosmetic = vm::buyCosmetic,
            )
            is Overlay.Battle -> BattleScreen(
                save = current,
                stage = o.stage,
                startExercise = o.exercise,
                sessionKey = o.attempt,
                onFrontCamera = vm::setFrontCamera,
                onFinished = { result, lastExercise ->
                    val summary = vm.applyResult(result)
                    overlay = summary?.let { Overlay.Result(it, lastExercise) }
                },
            )
            is Overlay.Result -> {
                val stage = o.summary.result.stage
                val next = stage?.takeIf { o.summary.result.won && !it.isDaily && it.id < GameData.stages.size }
                    ?.let { GameData.stage(it.id + 1) }?.takeIf { current.isUnlocked(it.id) }
                BackHandler { overlay = null }
                ResultScreen(
                    summary = o.summary,
                    save = current,
                    nextStage = next,
                    onNext = { overlay = Overlay.Battle(next, next?.monster?.weakness ?: o.exercise, o.hashCode()) },
                    onRetry = { overlay = Overlay.Battle(stage, o.exercise, o.hashCode()) },
                    onHome = { overlay = null },
                )
            }
        }
    }
}
