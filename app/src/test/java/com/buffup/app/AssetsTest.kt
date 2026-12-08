package com.buffup.app

import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.Slot
import com.buffup.app.ui.components.hasArt
import com.buffup.app.ui.components.hasBackdrop
import com.buffup.app.ui.components.Strips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Art is referred to by name, and a wrong name quietly falls back to a placeholder. These tests
 * make sure everything the game can show has real art behind it.
 */
class AssetsTest {
    private val frames = File("src/main/res/drawable-nodpi")

    @Test fun everyMonsterHasAStillAndAnAnimation() {
        val mobs = (1..120).flatMap { id -> GameData.stage(id).waves.map { it.mob } } +
            (0L..20L).flatMap { GameData.dailyBoss(it, 30).waves.map { w -> w.mob } } + GameData.roster
        for (art in mobs.map { it.art }.toSet() + GameData.trainingDummy.art) {
            assertTrue("no image for $art", hasArt(art))
            assertEquals("frames for $art", 10, Strips.all[art]?.frames?.size)
        }
    }

    @Test fun everyIconAndBackdropExists() {
        (GameData.zones.map { it.art } + "scene_town").forEach { assertTrue("no backdrop for $it", hasBackdrop(it)) }
        val names = GameData.relics.map { it.art } + GameData.trophies.map { it.art } +
            Exercise.entries.map { it.art } + MonsterType.entries.map { it.art } +
            (0L..40L).flatMap { Progression.dailyQuests(it, GameSave()) }.map { it.art } +
            listOf("ic_tower", "ic_clock", "ic_dumbbell", "ic_gear", "ic_chest", "ic_skull", "ic_lock")
        names.toSet().forEach { assertTrue("no image for $it", hasArt(it)) }
    }

    /** Every hero class can hold every weapon, with all thirteen frames of its moves. */
    @Test fun everyHeroAndWeaponHasRenderedFrames() {
        for (outfit in GameData.cosmetics(Slot.OUTFIT)) for (weapon in GameData.cosmetics(Slot.WEAPON)) {
            val key = GameData.heroStrip(HeroLook(outfit = outfit.index, weapon = weapon.index))
            val strip = Strips.all[key]
            assertTrue("no frames for ${outfit.name} with ${weapon.name}", strip != null)
            assertEquals(13, strip!!.frames.size)
            repeat(13) { i -> assertTrue("missing hero_${key}_$i", File(frames, "hero_${key}_%02d.webp".format(i)).isFile) }
            assertTrue(strip.height in 0.3f..1f && strip.foot in 0.5f..1f && strip.centerX in 0.2f..0.8f)
        }
        assertEquals(GameData.heroClasses.size, GameData.cosmetics(Slot.OUTFIT).size)
    }
}
