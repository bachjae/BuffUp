package com.buffup.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import com.buffup.app.ui.components.Mood
import com.buffup.app.ui.components.MonsterActor
import com.buffup.app.ui.components.HeroActor
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattleResult
import com.buffup.app.game.BattleState
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Progression
import com.buffup.app.pose.Joint
import com.buffup.app.pose.PoseFrame
import com.buffup.app.pose.Pt
import com.buffup.app.pose.SkeletonOverlay
import com.buffup.app.ui.screens.BattleHud
import com.buffup.app.ui.screens.MainTabs
import com.buffup.app.ui.screens.OnboardingScreen
import com.buffup.app.ui.screens.ResultScreen
import com.buffup.app.ui.screens.StageDialog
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
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val today = 20_000L
    private val save = Progression.applyResult(
        GameSave(
            heroName = "Jae", onboarded = true, xp = 520, gold = 340,
            statXp = mapOf(Exercise.PUSHUP to 48, Exercise.SQUAT to 90, Exercise.SITUP to 12, Exercise.JACK to 30),
            totalReps = mapOf(Exercise.PUSHUP to 48, Exercise.SQUAT to 90, Exercise.SITUP to 12, Exercise.JACK to 30),
            stageStars = mapOf(1 to 3, 2 to 3, 3 to 2, 4 to 1), relics = setOf(GameData.RELIC_BOOTS),
            look = HeroLook(body = 1, skin = 1, hair = 1, hairColor = 3, outfit = 4, accessory = 1, weapon = 2),
            streak = 3, bestStreak = 5, lastActiveDay = today - 1, battlesWon = 6, bestCombo = 9,
        ),
        BattleResult(GameData.stage(5), true, mapOf(Exercise.SQUAT to 14, Exercise.PUSHUP to 6), 3, 7, 0.5f, 60_000, powerStrikes = 2), today,
    )

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent { BuffUpTheme { Box(Modifier.fillMaxSize().background(Palette.Bg)) { content() } } }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }

    private fun tabs(tab: Int) = shot("tab$tab") {
        MainTabs(save.first, today, tab, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun onboarding() = shot("onboarding") { OnboardingScreen { _, _ -> } }
    @Test fun home() = tabs(0)
    @Test fun adventure() = tabs(1)
    @Test fun hero() = tabs(2)
    @Test fun shop() = tabs(3)

    @Test fun stageDialog() = shot("stage_dialog") { StageDialog(save.first, GameData.stage(6), {}) {} }

    @Test fun bossDialog() = shot("boss_dialog") { StageDialog(save.first, GameData.stage(10), {}) {} }

    @Test fun wardrobe() = shot("wardrobe") { WardrobeScreen(save.first.copy(look = save.first.look.copy(outfit = 3)), {}, {}, {}, {}) }

    @Test fun victory() = shot("victory") {
        ResultScreen(save.second, save.first, GameData.stage(6), {}, {}, {})
    }

    @Test fun defeat() {
        val lost = Progression.applyResult(save.first, BattleResult(GameData.stage(6), false, mapOf(Exercise.JACK to 9), 0, 4, 0f, 40_000), today)
        shot("defeat") { ResultScreen(lost.second, lost.first, null, {}, {}, {}) }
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

    private fun battle(name: String, state: BattleState, tracking: Boolean = true) = shot(name) {
        Box(Modifier.fillMaxSize().background(Color(0xFF4A5560)))
        if (tracking) SkeletonOverlay(squatPose(), false, Palette.Cyan, Modifier.fillMaxSize())
        BattleHud(save.first.look, state, Exercise.SQUAT, 0.8f, tracking, {}, {}, {}, {}, {})
    }

    private fun fighting(): BattleState {
        var s = BattleState(BattleConfig.from(save.first, GameData.stage(10))).tick(5000, true)
        repeat(7) { s = s.rep(Exercise.PUSHUP, it == 5).tick(2400, true) }
        // Past the 20 second mark, so the boss has shifted once and power is charged.
        return s.tick(4000, true).rep(Exercise.SQUAT, false).rep(Exercise.SQUAT, true)
    }

    @Test fun battleCountdown() = battle("battle_countdown", BattleState(BattleConfig.from(save.first, GameData.stage(10))).tick(1500, true))
    @Test fun battleFight() = battle("battle_fight", fighting())
    @Test fun battleLostTracking() = battle("battle_no_tracking", fighting(), tracking = false)
    @Test fun battlePaused() = battle("battle_paused", fighting().paused())
    @Test fun training() = battle("battle_training", BattleState(BattleConfig.from(save.first, null)).tick(5000, true).rep(Exercise.SQUAT, false))

    /** Steps the clock by hand and captures each pose, to prove the actors really move. */
    @Test fun animations() {
        var key by mutableIntStateOf(0)
        var dead by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            BuffUpTheme {
                Column(Modifier.fillMaxSize().background(Palette.Panel)) {
                    Row {
                        HeroActor(save.first.look, Modifier.size(100.dp))
                        HeroActor(save.first.look, Modifier.size(100.dp), mood = Mood.CHEER)
                        HeroActor(save.first.look, Modifier.size(100.dp), attackKey = key)
                        HeroActor(save.first.look, Modifier.size(100.dp), hurtKey = key)
                    }
                    Row {
                        MonsterActor("mob_goblin", Modifier.size(100.dp))
                        MonsterActor("mob_imp", Modifier.size(100.dp), flying = true)
                        MonsterActor("mob_orc", Modifier.size(100.dp), hitKey = key)
                        MonsterActor("mob_minotaur", Modifier.size(100.dp), attackKey = key, dead = dead)
                    }
                    HeroActor(save.first.look, Modifier.size(100.dp), mood = Mood.DOWN)
                }
            }
        }
        compose.mainClock.advanceTimeBy(500)
        captureScreenRoboImage("build/screens/anim_0.png")
        key = 1
        listOf(90, 90, 120, 400).forEachIndexed { i, ms ->
            compose.mainClock.advanceTimeBy(ms.toLong())
            captureScreenRoboImage("build/screens/anim_${i + 1}.png")
        }
        dead = true
        compose.mainClock.advanceTimeBy(600)
        captureScreenRoboImage("build/screens/anim_5.png")
    }
}
