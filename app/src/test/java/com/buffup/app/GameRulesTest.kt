package com.buffup.app

import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattlePhase
import com.buffup.app.game.BattleResult
import com.buffup.app.game.BattleState
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.buy
import com.buffup.app.game.Progression.canClaim
import com.buffup.app.game.Progression.claimQuest
import com.buffup.app.game.Progression.currentStreak
import com.buffup.app.game.Progression.isUnlocked
import com.buffup.app.game.Progression.maxHp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test fun weaknessComboAndPerfectStack() {
        var s = fight()
        s = s.rep(Exercise.PUSHUP, false)
        assertEquals(10, s.lastHit!!.damage)
        s = s.rep(Exercise.SQUAT, false) // weakness x1.5, combo 2 x1.05
        assertEquals(16, s.lastHit!!.damage)
        assertTrue(s.lastHit!!.weak)
        s = s.rep(Exercise.PUSHUP, true) // perfect x1.5, combo 3 x1.10
        assertEquals(17, s.lastHit!!.damage)
        assertEquals(3, s.combo)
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
        BattleResult(stageId, true, mapOf(Exercise.SQUAT to reps), 2, 6, hp, 30_000)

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
        val lost = BattleResult(1, false, mapOf(Exercise.PUSHUP to 4), 0, 3, 0f, 20_000)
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
        val r = BattleResult(1, true, mapOf(repQuest.exercise!! to repQuest.target), 0, 2, 1f, 1000)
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
}
