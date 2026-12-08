package com.buffup.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Drives the real activity from a fresh install: onboarding, the home screen, a briefing, a
 * fight that is abandoned at the camera prompt, its result, and every tab. The screens are
 * rendered one by one elsewhere; this proves they are wired together.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class AppFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** Labels sometimes carry padding spaces or sit inside a longer line, so match loosely. */
    private fun shows(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun await(text: String) = compose.waitUntil(10_000) { shows(text) }

    private fun tap(text: String) {
        await(text)
        compose.onAllNodesWithText(text).onFirst().performClick()
        compose.waitForIdle()
    }

    @Test fun aNewPlayerCanGetFromInstallToAFightAndBack() {
        // Onboarding: welcome, how to play, hero, then the level. Picking a preset changes the
        // button; going back to the test changes it again.
        tap("LET'S GO")
        tap("GOT IT")
        tap("NEXT")
        tap("Fairly active")
        await("START ADVENTURE")
        tap("Take the fitness test")
        tap("START THE TEST")

        // The test opens straight away. There is no camera to grant here, so leave it: the
        // player is let in anyway, with a reminder to come back to the test.
        await("Camera needed")
        tap("BACK")
        await("FIND YOUR LEVEL")
        await("Snooze Pigeon")

        // The briefing lists the lineup; the fight stops at the camera prompt too, and backing
        // out of it lands on the result.
        tap("BATTLE")
        await("LINEUP")
        await("Couch Blob")
        // Home has its own FIGHT button under the briefing; press the briefing's.
        compose.onAllNodesWithText("FIGHT").onLast().performClick()
        compose.waitForIdle()
        await("Camera needed")
        tap("BACK")
        await("DEFEATED")
        tap("HOME")

        // Every tab opens.
        tap("MAP")
        await("Sluggard Meadow")
        tap("SHOP")
        await("RELIC SHOP")
        tap("HERO")
        await("CUSTOMIZE")

        // The fitness test can be reached from the hero tab and left again.
        await("TAKE FITNESS TEST")
        compose.onAllNodesWithText("TAKE FITNESS TEST").onFirst().performScrollTo().performClick()
        await("Camera needed")
        tap("BACK")
        await("CUSTOMIZE")

        // The shortcuts on the home screen open their dialogs.
        tap("HOME")
        tap("QUESTS")
        await("DAILY QUESTS")
    }
}
