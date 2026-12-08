package com.buffup.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buffup.app.ui.components.gameBackground
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.RewardSummary
import com.buffup.app.game.Stage
import com.buffup.app.notify.Reminders
import com.buffup.app.ui.screens.BattleScreen
import com.buffup.app.ui.screens.FitnessTestScreen
import com.buffup.app.ui.screens.GameActions
import com.buffup.app.ui.screens.LogWorkoutScreen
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

/** What is covering the tabs: a fight in progress, its results, or the fitness test. */
private sealed interface Overlay {
    data class Battle(val stage: Stage?, val exercise: Exercise, val attempt: Int = 0) : Overlay
    data class Result(val summary: RewardSummary, val exercise: Exercise) : Overlay
    data object FitnessTest : Overlay
    data object Log : Overlay
}

private val OverlaySaver = androidx.compose.runtime.saveable.Saver<Overlay?, String>(
    save = { o -> when (o) { Overlay.Log -> "log"; Overlay.FitnessTest -> "fitness"; else -> "" } },
    restore = { s -> when (s) { "log" -> Overlay.Log; "fitness" -> Overlay.FitnessTest; else -> null } },
)

@Composable
private fun App(vm: GameViewModel) {
    val save by vm.save.collectAsStateWithLifecycle()
    // The workout log and the fitness test come back if Android stops the app in the background
    // (the log's sets are kept in the save as they are entered). A fight starts over from Home.
    var overlay by rememberSaveable(stateSaver = OverlaySaver) { mutableStateOf<Overlay?>(null) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var attempts by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        vm.refreshDay()
        onPauseOrDispose { }
    }

    // Android 13+ drops every notification until the app asks. Without this the daily reminders
    // were scheduled but never shown.
    val context = LocalContext.current
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun askToNotify() {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    var askedToNotify by rememberSaveable { mutableStateOf(false) }
    val wantsReminders = save?.let { it.onboarded && it.remindersOn } == true
    LaunchedEffect(wantsReminders) {
        if (wantsReminders && !askedToNotify) {
            askedToNotify = true
            askToNotify()
        }
    }

    /** Every fight opens on the first monster's weak move. */
    fun fight(stage: Stage) {
        overlay = Overlay.Battle(stage, stage.waves.first().mob.weakness, ++attempts)
    }

    Box(Modifier.fillMaxSize().gameBackground()) {
        val current = save ?: return@Box
        if (!current.onboarded) {
            OnboardingScreen { name, look, preset ->
                vm.finishOnboarding(name, look, preset?.let(Difficulty::preset))
                if (preset == null) overlay = Overlay.FitnessTest
            }
            return@Box
        }
        val actions = remember(vm) {
            GameActions(
                fight = ::fight,
                train = { overlay = Overlay.Battle(null, it, ++attempts) },
                fitnessTest = { overlay = Overlay.FitnessTest },
                claimQuest = vm::claim,
                claimTrophy = vm::claim,
                claimLoot = vm::claimLoot,
                claimRaid = vm::claimRaid,
                dismissFreezeNotice = vm::dismissFreezeNotice,
                openLog = { overlay = Overlay.Log },
                setGoal = vm::setGoal,
                setUnits = vm::setUnits,
                setReminders = { on ->
                    vm.setReminders(on)
                    if (on) askToNotify()
                },
                setReminderTime = vm::setReminderTime,
                buyRelic = vm::buy,
                setVoice = vm::setVoice,
                setFrontCamera = vm::setFrontCamera,
                setAutoMove = vm::setAutoMove,
                nudgeDifficulty = vm::nudgeDifficulty,
                setLook = vm::setLook,
                wear = vm::wear,
                buyCosmetic = vm::buyCosmetic,
            )
        }
        when (val o = overlay) {
            null -> MainTabs(current, vm.today(), tab, { tab = it }, actions)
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
                // After a story win the road goes on; the story has no last stage.
                val next = stage?.takeIf { it.isStory && o.summary.result.won }?.let { GameData.stage(it.id + 1) }
                BackHandler { overlay = null }
                ResultScreen(
                    summary = o.summary,
                    save = current,
                    nextStage = next,
                    onNext = { next?.let(::fight) },
                    onRetry = {
                        when {
                            stage == null -> overlay = Overlay.Battle(null, o.exercise, ++attempts)
                            stage.isGauntlet -> fight(GameData.gauntlet(System.nanoTime(), current.nextStage().id))
                            else -> fight(stage)
                        }
                    },
                    onHome = { overlay = null },
                )
            }
            Overlay.Log -> LogWorkoutScreen(
                current, onClose = { overlay = null }, onSave = vm::logWorkout,
                onDraft = vm::setDraft, onAddCustom = vm::addCustomLift, onRest = vm::setRestSeconds,
                onEditWorkout = vm::editWorkout,
            )
            Overlay.FitnessTest -> FitnessTestScreen(
                frontCamera = current.frontCamera,
                voiceEnabled = current.voiceEnabled,
                onDone = { measured, enter ->
                    vm.setFitness(measured, enter)
                    overlay = null
                },
                onCancel = { overlay = null },
                enter = current.repEnter,
            )
        }
    }
}
