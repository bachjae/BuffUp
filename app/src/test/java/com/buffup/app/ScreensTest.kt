package com.buffup.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buffup.app.ui.components.gameBackground
import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattlePhase
import com.buffup.app.game.BattleResult
import com.buffup.app.game.BattleState
import com.buffup.app.game.Exercise
import com.buffup.app.game.FitnessTest
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Lift
import com.buffup.app.game.LiftSet
import com.buffup.app.game.Loot
import com.buffup.app.game.LogEntry
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.calibrated
import com.buffup.app.game.Slot
import com.buffup.app.game.Trait
import com.buffup.app.pose.Joint
import com.buffup.app.pose.PoseFrame
import com.buffup.app.pose.Pt
import com.buffup.app.pose.SkeletonOverlay
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.Mood
import com.buffup.app.ui.screens.BattleHud
import com.buffup.app.ui.screens.CameraProblem
import com.buffup.app.ui.screens.FitnessTestHud
import com.buffup.app.ui.screens.GameActions
import com.buffup.app.ui.screens.GauntletDialog
import com.buffup.app.ui.screens.LogSummaryDialog
import com.buffup.app.ui.screens.LootDialog
import com.buffup.app.ui.screens.LogWorkoutScreen
import com.buffup.app.ui.screens.freshEntry
import com.buffup.app.ui.screens.MainTabs
import com.buffup.app.ui.screens.OnboardingScreen
import com.buffup.app.ui.screens.ResultScreen
import com.buffup.app.ui.screens.StageDialog
import com.buffup.app.ui.screens.TEST_ORDER
import com.buffup.app.ui.screens.TrophiesDialog
import com.buffup.app.ui.screens.WardrobeScreen
import com.buffup.app.ui.theme.BuffUpTheme
import com.buffup.app.ui.theme.Palette
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every screen off-device with realistic data. With `-Pscreens` the images are written
 * to app/build/screens for review; without it this still proves each screen composes.
 *
 * The same screens are drawn for a large phone and for a small one with enlarged system text,
 * which is where labels wrap and buttons fall off the edge if a layout is careless.
 */
abstract class ScreensBase(private val dir: String) {
    @get:Rule val compose = createComposeRule()

    private val today = 20_000L // a Monday
    private val save = Progression.applyResult(
        GameSave(
            heroName = "Jae", onboarded = true, xp = 1500, gold = 640,
            statXp = mapOf(Exercise.PUSHUP to 48f, Exercise.SQUAT to 90f, Exercise.SITUP to 12f, Exercise.JACK to 30f),
            totalReps = mapOf(Exercise.PUSHUP to 148, Exercise.SQUAT to 290, Exercise.SITUP to 112, Exercise.JACK to 430),
            stageStars = (1..12).associateWith { if (it % 3 == 0) 2 else 3 } + (13 to 1),
            relics = setOf(GameData.RELIC_BOOTS, GameData.RELIC_CHARM),
            look = HeroLook(outfit = 0, weapon = 2),
            streak = 3, bestStreak = 5, lastActiveDay = today - 1, battlesWon = 16, bestCombo = 19,
            dayLog = mapOf(today - 3 to 60, today - 2 to 84, today - 1 to 132), monstersDefeated = 51,
            totalPerfects = 120, activeMs = 5_400_000, bestGauntlet = 8, rating = 1.12f,
        ).calibrated(mapOf(Exercise.PUSHUP to 14, Exercise.SQUAT to 18, Exercise.SITUP to 13, Exercise.JACK to 31)).copy(rating = 1.12f),
        BattleResult(GameData.stage(14), true, mapOf(Exercise.PUSHUP to 26, Exercise.SITUP to 31), 13, 17, 0.7f, 262_000, powerStrikes = 5),
        today,
    )

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent { BuffUpTheme { Box(Modifier.fillMaxSize().gameBackground()) { content() } } }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$dir$name.png")
    }

    private fun tabs(tab: Int, name: String = "tab$tab", s: GameSave = save.first, then: () -> Unit = {}) {
        compose.setContent {
            BuffUpTheme { Box(Modifier.fillMaxSize().gameBackground()) { MainTabs(s, today, tab, {}, GameActions()) } }
        }
        compose.waitForIdle()
        then()
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$dir$name.png")
    }

    private fun tap(text: String, substring: Boolean = false) =
        compose.onAllNodesWithText(text, substring = substring).onFirst().apply { runCatching { performScrollTo() } }.performClick()

    @Test fun onboardingWelcome() = shot("onboarding_0") { OnboardingScreen { _, _, _ -> } }
    @Test fun onboardingHowTo() = shot("onboarding_1") { OnboardingScreen(startStep = 1) { _, _, _ -> } }
    @Test fun onboardingHero() = shot("onboarding_2") { OnboardingScreen(startStep = 2) { _, _, _ -> } }
    @Test fun onboardingLevel() = shot("onboarding_3") { OnboardingScreen(startStep = 3) { _, _, _ -> } }

    @Test fun home() = tabs(0)
    @Test fun homeBeforeTheTest() = tabs(0, "home_new", GameSave(heroName = "Sam", onboarded = true))
    @Test fun homeQuests() = tabs(0, "home_quests") { tap("QUESTS") }
    @Test fun homeLoot() = tabs(0, "home_loot", lifted.first)
    @Test fun lootDialog() = shot("loot") {
        LootDialog(Loot(gold = 120, xp = 60, item = GameData.cosmetics(Slot.WEAPON)[3], freeze = true, jackpot = false)) {}
    }
    @Test fun homeTraining() = tabs(0, "home_training") { tap("TRAIN") }
    @Test fun adventure() = tabs(1)
    @Test fun hero() = tabs(2)
    @Test fun shop() = tabs(3)
    @Test fun farIntoTheStory() = tabs(1, "map_far", save.first.copy(stageStars = (1..66).associateWith { 3 }))

    @Test fun stageDialog() = shot("stage_dialog") { StageDialog(save.first, GameData.stage(15), {}) {} }
    @Test fun bossDialog() = shot("boss_dialog") { StageDialog(save.first, GameData.stage(42), {}) {} }
    @Test fun dailyDialog() = shot("daily_dialog") { StageDialog(save.first, GameData.dailyBoss(today, 15), {}) {} }
    @Test fun gauntletDialog() = shot("gauntlet_dialog") { GauntletDialog(save.first, {}) {} }
    @Test fun trophies() = shot("trophies") { TrophiesDialog(save.first, {}) {} }

    private val lifted = Progression.applyLog(
        Progression.applyLog(
            save.first,
            listOf(
                LogEntry(Lift.BENCH, listOf(LiftSet(8, 135f), LiftSet(8, 135f), LiftSet(6, 145f))),
                LogEntry(Lift.RUN, listOf(LiftSet(seconds = 1500, distance = 2.5f))),
            ),
            today - 7,
        ).first,
        listOf(
            LogEntry(Lift.BENCH, listOf(LiftSet(8, 145f), LiftSet(7, 145f), LiftSet(5, 155f))),
            LogEntry(Lift.PLANK, listOf(LiftSet(seconds = 75), LiftSet(seconds = 60))),
        ),
        today,
    )

    @Test fun logWorkoutEmpty() = shot("log_empty") { LogWorkoutScreen(GameSave(onboarded = true), {}, { null }) }
    @Test fun logWorkoutFilled() {
        compose.setContent { BuffUpTheme { Box(Modifier.fillMaxSize().gameBackground()) { LogWorkoutScreen(lifted.first, {}, { null }) } } }
        compose.waitForIdle()
        tap("Bench press")
        tap("ADD EXERCISE")
        compose.waitForIdle()
        tap("Plank")
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/${dir}log_filled.png")
    }
    @Test fun logWorkoutTicked() {
        compose.mainClock.autoAdvance = false
        val drafted = lifted.first.copy(draftLog = listOf(freshEntry(lifted.first, Lift.BENCH, null)))
        compose.setContent { BuffUpTheme { Box(Modifier.fillMaxSize().gameBackground()) { LogWorkoutScreen(drafted, {}, { null }) } } }
        compose.mainClock.advanceTimeBy(500)
        compose.onAllNodesWithContentDescription("Mark set 1 done").onFirst().performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onAllNodesWithContentDescription("Mark set 2 done").onFirst().performClick()
        compose.mainClock.advanceTimeBy(12_000)
        captureScreenRoboImage("build/screens/${dir}log_ticked.png")
    }
    @Test fun logPickerSearch() {
        compose.setContent { BuffUpTheme { Box(Modifier.fillMaxSize().gameBackground()) { LogWorkoutScreen(lifted.first, {}, { null }) } } }
        compose.waitForIdle()
        tap("ADD EXERCISE")
        compose.waitForIdle()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("curl")
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/${dir}log_search.png")
    }
    @Test fun logNewExercise() {
        compose.setContent { BuffUpTheme { Box(Modifier.fillMaxSize().gameBackground()) { LogWorkoutScreen(lifted.first, {}, { null }) } } }
        compose.waitForIdle()
        tap("ADD EXERCISE")
        compose.waitForIdle()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Cable kickback")
        tap("NEW EXERCISE")
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/${dir}log_new_exercise.png")
    }
    @Test fun logEditPast() {
        compose.setContent { BuffUpTheme { Box(Modifier.fillMaxSize().gameBackground()) { LogWorkoutScreen(lifted.first, {}, { null }) } } }
        compose.waitForIdle()
        tap("Plank 2", substring = true)
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/${dir}log_edit_past.png")
    }
    @Test fun logSummary() = shot("log_summary") { LogSummaryDialog(lifted.second) {} }
    @Test fun heroProgress() = tabs(2, "hero_progress", lifted.first)

    @Test fun wardrobe() = shot("wardrobe") { WardrobeScreen(save.first.copy(look = save.first.look.copy(outfit = 3)), {}, {}, {}, {}) }

    @Test fun victory() = shot("victory") {
        ResultScreen(save.second, save.first, GameData.stage(15), {}, {}, {})
    }

    @Test fun defeat() {
        val result = BattleResult(GameData.stage(15), false, mapOf(Exercise.JACK to 29), 0, 4, 0f, 140_000, kills = 1)
        val lost = Progression.applyResult(save.first, result, today)
        shot("defeat") { ResultScreen(lost.second, lost.first, null, {}, {}, {}) }
    }

    @Test fun gauntletOver() {
        val run = GameData.gauntlet(7, 15)
        val result = BattleResult(run, false, mapOf(Exercise.JACK to 80, Exercise.SQUAT to 44), 20, 31, 0f, 420_000, kills = 11, waves = run.waves.size)
        val done = Progression.applyResult(save.first, result, today)
        shot("gauntlet_over") { ResultScreen(done.second, done.first, null, {}, {}, {}) }
    }

    private fun squatPose() = PoseFrame(
        mapOf(
            Joint.NOSE to Pt(0.5f, 0.3f), Joint.L_SHOULDER to Pt(0.42f, 0.38f), Joint.R_SHOULDER to Pt(0.58f, 0.38f),
            Joint.L_ELBOW to Pt(0.36f, 0.45f), Joint.R_ELBOW to Pt(0.64f, 0.45f),
            Joint.L_WRIST to Pt(0.42f, 0.42f), Joint.R_WRIST to Pt(0.58f, 0.42f),
            Joint.L_HIP to Pt(0.44f, 0.58f), Joint.R_HIP to Pt(0.56f, 0.58f),
            Joint.L_KNEE to Pt(0.37f, 0.63f), Joint.R_KNEE to Pt(0.63f, 0.63f),
            Joint.L_ANKLE to Pt(0.41f, 0.76f), Joint.R_ANKLE to Pt(0.59f, 0.76f),
        ),
    )

    private fun battle(name: String, state: BattleState, tracking: Boolean = true, exercise: Exercise = state.type.weak) = shot(name) {
        Box(Modifier.fillMaxSize().background(Color(0xFF4A5560)))
        if (tracking) SkeletonOverlay(squatPose(), false, exercise.color(), Modifier.fillMaxSize())
        BattleHud(save.first.look, state, exercise, 0.8f, tracking, {}, {}, {}, {}, {})
    }

    private fun Exercise.color() = when (this) {
        Exercise.PUSHUP -> Palette.Orange; Exercise.SQUAT -> Palette.Cyan; Exercise.SITUP -> Palette.Gold; Exercise.JACK -> Palette.Purple
    }

    private fun start(stageId: Int) = BattleState(BattleConfig.from(save.first, GameData.stage(stageId))).tick(5000, true)

    /** Partway through the second monster of a boss stage, with a combo going. */
    private fun fighting(): BattleState {
        var s = start(14)
        while (s.wave == 0) s = s.rep(s.type.weak, false).tick(900, true)
        s = s.skipRest()
        repeat(6) { s = s.rep(s.type.weak, it == 4).tick(1100, true) }
        return s
    }

    /** The boss itself, just after it has changed type. */
    private fun bossShifted(): BattleState {
        var s = start(14)
        while (s.wave < s.waveCount - 1) s = if (s.phase == BattlePhase.REST) s.skipRest() else s.rep(s.type.weak, true)
        s = s.skipRest()
        repeat(9) { s = s.rep(s.type.weak, false).tick(2300, true) }
        return s.rep(s.type.weak, false)
    }

    private fun resting(): BattleState {
        var s = start(19) // standing monsters, then one on the floor
        while (s.wave < 3) s = if (s.phase == BattlePhase.REST) s.skipRest() else s.rep(s.type.weak, true)
        return s.tick(3000, true)
    }

    /** A standing monster mid-fight: a combo call running and a big attack being dodged. */
    private fun dodging(): BattleState {
        val id = (8..60).first { id -> GameData.stage(id).waves.first().mob.weakness.floor.not() && GameData.stage(id).waves.size > 1 }
        var s = start(id)
        repeat(4) { s = s.rep(s.type.weak, it == 2).tick(1200, true) }
        s = s.copy(monsterHp = (s.monster.maxHp * 0.7f).toInt()) // keep it standing for the picture
        s = s.copy(sinceCallMs = BattleConfig.CALL_EVERY_MS, windup = null, charge = 0f).tick(1, true)
        repeat(3) { s = s.rep(s.call!!.current.move, false).tick(700, true) }
        s = s.copy(charge = 1f, power = s.config.powerMax - 1).tick(1, true)
        s = s.rep(s.windup!!.dodge, false).tick(1400, true)
        return s
    }

    /** A guarded monster whose shield is half chipped away. */
    private fun guarded(): BattleState {
        val id = (1..80).first { id -> GameData.stage(id).waves.any { Trait.GUARD in it.mob.traits } }
        var s = start(id)
        while (Trait.GUARD !in s.monster.traits) s = if (s.phase == BattlePhase.REST) s.skipRest() else s.rep(s.type.weak, true)
        s = s.skipRest().copy(power = 3)
        repeat(s.shield / 2) { s = s.rep(s.type.weak, false).tick(1000, true) }
        return s
    }

    /** The same monster just after its guard broke. */
    private fun guardBroken(): BattleState {
        var s = guarded()
        while (s.guarding) s = s.rep(s.type.weak, false).tick(600, true)
        return s.rep(s.type.weak, true)
    }

    @Test fun battleNoCamera() = shot("battle_no_camera") {
        Box(Modifier.fillMaxSize().background(Color.Black))
        BattleHud(save.first.look, fighting(), Exercise.SQUAT, 0f, false, {}, {}, {}, {}, {})
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CameraProblem(Modifier.padding(24.dp)) }
    }
    @Test fun battleDodge() = battle("battle_dodge", dodging())
    @Test fun battleGuard() = battle("battle_guard", guarded())
    @Test fun battleGuardBroken() = battle("battle_guard_broken", guardBroken())
    @Test fun battleCountdown() = battle("battle_countdown", BattleState(BattleConfig.from(save.first, GameData.stage(14))).tick(1500, true))
    @Test fun battleFight() = battle("battle_fight", fighting())
    @Test fun battleBoss() = battle("battle_boss", bossShifted())
    @Test fun battleRest() = battle("battle_rest", resting())
    @Test fun battleLostTracking() = battle("battle_no_tracking", fighting(), tracking = false)
    @Test fun battlePaused() = battle("battle_paused", fighting().paused())
    @Test fun battleGauntlet() = battle(
        "battle_gauntlet",
        BattleState(BattleConfig.from(save.first, GameData.gauntlet(3, 15))).tick(5000, true).let { it.rep(it.type.weak, false) },
    )
    @Test fun training() = battle(
        "battle_training", BattleState(BattleConfig.from(save.first, null)).tick(5000, true).rep(Exercise.SQUAT, false), exercise = Exercise.SQUAT,
    )

    private fun fitness(name: String, index: Int, test: FitnessTest, results: Map<Exercise, Int> = emptyMap()) = shot(name) {
        Box(Modifier.fillMaxSize().background(Color(0xFF4A5560)))
        SkeletonOverlay(squatPose(), false, Palette.Cyan, Modifier.fillMaxSize())
        FitnessTestHud(index, test, results, 0.5f, true, {}, {}, {}, {}, {}, {})
    }

    @Test fun fitnessReady() = fitness("fitness_ready", 0, FitnessTest(TEST_ORDER[0]))
    @Test fun fitnessCountdown() = fitness("fitness_countdown", 0, FitnessTest(TEST_ORDER[0]).started().tick(3000))
    @Test fun fitnessActive() {
        var t = FitnessTest(TEST_ORDER[1]).started().tick(FitnessTest.COUNTDOWN_MS)
        repeat(17) { t = t.rep().tick(700) }
        fitness("fitness_active", 1, t)
    }
    @Test fun fitnessDone() {
        var t = FitnessTest(TEST_ORDER[2]).started().tick(FitnessTest.COUNTDOWN_MS)
        repeat(11) { t = t.rep() }
        fitness("fitness_done", 2, t.tick(FitnessTest.ACTIVE_MS))
    }
    @Test fun fitnessSummary() = fitness(
        "fitness_summary", TEST_ORDER.size, FitnessTest(TEST_ORDER[0]), mapOf(Exercise.SQUAT to 17, Exercise.JACK to 29, Exercise.PUSHUP to 11),
    )

    /** Steps the clock by hand and captures each pose, to prove the actors really move. */
    @Test fun animations() {
        var key by mutableIntStateOf(0)
        var dead by mutableStateOf(false)
        val look = save.first.look
        compose.mainClock.autoAdvance = false
        compose.setContent {
            BuffUpTheme {
                Column(Modifier.fillMaxSize().background(Palette.Panel)) {
                    Row {
                        HeroActor(look, Modifier.size(90.dp))
                        HeroActor(look, Modifier.size(90.dp), mood = Mood.CHEER)
                        HeroActor(look, Modifier.size(90.dp), attackKey = key)
                        HeroActor(look, Modifier.size(90.dp), hurtKey = key)
                    }
                    Row {
                        MonsterActor("mob_goblin", Modifier.size(90.dp))
                        MonsterActor("mob_imp", Modifier.size(90.dp), flying = true)
                        MonsterActor("mob_orc", Modifier.size(90.dp), hitKey = key)
                        MonsterActor("mob_minotaur", Modifier.size(90.dp), attackKey = key, dead = dead)
                    }
                    // Every weapon standing still and mid-swing: none may be missing from the hand.
                    (1..8).chunked(4).forEach { row ->
                        Row { row.forEach { HeroActor(look.copy(weapon = it), Modifier.size(90.dp), attackKey = key) } }
                    }
                    HeroActor(look, Modifier.size(90.dp), mood = Mood.DOWN)
                }
            }
        }
        compose.mainClock.advanceTimeBy(500)
        captureScreenRoboImage("build/screens/${dir}anim_0.png")
        key = 1
        listOf(90, 90, 120, 400).forEachIndexed { i, ms ->
            compose.mainClock.advanceTimeBy(ms.toLong())
            captureScreenRoboImage("build/screens/${dir}anim_${i + 1}.png")
        }
        dead = true
        compose.mainClock.advanceTimeBy(600)
        captureScreenRoboImage("build/screens/${dir}anim_5.png")
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ScreensTest : ScreensBase("")

/** A compact phone with the system font turned up: the hardest case for fitting text. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f)
class SmallScreensTest : ScreensBase("small/")
