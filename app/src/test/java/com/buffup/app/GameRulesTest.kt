package com.buffup.app

import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattlePhase
import com.buffup.app.game.BattleResult
import com.buffup.app.game.BattleState
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.buy
import com.buffup.app.game.Progression.buyCosmetic
import com.buffup.app.game.Progression.comboWindowMs
import com.buffup.app.game.Progression.dailyBossDone
import com.buffup.app.game.Progression.owns
import com.buffup.app.game.Progression.wear
import com.buffup.app.game.Progression.wearing
import com.buffup.app.game.Progression.canClaim
import com.buffup.app.game.Progression.claimQuest
import com.buffup.app.game.Progression.currentStreak
import com.buffup.app.game.Progression.isUnlocked
import com.buffup.app.game.Progression.maxHp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class GameRulesTest {
    private fun fight(stageId: Int = 1, save: GameSave = GameSave()) =
        BattleState(BattleConfig.from(save, GameData.stage(stageId))).tick(5000, true)

    @Test fun levelCurve() {
        assertEquals(1, Progression.levelFor(0))
        assertEquals(1, Progression.levelFor(79))
        assertEquals(2, Progression.levelFor(80))
        assertEquals(3, Progression.levelFor(240))
        assertEquals(0.5f, Progression.levelProgress(40), 0.001f)
        assertEquals(2, Progression.statLevel(5))
        assertEquals(3, Progression.statLevel(20))
    }

    @Test fun countdownThenFight() {
        val s = BattleState(BattleConfig.from(GameSave(), GameData.stage(1)))
        assertEquals(BattlePhase.COUNTDOWN, s.tick(4999, true).phase)
        assertEquals(BattlePhase.FIGHT, s.tick(5000, true).phase)
        assertEquals(0, s.rep(Exercise.SQUAT, false).totalReps) // reps before GO do not count
    }

    @Test fun typeComboAndPerfectStack() {
        var s = fight() // Couch Slime is Heavy: weak to squats, resists jumping jacks
        s = s.rep(Exercise.PUSHUP, false)
        assertEquals(10, s.lastHit!!.damage)
        s = s.rep(Exercise.SQUAT, false) // super effective x1.5, combo 2 x1.05
        assertEquals(16, s.lastHit!!.damage)
        assertTrue(s.lastHit!!.weak)
        s = s.rep(Exercise.PUSHUP, true) // perfect x1.5, combo 3 x1.10
        assertEquals(17, s.lastHit!!.damage)
        s = s.rep(Exercise.JACK, false) // resisted x0.5, combo 4 x1.15
        assertEquals(6, s.lastHit!!.damage)
        assertTrue(s.lastHit!!.resisted)
        assertEquals(4, s.combo)
    }

    @Test fun everyExerciseIsOneTypesWeaknessAndAnothersResistance() {
        assertEquals(Exercise.entries.toSet(), MonsterType.entries.map { it.weak }.toSet())
        assertEquals(Exercise.entries.toSet(), MonsterType.entries.map { it.resist }.toSet())
        MonsterType.entries.forEach { assertEquals(it, it.partner.partner) }
    }

    @Test fun powerStrikeChargesThenHitsTripleAndStaggers() {
        var s = fight(10) // 550 HP, so it survives
        repeat(BattleConfig.POWER_MAX) { s = s.rep(Exercise.JACK, false) }
        assertTrue(s.powerReady)
        s = s.tick(3000, true)
        val before = s.combo
        s = s.rep(Exercise.JACK, false)
        assertTrue(s.lastHit!!.power)
        assertEquals((10 * Progression.comboMultiplier(before + 1) * 3).roundToInt(), s.lastHit!!.damage)
        assertEquals(0f, s.charge, 0f)
        assertEquals(0, s.power)
        assertEquals(1, s.toResult().powerStrikes)
    }

    @Test fun perfectRepsChargePowerTwiceAsFast() {
        var s = fight(10)
        repeat(BattleConfig.POWER_MAX / 2) { s = s.rep(Exercise.JACK, true) }
        assertTrue(s.powerReady)
    }

    @Test fun shapeShiftersSwapToTheirPartnerType() {
        var s = fight(5) // Sofa Golem: Heavy <-> Flyer
        assertEquals(MonsterType.HEAVY, s.type)
        assertEquals(20, s.shiftInSeconds)
        s = s.rep(Exercise.SQUAT, false).tick(BattleConfig.SHIFT_EVERY_MS / 2, false)
        assertEquals("no shifting while out of frame", MonsterType.HEAVY, s.type)
        repeat(4) { s = s.tick(5000, true).rep(Exercise.SQUAT, false) }
        assertEquals(MonsterType.FLYING, s.type)
        assertEquals(1, s.shifts)
        assertEquals(1.5f, s.multiplier(Exercise.JACK), 0f)
        assertEquals(null, fight(1).shiftInSeconds)
    }

    @Test fun regeneratorsHealOnlyWhenYouStop() {
        var s = fight(7).rep(Exercise.SQUAT, false) // Jelly Legs regenerates
        val hurt = s.monsterHp
        s = s.tick(BattleConfig.REGEN_AFTER_MS, true)
        assertEquals(hurt, s.monsterHp)
        repeat(20) { s = s.tick(100, true) } // two idle seconds: 3% of 240
        assertEquals(hurt + 7, s.monsterHp)
        repeat(600) { s = s.tick(100, false) }
        assertEquals("no healing while out of frame", hurt + 7, s.monsterHp)
        assertTrue(s.copy(heroHp = 9999).tick(60_000, true).monsterHp <= s.config.monster.maxHp)
    }

    @Test fun enragedMonstersChargeFaster() {
        val calm = fight(11) // Frost Slacker enrages
        val angry = calm.copy(monsterHp = calm.config.monster.maxHp / 5)
        assertFalse(calm.enraged)
        assertTrue(angry.enraged)
        assertEquals(calm.tick(1000, true).charge * BattleConfig.ENRAGE_SPEED, angry.tick(1000, true).charge, 0.0001f)
    }

    @Test fun comboDropsAfterWindow() {
        val s = fight().rep(Exercise.PUSHUP, false).rep(Exercise.PUSHUP, false)
        assertEquals(2, s.tick(3900, true).combo)
        assertEquals(0, s.tick(4100, true).combo)
        assertEquals(2, s.tick(4100, true).bestCombo)
    }

    @Test fun monsterAttacksOnlyWhileTracked() {
        val s = fight()
        val interval = s.config.monster.attackIntervalMs
        assertEquals(s.config.heroMaxHp, s.tick(interval * 3, false).heroHp)
        val hit = s.tick(interval, true)
        assertEquals(s.config.heroMaxHp - s.config.monster.attack, hit.heroHp)
        assertEquals(1, hit.monsterAttacks)
    }

    @Test fun repsStaggerTheMonster() {
        val s = fight().tick(4000, true)
        assertTrue(s.rep(Exercise.PUSHUP, false).charge < s.charge)
        assertTrue(s.rep(Exercise.PUSHUP, true).charge < s.rep(Exercise.PUSHUP, false).charge)
    }

    @Test fun winAndLose() {
        var s = fight()
        repeat(10) { s = s.rep(Exercise.SQUAT, false) }
        assertEquals(BattlePhase.WON, s.phase)
        var l = fight()
        repeat(100) { l = l.tick(l.config.monster.attackIntervalMs, true) }
        assertEquals(BattlePhase.LOST, l.phase)
        assertEquals(0, l.heroHp)
        assertFalse(l.toResult().won)
    }

    @Test fun trainingNeverEndsOnItsOwn() {
        var s = BattleState(BattleConfig.from(GameSave(), null)).tick(5000, true)
        repeat(50) { s = s.rep(Exercise.JACK, true).tick(60_000, true) }
        assertEquals(BattlePhase.FIGHT, s.phase)
        assertEquals(BattlePhase.ENDED, s.ended().phase)
        assertTrue(s.ended().toResult().won)
    }

    @Test fun everyStageIsBeatableAtAReasonablePace() {
        // A hero who has roughly kept pace with the map, doing one rep every 2.5 seconds.
        for (stage in GameData.stages) {
            val reps = 12 * stage.id
            val save = GameSave(xp = Progression.xpForLevel(stage.id), statXp = Exercise.entries.associateWith { reps })
            var s = fight(stage.id, save)
            var n = 0
            while (!s.finished && n < 400) {
                s = s.tick(2500, true)
                if (!s.finished) s = s.rep(Exercise.entries[n % 4], false)
                n++
            }
            assertEquals("stage ${stage.id} after $n reps", BattlePhase.WON, s.phase)
            assertTrue("stage ${stage.id} took $n reps", n <= 60)
        }
    }

    private fun win(stageId: Int, hp: Float = 1f, reps: Int = 10) =
        BattleResult(GameData.stage(stageId), true, mapOf(Exercise.SQUAT to reps), 2, 6, hp, 30_000)

    @Test fun winningUnlocksNextStageAndPaysDoubleFirstTime() {
        val (s1, r1) = Progression.applyResult(GameSave(), win(1), 100)
        assertTrue(r1.firstClear)
        assertEquals(3, r1.stars)
        assertEquals(60, r1.goldGained)
        assertEquals(10 * 5 + 2 * 3 + 28, r1.xpGained)
        assertTrue(s1.isUnlocked(2))
        assertFalse(s1.isUnlocked(3))
        val (s2, r2) = Progression.applyResult(s1, win(1, hp = 0.1f), 100)
        assertEquals(30, r2.goldGained)
        assertEquals(3, s2.stageStars[1]) // a worse replay keeps the best stars
        assertEquals(2, s2.battlesWon)
    }

    @Test fun defeatStillEarnsRepXpButNoGold() {
        val lost = BattleResult(GameData.stage(1), false, mapOf(Exercise.PUSHUP to 4), 0, 3, 0f, 20_000)
        val (s, r) = Progression.applyResult(GameSave(), lost, 100)
        assertEquals(20, r.xpGained)
        assertEquals(0, r.goldGained)
        assertFalse(s.isUnlocked(2))
        assertEquals(4, s.totalReps[Exercise.PUSHUP])
    }

    @Test fun streaks() {
        var (s, r) = Progression.applyResult(GameSave(), win(1), 100)
        assertEquals(1, s.streak); assertTrue(r.streakExtended)
        Progression.applyResult(s, win(1), 100).let { s = it.first; assertFalse(it.second.streakExtended) }
        assertEquals(1, s.streak)
        s = Progression.applyResult(s, win(1), 101).first
        assertEquals(2, s.streak)
        assertEquals(2, s.currentStreak(102))
        assertEquals(0, s.currentStreak(103))
        s = Progression.applyResult(s, win(1), 104).first
        assertEquals(1, s.streak)
        assertEquals(2, s.bestStreak)
    }

    @Test fun questsTrackAndClaimOnce() {
        val quests = Progression.dailyQuests(100, 1)
        val repQuest = quests.first { it.id == Progression.QUEST_REPS }
        val wins = quests.first { it.id == Progression.QUEST_WINS }
        val r = BattleResult(GameData.stage(1), true, mapOf(repQuest.exercise!! to repQuest.target), 0, 2, 1f, 1000)
        var s = Progression.applyResult(GameSave(), r, 100).first
        assertTrue(s.canClaim(repQuest))
        assertFalse(s.canClaim(wins))
        val gold = s.gold
        s = s.claimQuest(repQuest).claimQuest(repQuest)
        assertEquals(gold + repQuest.rewardGold, s.gold)
        // A new day resets progress and claims.
        s = Progression.applyResult(s, r.copy(reps = emptyMap()), 101).first
        assertFalse(s.canClaim(repQuest))
        assertEquals(1, s.questProgress[Progression.QUEST_WINS])
    }

    @Test fun relics() {
        val charm = GameData.relics.first { it.id == GameData.RELIC_CHARM }
        assertEquals(GameSave(gold = 10), GameSave(gold = 10).buy(charm))
        val s = GameSave(gold = 250).buy(charm).buy(charm)
        assertEquals(50, s.gold)
        assertEquals(140, s.maxHp())
    }

    @Test fun dailyBossPaysOncePerDayAndLeavesTheMapAlone() {
        val boss = GameData.dailyBoss(100, 3)
        assertEquals(boss, GameData.dailyBoss(100, 3))
        assertTrue(boss.isDaily)
        val r = BattleResult(boss, true, mapOf(Exercise.SQUAT to 10), 0, 5, 1f, 30_000)
        val (s1, r1) = Progression.applyResult(GameSave(), r, 100)
        assertEquals(boss.goldReward, r1.goldGained)
        assertTrue(s1.dailyBossDone(100))
        assertTrue(s1.stageStars.isEmpty())
        assertEquals(0, Progression.applyResult(s1, r, 100).second.goldGained)
        assertFalse(s1.dailyBossDone(101))
    }

    @Test fun cosmeticsUnlockByGoldLevelAndBoss() {
        fun item(id: String) = GameData.cosmetics.first { it.id == id }
        val fresh = GameSave(gold = 100)
        assertTrue(fresh.owns(item("o_tank")))
        assertFalse(fresh.owns(item("a_bandana")))
        val capped = fresh.buyCosmetic(item("a_bandana"))
        assertEquals(40, capped.gold)
        assertEquals(item("a_bandana").index, capped.look.accessory) // bought items are put on
        assertEquals(capped, capped.buyCosmetic(item("o_leather"))) // too expensive
        assertEquals(fresh, fresh.wear(item("o_armor"))) // locked items cannot be worn

        val (afterBoss, summary) = Progression.applyResult(fresh, win(5), 100)
        assertTrue(item("o_armor") in summary.newItems)
        assertTrue(item("a_helm") in summary.newItems)
        assertTrue(afterBoss.wear(item("o_armor")).wearing(item("o_armor")))
    }

    @Test fun weaponsGiveTheirPerk() {
        val plain = GameSave()
        val gloves = plain.copy(look = HeroLook(weapon = 1))
        assertEquals(11, gloves.baseDamage(Exercise.PUSHUP))
        assertEquals(10, gloves.baseDamage(Exercise.SQUAT))
        assertEquals(plain.comboWindowMs() + 500, plain.copy(look = HeroLook(weapon = GameData.WEAPON_SWORD)).comboWindowMs())
    }
}
