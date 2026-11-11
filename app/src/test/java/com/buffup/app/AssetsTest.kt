package com.buffup.app

import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.Slot
import com.buffup.app.ui.components.hasArt
import com.buffup.app.ui.components.hasStrip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/**
 * Art is referred to by name, and a wrong name quietly falls back to a placeholder. These tests
 * make sure everything the game can show has real art behind it.
 */
class AssetsTest {
    private val hero = File("src/main/assets/hero")
    private val frame = 160

    @Test fun everyMonsterHasAStillAndAnAnimation() {
        val mobs = (1..120).flatMap { id -> GameData.stage(id).waves.map { it.mob } } +
            (0L..20L).flatMap { GameData.dailyBoss(it, 30).waves.map { w -> w.mob } } + GameData.roster
        for (art in mobs.map { it.art }.toSet() + GameData.trainingDummy.art) {
            assertTrue("no image for $art", hasArt(art))
            assertTrue("no animation for $art", hasStrip(art))
        }
    }

    @Test fun everyIconAndBackdropExists() {
        val names = GameData.zones.map { it.art } + GameData.relics.map { it.art } + GameData.trophies.map { it.art } +
            Exercise.entries.map { it.art } + MonsterType.entries.map { it.art } +
            (0L..40L).flatMap { Progression.dailyQuests(it, GameSave()) }.map { it.art } +
            listOf("scene_town", "ic_tower", "ic_clock", "ic_dumbbell", "ic_gear", "ic_chest", "ic_skull", "ic_lock")
        names.toSet().forEach { assertTrue("no image for $it", hasArt(it)) }
    }

    @Test fun everyWardrobeChoiceHasItsLayer() {
        fun need(name: String) = assertTrue("missing hero layer $name", File(hero, "$name.png").isFile)
        repeat(HeroLook.BODIES) { b ->
            repeat(HeroLook.SKINS) { need("body_${b}_$it") }
            GameData.cosmetics(Slot.OUTFIT).forEach { need("outfit_${b}_${it.index}") }
        }
        repeat(HeroLook.HAIR_STYLES - 1) { h -> repeat(HeroLook.HAIR_COLORS) { need("hair_${h}_$it") } }
        GameData.cosmetics(Slot.ACCESSORY).filter { it.index > 0 }.forEach { need("hat_${it.index}") }
        GameData.cosmetics(Slot.WEAPON).filter { it.index > 0 }.forEach {
            need("weapon_${it.index}_front")
            need("weapon_${it.index}_behind")
        }
        assertEquals(GameData.hairNames.size, HeroLook.HAIR_STYLES)
    }

    /** Opaque pixels of a weapon, front and behind layers together, in one animation frame. */
    private fun weaponPixels(index: Int, frameIndex: Int): Int = listOf("front", "behind").sumOf { part ->
        val img = ImageIO.read(File(hero, "weapon_${index}_$part.png"))
        var count = 0
        for (y in 0 until frame) for (x in frameIndex * frame until (frameIndex + 1) * frame) {
            if ((img.getRGB(x, y) ushr 24) > 0) count++
        }
        count
    }

    /** A hero holding a mace must be seen holding a mace: every weapon is drawn when standing still. */
    @Test fun everyWeaponIsVisibleInTheHerosHand() {
        for (weapon in GameData.cosmetics(Slot.WEAPON).filter { it.index > 0 }) {
            assertTrue("${weapon.name} is invisible while standing", weaponPixels(weapon.index, 0) > 20)
            // The staff is swung with the casting frames, every other weapon with the slash.
            val attack = if (weapon.index == GameData.WEAPON_STAFF) 15..21 else 9..14
            assertTrue("${weapon.name} vanishes mid-attack", attack.count { weaponPixels(weapon.index, it) > 20 } >= attack.count() - 1)
        }
    }
}
