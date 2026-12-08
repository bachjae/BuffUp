package com.buffup.app

import com.buffup.app.game.BattleConfig
import com.buffup.app.game.BattlePhase
import com.buffup.app.game.BattleResult
import com.buffup.app.game.BattleState
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Difficulty.capacity
import com.buffup.app.game.Difficulty.comboWindowMs
import com.buffup.app.game.Difficulty.monsters
import com.buffup.app.game.Difficulty.nudged
import com.buffup.app.game.Difficulty.repDamage
import com.buffup.app.game.Difficulty.targetReps
import com.buffup.app.game.Difficulty.tested
import com.buffup.app.game.Exercise
import com.buffup.app.game.FitnessTest
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Mob
import com.buffup.app.game.MonsterType
import com.buffup.app.game.Progression
import com.buffup.app.game.Slot
import com.buffup.app.game.Daily.claimLoot
import com.buffup.app.game.LogEntry
import com.buffup.app.game.LiftSet
import com.buffup.app.game.Lift
import com.buffup.app.game.Gym.trend
import com.buffup.app.game.Gym.lastSets
import com.buffup.app.game.Gym
import com.buffup.app.game.Daily.withWork
import com.buffup.app.game.Daily.withGoal
import com.buffup.app.game.Daily.goalMet
import com.buffup.app.game.Daily.frozenThrough
import com.buffup.app.game.Daily.currentStreak
import com.buffup.app.game.Daily.lootReady
import com.buffup.app.game.Progression.buy
import com.buffup.app.game.Progression.buyCosmetic
import com.buffup.app.game.Progression.calibrated
import com.buffup.app.game.Progression.canClaim
import com.buffup.app.game.Progression.claimQuest
import com.buffup.app.game.Progression.claimTrophy
import com.buffup.app.game.Progression.dailyBossDone
import com.buffup.app.game.Progression.gauntletUnlocked
import com.buffup.app.game.Progression.isUnlocked
import com.buffup.app.game.Progression.level
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.migrated
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.owns
import com.buffup.app.game.Progression.statCap
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Progression.wear
import com.buffup.app.game.Progression.wearing
import com.buffup.app.game.Stage
import com.buffup.app.game.Trait
import com.buffup.app.game.Wave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.random.Random

class GameRulesTest {
    private fun fight(stageId: Int = 1, save: GameSave = GameSave()) =
        BattleState(BattleConfig.from(save, GameData.stage(stageId))).tick(5000, true)

    /** A one-monster stage, for rules that are about a single trait. */
    private fun duel(type: MonsterType, vararg traits: Trait, effort: Float = 3f, save: GameSave = GameSave()): BattleState {
        val stage = Stage(500, 1, listOf(Wave(Mob("Test", "mob_dummy", type, "", traits.toSet()), effort)), isBoss = false, level = 10)
        return BattleState(BattleConfig.from(save, stage)).tick(5000, true)
    }

    // ---- Levels --------------------------------------------------------------------------

    @Test fun levelCurve() {
        assertEquals(1, Progression.levelFor(0))
        assertEquals(1, Progression.levelFor(119))
        assertEquals(2, Progression.levelFor(120))
        assertEquals(3, Progression.levelFor(360))
        assertEquals(0.5f, Progression.levelProgress(60), 0.001f)
        assertEquals(2, Progression.statLevel(5f))
        assertEquals(3, Progression.statLevel(20f))
    }

    // ---- The story -----------------------------------------------------------------------

    @Test fun theStoryNeverEnds() {
        assertEquals(42, GameData.AUTHORED_STAGES)
        for (id in listOf(43, 49, 100, 700, 5000)) {
            val stage = GameData.stage(id)
            assertEquals(id, stage.id)
            assertEquals(stage, GameData.stage(id)) // the same stage every time it is asked for
            assertEquals(id % 7 == 0, stage.isBoss)
            assertTrue(stage.waves.size in 4..5)
            assertTrue("stages stay a workout, not a marathon", stage.effort < 9f)
        }
        assertEquals("Sluggard Meadow", GameData.zone(1).name)
        assertEquals("Sluggard Meadow II", GameData.zone(7).name)
        assertEquals(GameData.zone(2).art, GameData.zone(8).art)
        assertEquals(GameSave(stageStars = (1..60).associateWith { 1 }).nextStage().id, 61)
    }

    @Test fun stagesGrowAndBossesAreTheBiggest() {
        val story = GameData.stages
        assertTrue(story.first().waves.size == 2)
        assertTrue(story.zipWithNext().filter { !it.first.isBoss && !it.second.isBoss }.all { it.second.effort > it.first.effort })
        for (boss in story.filter { it.isBoss }) {
            assertTrue(boss.waves.last().boss)
            assertTrue(boss.waves.last().effort > boss.waves.first().effort * 1.5f)
            assertTrue(Trait.SHIFTER in boss.mob.traits)
        }
    }

    @Test fun thePhoneMovesAtMostOncePerStage() {
        for (id in 1..200) {
            val floor = GameData.stage(id).waves.map { it.mob.weakness.floor }
            assertTrue("stage $id switches posture ${floor.zipWithNext().count { it.first != it.second }} times",
                floor.zipWithNext().count { it.first != it.second } <= 1)
        }
    }

    // ---- Fitness-scaled difficulty --------------------------------------------------------

    @Test fun aSetIsTheSameWorkForEveryHero() {
        val beginner = GameSave().calibrated(Difficulty.preset(Difficulty.Preset.BEGINNER))
        val athlete = GameSave().calibrated(Difficulty.preset(Difficulty.Preset.ATHLETE))
        val stage = GameData.stage(10)
        // The athlete is asked for about three times the reps of the beginner...
        val ratio = athlete.targetReps(stage).toFloat() / beginner.targetReps(stage)
        assertEquals(3f, ratio, 0.35f)
        // ...which is the same share of what each can do. (Stage 1, where no stat growth is assumed.)
        val first = GameData.stage(1)
        for (save in listOf(beginner, athlete)) {
            val wave = first.waves.first()
            val monster = save.monsters(first).first()
            val repsWithWeakMove = monster.maxHp / (save.repDamage(wave.mob.weakness) * 1.5f)
            assertEquals(wave.effort * 1.2f, repsWithWeakMove / save.capacity(wave.mob.weakness), 0.15f)
        }
    }

    @Test fun movesYouCanDoFewerOfHitHarder() {
        val save = GameSave() // defaults: 8 push-ups, 12 squats, 10 sit-ups, 20 jacks in 30 seconds
        assertTrue(save.repDamage(Exercise.PUSHUP) > save.repDamage(Exercise.SQUAT))
        assertTrue(save.repDamage(Exercise.SQUAT) > save.repDamage(Exercise.JACK))
        // A full set of any move deals the same damage.
        val perSet = Exercise.entries.map { save.repDamage(it) * save.capacity(it) }
        perSet.forEach { assertEquals(perSet.first(), it, 0.01f) }
        // Slow moves get a longer combo window than quick ones.
        assertTrue(save.comboWindowMs(Exercise.PUSHUP) > save.comboWindowMs(Exercise.JACK))
    }

    @Test fun testResultsFillInSkippedMoves() {
        assertEquals(Difficulty.DEFAULT, Difficulty.complete(emptyMap()))
        val full = Difficulty.complete(mapOf(Exercise.PUSHUP to 16, Exercise.SQUAT to 0))
        assertEquals(16, full[Exercise.PUSHUP])
        assertEquals(24, full[Exercise.SQUAT]) // twice the default, like the push-ups
        assertEquals(40, full[Exercise.JACK])
        val save = GameSave(rating = 2f).calibrated(full)
        assertTrue(save.calibrated)
        assertEquals(1f, save.rating, 0f) // a fresh test resets the drift
        assertEquals(16, save.tested(Exercise.PUSHUP))
    }

    @Test fun fitnessTestCountsOnlyWhileTheClockRuns() {
        var t = FitnessTest(Exercise.SQUAT)
        assertEquals(0, t.rep().reps)
        t = t.started().rep().tick(FitnessTest.COUNTDOWN_MS)
        assertEquals(FitnessTest.Phase.ACTIVE, t.phase)
        assertEquals(0, t.reps)
        repeat(12) { t = t.rep().tick(1000) }
        assertEquals(12, t.reps)
        t = t.tick(FitnessTest.ACTIVE_MS)
        assertEquals(FitnessTest.Phase.DONE, t.phase)
        assertEquals(12, t.rep().reps)
    }

    @Test fun ratingFollowsHowFightsGo() {
        val save = GameSave()
        fun after(won: Boolean, hp: Float, stageId: Int = 1, reps: Int = 10) = Progression.applyResult(
            save, BattleResult(GameData.stage(stageId), won, mapOf(Exercise.SQUAT to reps), 0, 5, hp, 30_000), 100,
        ).first.rating
        assertTrue(after(true, 0.9f) > 1f)
        assertEquals(1f, after(true, 0.4f), 0f)
        assertTrue(after(true, 0.1f) < 1f)
        assertTrue(after(false, 0f) < after(true, 0.1f))
        assertEquals("walking away at once changes nothing", 1f, after(false, 1f, reps = 1), 0f)
        // Replaying an old stage for stars does not make the game harder.
        val later = save.copy(stageStars = mapOf(1 to 1, 2 to 1))
        val replay = BattleResult(GameData.stage(1), true, mapOf(Exercise.SQUAT to 10), 0, 5, 1f, 30_000)
        assertEquals(1f, Progression.applyResult(later, replay, 100).first.rating, 0f)
        assertTrue(save.nudged(harder = true).rating > 1f)
        assertTrue(save.copy(rating = Difficulty.MIN_RATING).nudged(harder = false).rating >= Difficulty.MIN_RATING)
    }

    // ---- Battle --------------------------------------------------------------------------

    @Test fun countdownThenFight() {
        val s = BattleState(BattleConfig.from(GameSave(), GameData.stage(1)))
        assertEquals(BattlePhase.COUNTDOWN, s.tick(4999, true).phase)
        assertEquals(BattlePhase.FIGHT, s.tick(5000, true).phase)
        assertEquals(0, s.rep(Exercise.SQUAT, false).totalReps) // reps before GO do not count
    }

    @Test fun typeComboAndPerfectStack() {
        var s = duel(MonsterType.HEAVY) // weak to squats, resists jumping jacks
        val squat = s.config.damage.getValue(Exercise.SQUAT)
        val jack = s.config.damage.getValue(Exercise.JACK)
        s = s.rep(Exercise.SQUAT, false) // super effective x1.5
        assertEquals((squat * 1.5f).roundToInt(), s.lastHit!!.damage)
        assertTrue(s.lastHit!!.weak)
        s = s.rep(Exercise.SQUAT, true) // perfect x1.5, combo 2 x1.03
        assertEquals((squat * 1.5f * 1.5f * 1.03f).roundToInt(), s.lastHit!!.damage)
        s = s.rep(Exercise.JACK, false) // resisted x0.5, combo 3 x1.06
        assertEquals((jack * 0.5f * 1.06f).roundToInt(), s.lastHit!!.damage)
        assertTrue(s.lastHit!!.resisted)
        assertEquals(3, s.combo)
    }

    @Test fun everyExerciseIsOneTypesWeaknessAndAnothersResistance() {
        assertEquals(Exercise.entries.toSet(), MonsterType.entries.map { it.weak }.toSet())
        assertEquals(Exercise.entries.toSet(), MonsterType.entries.map { it.resist }.toSet())
        MonsterType.entries.forEach {
            assertEquals(it, it.partner.partner)
            assertEquals("partners share a posture", it.weak.floor, it.partner.weak.floor)
        }
    }

    @Test fun monstersComeOneAfterAnotherWithABreather() {
        var s = fight(3) // three monsters
        assertEquals(3, s.waveCount)
        val first = s.monster
        s = s.copy(heroHp = 50)
        while (s.wave == 0) s = s.rep(first.weakness, false)
        assertEquals(BattlePhase.REST, s.phase)
        assertEquals(1, s.kills)
        assertEquals(s.monster.maxHp, s.monsterHp)
        assertEquals(50 + (s.config.heroMaxHp * BattleConfig.WAVE_HEAL).roundToInt(), s.heroHp)
        val combo = s.combo
        // Reps during the breather do nothing, the monster does not attack, and the combo waits.
        val resting = s.rep(s.monster.weakness, false).tick(BattleConfig.REST_MS - 1, true)
        assertEquals(BattlePhase.REST, resting.phase)
        assertEquals(s.heroHp, resting.heroHp)
        assertEquals(s.monsterHp, resting.monsterHp)
        s = resting.tick(1, true)
        assertEquals(BattlePhase.FIGHT, s.phase)
        assertEquals(combo, s.tick(1000, true).combo)
        assertEquals(BattlePhase.FIGHT, fight(3).let { var x = it; while (x.wave == 0) x = x.rep(first.weakness, false); x.skipRest() }.phase)
        // Beating the last monster wins the stage.
        while (!s.finished) s = if (s.phase == BattlePhase.REST) s.skipRest() else s.rep(s.monster.weakness, true)
        assertEquals(BattlePhase.WON, s.phase)
        assertEquals(3, s.toResult().kills)
    }

    @Test fun theBreatherIsLongerWhenThePhoneHasToMove() {
        val config = BattleConfig.from(GameSave(), GameData.stage(5)) // imp, sheep (standing), then boar (floor)
        assertEquals(BattleConfig.REST_MS, config.restMs(1))
        assertEquals(BattleConfig.REST_MOVE_MS, config.restMs(2))
    }

    @Test fun pausingABreatherResumesTheBreather() {
        var s = fight(3)
        while (s.wave == 0) s = s.rep(s.monster.weakness, false)
        val paused = s.paused()
        assertEquals(BattlePhase.PAUSED, paused.phase)
        assertEquals(s.restMs, paused.tick(60_000, true).restMs)
        assertEquals(BattlePhase.REST, paused.resumed().phase)
        assertEquals(BattlePhase.FIGHT, fight(3).paused().resumed().phase)
    }

    @Test fun powerStrikeChargesThenHitsDoubleAndStaggers() {
        var s = duel(MonsterType.ARMORED, effort = 20f)
        repeat(BattleConfig.POWER_MAX) { s = s.rep(Exercise.JACK, false) }
        assertTrue(s.powerReady)
        s = s.tick(3000, true)
        val before = s.combo
        s = s.rep(Exercise.JACK, false)
        assertTrue(s.lastHit!!.power)
        assertEquals(Exercise.JACK, s.lastHit!!.skill)
        assertEquals((s.config.damage.getValue(Exercise.JACK) * Progression.comboMultiplier(before + 1) * 2).roundToInt(), s.lastHit!!.damage)
        assertEquals(0f, s.charge, 0f)
        assertEquals(0, s.power)
        assertEquals(1, s.toResult().powerStrikes)
    }

    @Test fun perfectRepsDoNotRushThePowerStrike() {
        var s = duel(MonsterType.ARMORED, effort = 20f)
        repeat(BattleConfig.POWER_MAX - 1) { s = s.rep(Exercise.JACK, true) }
        assertFalse(s.powerReady)
    }

    @Test fun shapeShiftersSwapToTheirPartnerType() {
        var s = duel(MonsterType.HEAVY, Trait.SHIFTER, effort = 30f)
        assertEquals(20, s.shiftInSeconds)
        s = s.rep(Exercise.SQUAT, false).tick(BattleConfig.SHIFT_EVERY_MS / 2, false)
        assertEquals("no shifting while out of frame", MonsterType.HEAVY, s.type)
        repeat(4) { s = s.copy(heroHp = 9999).tick(5000, true).rep(Exercise.SQUAT, false) }
        assertEquals(MonsterType.FLYING, s.type)
        assertEquals(1, s.shifts)
        assertEquals(1.5f, s.multiplier(Exercise.JACK), 0f)
        assertEquals(null, duel(MonsterType.HEAVY).shiftInSeconds)
    }

    @Test fun regeneratorsHealOnlyWhenYouStop() {
        var s = duel(MonsterType.HEAVY, Trait.REGEN, effort = 10f)
        repeat(30) { s = s.rep(Exercise.SQUAT, false) }
        val hurt = s.monsterHp
        val wait = maxOf(BattleConfig.REGEN_AFTER_MS, s.comboWindowMs)
        s = s.copy(heroHp = 9999).tick(wait, true)
        assertEquals(hurt, s.monsterHp)
        repeat(20) { s = s.tick(100, true) } // two idle seconds: 3% of its health
        assertEquals(hurt + (s.monster.maxHp * 0.03f).toInt(), s.monsterHp)
        val healed = s.monsterHp
        repeat(600) { s = s.tick(100, false) }
        assertEquals("no healing while out of frame", healed, s.monsterHp)
        assertTrue(s.copy(heroHp = 99_999).tick(600_000, true).monsterHp <= s.monster.maxHp)
    }

    @Test fun enragedMonstersChargeFaster() {
        val calm = duel(MonsterType.FLYING, Trait.ENRAGE)
        val angry = calm.copy(monsterHp = calm.monster.maxHp / 5)
        assertFalse(calm.enraged)
        assertTrue(angry.enraged)
        assertEquals(calm.tick(1000, true).charge * BattleConfig.ENRAGE_SPEED, angry.tick(1000, true).charge, 0.0001f)
    }

    @Test fun guardedMonstersBlockUntilTheShieldBreaksThenOpenUp() {
        var s = duel(MonsterType.HEAVY, Trait.GUARD, effort = 20f).copy(heroHp = 99_999)
        val open = duel(MonsterType.HEAVY, effort = 20f)
        assertTrue(s.guarding)
        assertEquals(s.config.guardReps(Exercise.SQUAT), s.shield)
        s = s.rep(Exercise.SQUAT, false)
        assertTrue(s.lastHit!!.blocked)
        assertEquals((open.rep(Exercise.SQUAT, false).lastHit!!.damage * BattleConfig.GUARD_BLOCK).roundToInt(), s.lastHit!!.damage)
        s = s.rep(Exercise.SQUAT, true) // a perfect rep chips two off the shield
        assertEquals(s.shieldMax - 3, s.shield)
        while (s.guarding) s = s.rep(Exercise.SQUAT, false)
        assertEquals(1, s.guardBreaks)
        assertTrue(s.open)
        s = s.rep(Exercise.SQUAT, false)
        assertTrue(s.lastHit!!.open)
        assertFalse(s.lastHit!!.blocked)
        // Once the opening passes, the shield is back at full strength.
        s = s.tick(BattleConfig.OPEN_MAX_MS, true)
        assertFalse(s.open)
        assertEquals(s.shieldMax, s.shield)
        // A skill smashes straight through it.
        val smashed = s.copy(power = s.config.powerMax).rep(Exercise.PUSHUP, false)
        assertFalse(smashed.lastHit!!.blocked)
        assertTrue(smashed.open)
        assertEquals(0, duel(MonsterType.HEAVY).shield)
    }

    @Test fun comboDropsAfterItsWindow() {
        val s = duel(MonsterType.ARMORED).rep(Exercise.PUSHUP, false).rep(Exercise.PUSHUP, false)
        val window = s.config.comboWindowMs.getValue(Exercise.PUSHUP)
        assertEquals(2, s.tick(window - 100, true).combo)
        assertEquals(0, s.tick(window + 100, true).combo)
        assertEquals(2, s.tick(window + 100, true).bestCombo)
    }

    @Test fun monsterAttacksOnlyWhileTracked() {
        val s = fight()
        val interval = s.monster.attackIntervalMs
        assertEquals(s.config.heroMaxHp, s.tick(interval * 3, false).heroHp)
        // A full charge winds up a big attack rather than landing at once.
        val windup = s.tick(interval, true)
        val w = windup.windup!!
        assertEquals(s.type.dodge, w.dodge)
        assertEquals(s.config.heroMaxHp, windup.heroHp)
        val hit = windup.tick(w.leftMs, true)
        assertEquals(null, hit.windup)
        // It lands harder by as much as the wind-up delayed it.
        val scale = 1f + w.totalMs.toFloat() / interval * BattleConfig.WINDUP_CREDIT
        assertEquals(s.config.heroMaxHp - (s.monster.attack * scale).roundToInt(), hit.heroHp)
        assertEquals(1, hit.monsterAttacks)
    }

    @Test fun dodgingAWindupCountersIt() {
        var s = duel(MonsterType.HEAVY, effort = 20f) // a slam: jump out of the way
        s = s.tick(s.monster.attackIntervalMs, true)
        val w = s.windup!!
        assertEquals(Exercise.JACK, w.dodge)
        assertEquals(s.config.dodgeReps(Exercise.JACK), w.need)
        val plain = s.rep(Exercise.JACK, false).copy(windup = null)
        repeat(w.need - 1) { s = s.rep(Exercise.JACK, false) }
        assertEquals(w.need - 1, s.windup!!.done)
        s = s.rep(Exercise.SQUAT, false) // other moves still hit, but do not dodge
        assertEquals(w.need - 1, s.windup!!.done)
        s = s.rep(Exercise.JACK, false)
        assertEquals(null, s.windup)
        assertTrue(s.lastHit!!.counter)
        assertEquals(1, s.dodges)
        assertTrue(s.lastHit!!.damage >= plain.lastHit!!.damage * 2 - 1)
        assertEquals(s.config.heroMaxHp, s.tick(w.totalMs, true).heroHp)
        // On the floor nobody rolls over mid-fight: the hero braces with the move that works.
        assertEquals(Exercise.PUSHUP, MonsterType.ARMORED.dodge)
        assertEquals(Exercise.SQUAT, MonsterType.FLYING.dodge)
    }

    @Test fun dodgeWindowsFitTheHero() {
        val beginner = BattleConfig.from(GameSave().calibrated(Difficulty.preset(Difficulty.Preset.BEGINNER)), GameData.stage(1))
        val athlete = BattleConfig.from(GameSave().calibrated(Difficulty.preset(Difficulty.Preset.ATHLETE)), GameData.stage(1))
        Exercise.entries.forEach {
            assertTrue(beginner.dodgeWindowMs(it) >= athlete.dodgeWindowMs(it))
            // Always a burst: quicker than a steady pace, but never more than test pace.
            val window = beginner.dodgeWindowMs(it) - BattleConfig.REACT_MS
            assertEquals(beginner.dodgeReps(it) * beginner.repMs(it) * BattleConfig.DODGE_PACE, window.toFloat(), 1f)
        }
    }

    @Test fun skillsDependOnTheMoveThatSpendsThePower() {
        val base = duel(MonsterType.HEAVY, effort = 30f).let { it.copy(heroHp = it.config.heroMaxHp / 2) }
        fun spend(ex: Exercise) = base.copy(power = base.config.powerMax).rep(ex, false)
        fun plain(ex: Exercise) = base.rep(ex, false).lastHit!!.damage
        val strike = spend(Exercise.PUSHUP)
        assertEquals(Exercise.PUSHUP, strike.lastHit!!.skill)
        assertEquals(plain(Exercise.PUSHUP) * 2 * BattleConfig.STRIKE_BONUS, strike.lastHit!!.damage.toFloat(), 1.5f)
        // A stomp stuns: no charging and no wind-up while it lasts.
        val stomp = spend(Exercise.SQUAT).copy(windup = null)
        assertTrue(stomp.stunned)
        assertEquals(0f, stomp.tick(BattleConfig.STUN_MS - 100, true).charge, 0f)
        assertNotEquals(0f, stomp.tick(BattleConfig.STUN_MS, true).tick(2000, true).charge)
        val waiting = base.tick(base.monster.attackIntervalMs, true)
        assertEquals(null, waiting.copy(power = base.config.powerMax).rep(Exercise.SQUAT, false).windup)
        // A core blast heals; a storm flurry wards off the next hit completely.
        assertEquals(base.heroHp + (base.config.heroMaxHp * BattleConfig.BLAST_HEAL).roundToInt(), spend(Exercise.SITUP).heroHp)
        val warded = spend(Exercise.JACK)
        assertTrue(warded.ward)
        var t = warded.tick(warded.monster.attackIntervalMs, true)
        t = t.tick(t.windup!!.leftMs, true)
        assertEquals(warded.heroHp, t.heroHp)
        assertFalse(t.ward)
        assertEquals(1, t.wardBlocks)
    }

    @Test fun calledCombosPayOffWhenFinishedInTime() {
        var s = duel(MonsterType.HEAVY, effort = 30f).copy(heroHp = 99_999)
        s = s.copy(sinceCallMs = BattleConfig.CALL_EVERY_MS - 1).tick(1, false)
        assertEquals("only while in frame", null, s.call)
        s = s.tick(1, true)
        val call = s.call!!
        assertEquals(listOf(Exercise.SQUAT, Exercise.JACK), call.steps.map { it.move })
        val before = s.monsterHp
        call.steps.forEach { step -> repeat(step.reps) { s = s.rep(step.move, false) } }
        assertEquals(null, s.call)
        assertEquals(1, s.callsWon)
        assertTrue(s.lastHit!!.bonus)
        assertTrue(before - s.monsterHp > (s.monster.maxHp * BattleConfig.CALL_BONUS).toInt())
        // The next one starts with the other move, and running out of time costs nothing.
        s = s.copy(windup = null, sinceCallMs = BattleConfig.CALL_EVERY_MS).tick(1, true)
        assertEquals(Exercise.JACK, s.call!!.steps.first().move)
        val hp = s.heroHp
        s = s.copy(charge = 0f).tick(s.call!!.leftMs, true)
        assertEquals(null, s.call)
        assertEquals(1, s.callsMissed)
        assertEquals(hp, s.heroHp)
        // Floor fights ask for a burst of the move that works.
        val floor = duel(MonsterType.ARMORED).copy(sinceCallMs = BattleConfig.CALL_EVERY_MS).tick(1, true)
        assertEquals(listOf(Exercise.PUSHUP), floor.call!!.steps.map { it.move })
    }

    @Test fun repsStaggerTheMonster() {
        val s = fight().tick(4000, true)
        assertTrue(s.rep(Exercise.PUSHUP, false).charge < s.charge)
        assertTrue(s.rep(Exercise.PUSHUP, true).charge < s.rep(Exercise.PUSHUP, false).charge)
    }

    @Test fun winAndLose() {
        var s = fight()
        var n = 0
        while (!s.finished && n++ < 500) s = if (s.phase == BattlePhase.REST) s.skipRest() else s.rep(s.monster.weakness, false)
        assertEquals(BattlePhase.WON, s.phase)
        assertTrue(s.toResult().won)
        var l = fight()
        repeat(100) { l = l.tick(l.monster.attackIntervalMs, true) }
        assertEquals(BattlePhase.LOST, l.phase)
        assertEquals(0, l.heroHp)
        assertFalse(l.toResult().won)
        assertEquals(0, l.toResult().kills)
    }

    @Test fun trainingNeverEndsOnItsOwn() {
        var s = BattleState(BattleConfig.from(GameSave(), null)).tick(5000, true)
        repeat(50) { s = s.rep(Exercise.JACK, true).tick(60_000, true) }
        assertEquals(BattlePhase.FIGHT, s.phase)
        assertEquals(BattlePhase.ENDED, s.ended().phase)
        assertTrue(s.ended().toResult().won)
    }

    @Test fun relicsAndWeaponsChangeTheFight() {
        val plain = BattleConfig.from(GameSave(), GameData.stage(1))
        fun with(relic: String) = BattleConfig.from(GameSave(relics = setOf(relic)), GameData.stage(1))
        fun wielding(weapon: Int) = BattleConfig.from(GameSave(look = HeroLook(weapon = weapon)), GameData.stage(1))
        assertEquals(9, with(GameData.RELIC_DRUM).powerMax)
        assertEquals(plain.waveHeal * 2, with(GameData.RELIC_WIND).waveHeal, 0f)
        assertTrue(with(GameData.RELIC_BRACER).armor < 1f)
        assertEquals(2f, with(GameData.RELIC_LENS).perfectMultiplier, 0f)
        assertEquals(plain.damage.getValue(Exercise.PUSHUP) * 1.25f, with(GameData.RELIC_GAUNTLETS).damage.getValue(Exercise.PUSHUP), 0.01f)
        assertEquals(plain.damage.getValue(Exercise.PUSHUP) * 1.1f, wielding(1).damage.getValue(Exercise.PUSHUP), 0.01f)
        assertEquals(plain.damage.getValue(Exercise.SQUAT), wielding(1).damage.getValue(Exercise.SQUAT), 0.01f)
        assertEquals(plain.comboWindowMs.getValue(Exercise.SQUAT) + 500, wielding(GameData.WEAPON_SWORD).comboWindowMs.getValue(Exercise.SQUAT))
        assertEquals(2.5f, wielding(GameData.WEAPON_FLAIL).powerMultiplier, 0f)
        assertEquals(plain.damage.getValue(Exercise.JACK) * 1.05f, wielding(GameData.WEAPON_SABER).damage.getValue(Exercise.JACK), 0.01f)
        // The scythe turns a power strike into a little healing.
        var s = BattleState(wielding(GameData.WEAPON_SCYTHE)).tick(5000, true).let { it.copy(heroHp = 10, power = it.config.powerMax) }
        s = s.rep(Exercise.SQUAT, false)
        assertEquals(10 + (s.config.heroMaxHp * 0.05f).roundToInt(), s.heroHp)
    }

    // ---- A whole playthrough ---------------------------------------------------------------

    /** Plays one fight at [pace], a share of the hero's fitness-test pace, with the weak move. */
    private fun play(save: GameSave, stage: Stage, pace: Float, perfect: Float, rng: Random): BattleState {
        var s = BattleState(BattleConfig.from(save, stage)).tick(5000, true)
        var guard = 0
        while (!s.finished && guard++ < 50_000) {
            if (s.phase == BattlePhase.REST) { s = s.tick(s.restMs, true); continue }
            // Dodge a wound-up attack when one is coming, otherwise keep hitting its weakness.
            val move = s.windup?.dodge ?: s.type.weak
            val interval = (Difficulty.TEST_SECONDS * 1000f / (save.tested(move) * pace)).toLong()
            var waited = 0L
            while (waited < interval && !s.finished) { s = s.tick(100, true); waited += 100 }
            if (s.phase == BattlePhase.FIGHT) s = s.rep(move, rng.nextFloat() < perfect)
        }
        return s
    }

    private class Journey(val save: GameSave, val losses: Int, val tries: Int, val reps: Int, val ms: Long)

    private fun journey(start: GameSave, pace: Float, perfect: Float, upTo: Int): Journey {
        var save = start
        val rng = Random(1)
        var losses = 0; var tries = 0; var reps = 0; var ms = 0L
        while (save.nextStage().id <= upTo && tries < upTo * 4) {
            tries++
            val result = play(save, save.nextStage(), pace, perfect, rng).toResult()
            if (!result.won) losses++
            reps += result.reps.values.sum(); ms += result.durationMs
            save = Progression.applyResult(save, result, 100L + tries).first
        }
        return Journey(save, losses, tries, reps, ms)
    }

    @Test fun aSteadyHeroGetsThroughTheStoryAndIsWorkedHard() {
        val j = journey(GameSave(), pace = 0.6f, perfect = 0.3f, upTo = 60)
        assertEquals("reached the generated zones", 61, j.save.nextStage().id)
        assertTrue("lost ${j.losses} of ${j.tries} fights", j.losses <= j.tries / 5)
        // The complaint this design answers: a boss used to fall in five push-ups.
        assertTrue("only ${j.reps / j.tries} reps a fight", j.reps / j.tries >= 40)
        assertTrue("only ${j.ms / j.tries / 1000}s a fight", j.ms / j.tries >= 180_000)
        assertTrue("rating ran away to ${j.save.rating}", j.save.rating in 0.7f..1.8f)
    }

    @Test fun theFirstFightsAreGentleButNotTrivial() {
        val rng = Random(2)
        val s = play(GameSave(), GameData.stage(1), pace = 0.6f, perfect = 0.2f, rng)
        assertEquals(BattlePhase.WON, s.phase)
        assertTrue("stage 1 took ${s.totalReps} reps", s.totalReps in 10..30)
        assertTrue(s.heroHpFraction > 0.5f)
        val boss = play(GameSave(), GameData.stage(7), pace = 0.6f, perfect = 0.2f, rng)
        assertTrue("the first boss took ${boss.totalReps} reps", boss.totalReps >= 30)
    }

    @Test fun aStrugglingHeroIsEasedOffAndAStrongOneIsPushed() {
        val slow = journey(GameSave(), pace = 0.35f, perfect = 0.1f, upTo = 30)
        assertEquals(31, slow.save.nextStage().id)
        assertTrue(slow.save.rating < 0.8f)
        val strong = journey(GameSave(), pace = 0.9f, perfect = 0.6f, upTo = 30)
        assertEquals(31, strong.save.nextStage().id)
        assertTrue(strong.save.rating > 1.4f)
    }

    @Test fun beginnersAndAthletesHaveTheSameJourney() {
        val beginner = journey(GameSave().calibrated(Difficulty.preset(Difficulty.Preset.BEGINNER)), 0.6f, 0.3f, upTo = 28)
        val athlete = journey(GameSave().calibrated(Difficulty.preset(Difficulty.Preset.ATHLETE)), 0.6f, 0.3f, upTo = 28)
        assertEquals(29, beginner.save.nextStage().id)
        assertEquals(29, athlete.save.nextStage().id)
        assertTrue(athlete.reps > beginner.reps * 2)
        assertTrue("levels ${beginner.save.level()} and ${athlete.save.level()}", kotlin.math.abs(beginner.save.level() - athlete.save.level()) <= 2)
    }

    // ---- Rewards ---------------------------------------------------------------------------

    private fun win(stageId: Int, hp: Float = 1f, reps: Int = 12) =
        BattleResult(GameData.stage(stageId), true, mapOf(Exercise.SQUAT to reps), 2, 6, hp, 30_000)

    @Test fun winningUnlocksNextStageAndPaysDoubleFirstTime() {
        val (s1, r1) = Progression.applyResult(GameSave(), win(1), 100)
        assertTrue(r1.firstClear)
        assertEquals(3, r1.stars)
        assertEquals(52, r1.goldGained)
        // Twelve squats is one full set for an untested hero: 60 XP, plus perfects and the stage.
        assertEquals(60 + 2 * 2 + 26, r1.xpGained)
        assertTrue(s1.isUnlocked(2))
        assertFalse(s1.isUnlocked(3))
        assertEquals(2, s1.monstersDefeated)
        val (s2, r2) = Progression.applyResult(s1, win(1, hp = 0.1f), 100)
        assertEquals(26, r2.goldGained)
        assertEquals(3, s2.stageStars[1]) // a worse replay keeps the best stars
        assertEquals(2, s2.battlesWon)
    }

    @Test fun defeatStillEarnsRepXpButNoGold() {
        val lost = BattleResult(GameData.stage(1), false, mapOf(Exercise.PUSHUP to 4), 0, 3, 0f, 20_000, kills = 1)
        val (s, r) = Progression.applyResult(GameSave(), lost, 100)
        assertEquals(30, r.xpGained) // four of eight push-ups: half a set
        assertEquals(0, r.goldGained)
        assertFalse(s.isUnlocked(2))
        assertEquals(4, s.totalReps[Exercise.PUSHUP])
        assertEquals(1, s.monstersDefeated)
    }

    @Test fun effortNotRepCountEarnsXp() {
        fun xp(save: GameSave) = Progression.applyResult(
            save, BattleResult(GameData.stage(1), false, mapOf(Exercise.JACK to save.tested(Exercise.JACK)), 0, 3, 0f, 20_000), 100,
        ).second.xpGained
        assertEquals(60, xp(GameSave()))
        assertEquals(60, xp(GameSave().calibrated(Difficulty.preset(Difficulty.Preset.ATHLETE))))
    }

    @Test fun trainingCannotBeGroundForPower() {
        val reps = 400 // a very long session against the dummy
        val session = BattleResult(null, true, mapOf(Exercise.PUSHUP to reps), 0, 20, 1f, 600_000)
        val (trained, summary) = Progression.applyResult(GameSave(), session, 100)
        val fought = Progression.applyResult(GameSave(), session.copy(stage = GameData.stage(1), won = false), 100)
        assertTrue("practice pays a fraction of a fight", summary.xpGained * 3 <= fought.second.xpGained)
        // Stats stop at the cap for the hero's place in the story, however long the session.
        assertEquals(GameSave().statCap(), trained.statLevel(Exercise.PUSHUP))
        assertEquals(trained.statLevel(Exercise.PUSHUP), Progression.applyResult(trained, session, 101).first.statLevel(Exercise.PUSHUP))
        val damage = trained.repDamage(Exercise.PUSHUP) / GameSave().repDamage(Exercise.PUSHUP)
        assertTrue("grinding bought ${damage}x damage", damage <= 1.45f)
        // Progress through the story is what raises the cap.
        assertTrue(GameSave(stageStars = (1..20).associateWith { 1 }).statCap() > GameSave().statCap())
        // And a capped stat is never lowered by a later result.
        val ahead = GameSave(statXp = mapOf(Exercise.PUSHUP to 500f))
        assertEquals(500f, Progression.applyResult(ahead, session, 100).first.statXp[Exercise.PUSHUP]!!, 0f)
    }

    /** A day counts toward the streak once its goal is met: here each fight is a full day's work. */
    @Test fun streaks() {
        var (s, r) = Progression.applyResult(GameSave(), win(1, reps = 60), 100)
        assertEquals(1, s.streak); assertTrue(r.streakExtended)
        Progression.applyResult(s, win(1, reps = 60), 100).let { s = it.first; assertFalse(it.second.streakExtended) }
        assertEquals(1, s.streak)
        s = Progression.applyResult(s, win(1, reps = 60), 101).first
        assertEquals(2, s.streak)
        assertEquals(2, s.currentStreak(102))
        assertEquals(0, s.currentStreak(103))
        s = Progression.applyResult(s, win(1, reps = 60), 104).first
        assertEquals(1, s.streak)
        assertEquals(2, s.bestStreak)
        assertEquals(mapOf(100L to 120, 101L to 60, 104L to 60), s.dayLog)
    }

    @Test fun dailyLootOpensOnceAfterTheGoal() {
        val fresh = GameSave()
        assertFalse(fresh.lootReady(100))
        val (done, _) = Progression.applyResult(fresh, win(1, reps = 60), 100)
        assertTrue(done.lootReady(100))
        val opened = done.claimLoot(100)
        assertTrue(opened.gold > done.gold)
        assertFalse(opened.lootReady(100))
        assertEquals(opened, opened.claimLoot(100))
        assertFalse(opened.lootReady(101))
    }

    @Test fun questsTrackAndClaimOnce() {
        val quests = Progression.dailyQuests(100, GameSave())
        assertEquals(3, quests.size)
        assertEquals(quests, Progression.dailyQuests(100, GameSave()))
        val repQuest = quests.first { it.id == Progression.QUEST_REPS }
        val r = BattleResult(GameData.stage(1), true, mapOf(repQuest.exercise!! to repQuest.target), 9, 2, 1f, 1000, powerStrikes = 3)
        var s = Progression.applyResult(GameSave(), r, 100).first
        assertTrue(s.canClaim(repQuest))
        assertEquals(1, s.questProgress[Progression.QUEST_WINS])
        assertEquals(2, s.questProgress[Progression.QUEST_KILLS])
        assertEquals(9, s.questProgress[Progression.QUEST_PERFECT])
        assertEquals(3, s.questProgress[Progression.QUEST_POWER])
        val gold = s.gold
        s = s.claimQuest(repQuest).claimQuest(repQuest)
        assertEquals(gold + repQuest.rewardGold, s.gold)
        // A new day resets progress and claims.
        s = Progression.applyResult(s, r.copy(reps = emptyMap()), 101).first
        assertFalse(s.canClaim(repQuest))
        assertEquals(1, s.questProgress[Progression.QUEST_WINS])
        // Over a month every kind of quest turns up.
        assertEquals(6, (100L..130L).flatMap { Progression.dailyQuests(it, GameSave()) }.map { it.id }.toSet().size)
    }

    @Test fun trophiesAreEarnedOnceAndAnnounced() {
        val first = GameData.trophies.first { it.id == "first_win" }
        assertFalse(GameSave().canClaim(first))
        val (s, summary) = Progression.applyResult(GameSave(), win(1), 100)
        assertTrue(first in summary.newTrophies)
        assertTrue(s.canClaim(first))
        val claimed = s.claimTrophy(first).claimTrophy(first)
        assertEquals(s.gold + first.rewardGold, claimed.gold)
        assertFalse(claimed.canClaim(first))
        assertTrue(Progression.applyResult(claimed, win(1), 100).second.newTrophies.none { it.id == "first_win" })
        assertEquals(GameData.trophies.size, GameData.trophies.map { it.id }.toSet().size)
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
        assertEquals(3, boss.waves.size)
        assertEquals("one posture, so the phone stays put", 1, boss.waves.map { it.mob.weakness.floor }.toSet().size)
        assertNotEquals(GameData.dailyBoss(100, 3).mob, GameData.dailyBoss(101, 3).mob)
        val r = BattleResult(boss, true, mapOf(Exercise.SQUAT to 10), 0, 5, 1f, 30_000)
        val (s1, r1) = Progression.applyResult(GameSave(), r, 100)
        assertEquals(boss.goldReward, r1.goldGained)
        assertTrue(s1.dailyBossDone(100))
        assertTrue(s1.stageStars.isEmpty())
        assertEquals(0, Progression.applyResult(s1, r, 100).second.goldGained)
        assertFalse(s1.dailyBossDone(101))
    }

    @Test fun theGauntletEndsInDefeatButBanksTheRun() {
        assertFalse(GameSave().gauntletUnlocked())
        val save = GameSave(stageStars = (1..7).associateWith { 2 })
        assertTrue(save.gauntletUnlocked())
        val run = GameData.gauntlet(42, 8)
        assertEquals(run, GameData.gauntlet(42, 8))
        assertEquals(GameData.GAUNTLET_WAVES, run.waves.size)
        assertTrue(run.waves.zipWithNext().filter { !it.first.boss && !it.second.boss }.all { it.second.effort >= it.first.effort })
        assertTrue(run.waves[4].boss && run.waves[9].boss)
        // Each block of five keeps one posture.
        run.waves.chunked(5).forEach { block -> assertEquals(1, block.map { it.mob.weakness.floor }.toSet().size) }
        val monsters = save.monsters(run)
        assertTrue(monsters.last().attack > monsters.first().attack)

        val result = BattleResult(run, false, mapOf(Exercise.SQUAT to 60), 5, 12, 0f, 240_000, kills = 6, waves = run.waves.size)
        val (after, summary) = Progression.applyResult(save, result, 100)
        assertEquals(6, after.bestGauntlet)
        assertTrue(summary.newRecord)
        assertTrue(summary.goldGained > 0)
        assertEquals(save.rating, after.rating, 0f)
        assertEquals(save.stageStars, after.stageStars)
        assertTrue(after.history.first().won)
        assertFalse(Progression.applyResult(after, result.copy(kills = 4), 100).second.newRecord)
    }

    @Test fun cosmeticsUnlockByGoldLevelAndBoss() {
        fun item(id: String) = GameData.cosmetics.first { it.id == id }
        val fresh = GameSave(gold = 300)
        // Every hero class is free; weapons are earned.
        GameData.cosmetics(Slot.OUTFIT).forEach { assertTrue(fresh.owns(it)) }
        assertTrue(fresh.owns(item("w_dagger")))
        assertFalse(fresh.owns(item("w_axe")))
        val bought = fresh.buyCosmetic(item("w_axe"))
        assertEquals(50, bought.gold)
        assertEquals(item("w_axe").index, bought.look.weapon) // bought items are put on
        assertEquals(bought, bought.buyCosmetic(item("w_axe"))) // owned already
        assertEquals(fresh, fresh.wear(item("w_saber"))) // locked items cannot be worn

        val boss = GameData.STAGES_PER_ZONE
        val (afterBoss, summary) = Progression.applyResult(fresh.copy(stageStars = (1 until boss).associateWith { 1 }), win(boss), 100)
        assertTrue(item("w_saber") in summary.newItems)
        assertTrue(afterBoss.wear(item("w_saber")).wearing(item("w_saber")))
        assertEquals(GameData.cosmetics.size, GameData.cosmetics.map { it.id }.toSet().size)
    }

    @Test fun oldSavesKeepTheHeroAndRestartTheMap() {
        val old = GameSave(
            onboarded = true, heroName = "Jae", xp = 900, gold = 300,
            stageStars = (1..15).associateWith { 3 }, relics = setOf(GameData.RELIC_CHARM),
            statXp = mapOf(Exercise.SQUAT to 90f), look = HeroLook(outfit = 3),
        )
        val now = old.migrated()
        assertEquals(Progression.SAVE_VERSION, now.version)
        assertEquals(1, now.nextStage().id)
        assertEquals(old.xp, now.xp); assertEquals(old.gold, now.gold); assertEquals(old.relics, now.relics)
        assertEquals(old.statXp, now.statXp)
        // Boss drops won on the old map are still in the wardrobe.
        assertTrue(now.owns(GameData.cosmetics.first { it.id == "o_armor" }))
        assertTrue(now.owns(GameData.cosmetics.first { it.id == "w_staff" }))
        assertFalse(now.calibrated)
        assertEquals(now, now.migrated())
        assertEquals(Progression.SAVE_VERSION, GameSave().migrated().version)
    }

    @Test fun loggedWorkoutsCountTowardTheDayAndSetRecords() {
        val first = Progression.applyLog(
            GameSave(), listOf(LogEntry(Lift.BENCH, listOf(LiftSet(8, 135f), LiftSet(8, 135f), LiftSet(0, 135f)))), 100,
        )
        assertEquals(2f, first.second.sets, 0f) // a set with no reps is not a working set
        assertTrue(first.second.records.isEmpty()) // the first log sets the bar quietly
        assertEquals(135f, first.first.bests[Lift.BENCH]!!.weight, 0f)
        assertEquals(1, first.first.workouts.size)
        assertTrue(first.first.statXp[Exercise.PUSHUP]!! > 0f)

        val second = Progression.applyLog(
            first.first,
            listOf(
                LogEntry(Lift.BENCH, listOf(LiftSet(5, 155f), LiftSet(5, 155f))),
                LogEntry(Lift.PLANK, listOf(LiftSet(seconds = 90))),
                LogEntry(Lift.RUN, listOf(LiftSet(seconds = 30 * 60, distance = 3f))),
            ),
            100,
        )
        assertEquals(2f + 2f + 6f, second.second.sets, 0.001f)
        assertEquals(listOf("Bench press" to "Est. 1RM: 181 lb"), second.second.records)
        assertTrue(second.first.goalMet(100))
        assertTrue(second.second.goalMet)
        assertEquals(1, second.first.streak)
        assertEquals(second.first.lootReady(100), true)
        // A hold counts for at most two sets and a run for at most eight, however long.
        assertEquals(2f, Gym.effort(LogEntry(Lift.PLANK, listOf(LiftSet(seconds = 600)))), 0f)
        assertEquals(8f, Gym.effort(LogEntry(Lift.RUN, listOf(LiftSet(seconds = 5 * 3600)))), 0f)
        // Prefill comes from the last time.
        assertEquals(listOf(LiftSet(5, 155f), LiftSet(5, 155f)), second.first.lastSets(Lift.BENCH))
        assertEquals(listOf(100L to Gym.epley(155f, 5)), second.first.trend(Lift.BENCH).takeLast(1))
    }

    @Test fun customMovesKeepTheirOwnRecordsAndPrefill() {
        val kickback = com.buffup.app.game.CustomLift("Cable kickback", com.buffup.app.game.LiftKind.WEIGHT, Exercise.PUSHUP)
        val first = Progression.applyLog(
            GameSave(draftLog = listOf(LogEntry(Lift.BENCH, listOf(LiftSet(8, 135f, done = false))))),
            listOf(LogEntry(Lift.CUSTOM, listOf(LiftSet(12, 20f, done = false)), kickback)), 100,
        )
        assertEquals(1f, first.second.sets, 0f)
        assertEquals(null, first.first.draftLog) // finishing clears the session in progress
        assertTrue(first.first.bests.isEmpty())
        assertEquals(20f, first.first.customBests[Gym.customKey("cable kickback")]!!.weight, 0f)
        assertEquals(listOf(LiftSet(12, 20f)), first.first.lastSets(Gym.customKey("Cable Kickback ")))

        val second = Progression.applyLog(first.first, listOf(LogEntry(Lift.CUSTOM, listOf(LiftSet(10, 25f)), kickback)), 101)
        assertEquals("Cable kickback", second.second.records.single().first)
        assertEquals(2, second.first.trend(Gym.customKey("Cable kickback")).size)
        // Custom moves are not mistaken for the camera's push-ups.
        assertEquals(first.first.totalReps, second.first.totalReps)
    }

    @Test fun editingAPastWorkoutRedoesRecordsButKeepsExperience() {
        val a = Progression.applyLog(GameSave(), listOf(LogEntry(Lift.BENCH, listOf(LiftSet(5, 135f)))), 100).first
        val typo = Progression.applyLog(a, listOf(LogEntry(Lift.BENCH, listOf(LiftSet(5, 1350f)))), 101).first
        assertEquals(1350f, typo.bests[Lift.BENCH]!!.weight, 0f)

        val fixed = Gym.editWorkout(typo, 0, listOf(LogEntry(Lift.BENCH, listOf(LiftSet(5, 155f)))))
        assertEquals(155f, fixed.bests[Lift.BENCH]!!.weight, 0f)
        assertEquals(typo.xp, fixed.xp)
        assertEquals(2, fixed.workouts.size)

        val deleted = Gym.editWorkout(fixed, 0, emptyList())
        assertEquals(1, deleted.workouts.size)
        assertEquals(135f, deleted.bests[Lift.BENCH]!!.weight, 0f)
        assertEquals(deleted, Gym.editWorkout(deleted, 5, emptyList())) // a stale index changes nothing
    }

    @Test fun savesFromBeforeTicksReadAsDone() {
        val old = """{"workouts":[{"day":5,"entries":[{"lift":"BENCH","sets":[{"reps":5,"weight":100.0}]}]}]}"""
        val save = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(GameSave.serializer(), old)
        assertTrue(save.workouts.single().entries.single().sets.single().done)
        assertEquals(90, save.restSeconds)
    }

    @Test fun anEmptyLogChangesNothing() {
        val save = GameSave(gold = 10)
        val (after, summary) = Progression.applyLog(save, listOf(LogEntry(Lift.SQUAT, listOf(LiftSet(0, 225f)))), 100)
        assertEquals(0f, summary.sets, 0f)
        assertEquals(save.gold, after.gold)
        assertTrue(after.workouts.isEmpty())
    }

    @Test fun freezesCoverMissedDays() {
        var s = GameSave(streak = 6, lastActiveDay = 99, freezes = 0)
        s = s.withWork(100, 10f)
        assertEquals(7, s.streak)
        assertEquals(1, s.freezes) // one earned every seven days
        val skipped = s.frozenThrough(102)
        assertEquals(0, skipped.freezes)
        assertEquals(1, skipped.freezeNotice)
        assertEquals(7, skipped.currentStreak(102))
        assertEquals(0, s.frozenThrough(104).currentStreak(104)) // two days missed, one freeze
    }

    @Test fun aMiscountedRepCanBeTakenBackOnce() {
        val fight = BattleState(BattleConfig.from(GameSave(), GameData.stage(1))).tick(5000, true)
        val ex = fight.type.weak
        val hit = fight.rep(ex, false)
        val undone = hit.undoRep()
        assertEquals(0, undone.totalReps)
        assertEquals(fight.monsterHp, undone.monsterHp)
        assertEquals(undone, undone.undoRep()) // only the latest rep, once
        assertEquals(fight, fight.undoRep()) // nothing to take back
        assertEquals(1, undone.rep(ex, false).totalReps)
    }

    // ---- Second overhaul -------------------------------------------------------------------

    @Test fun takingBackARepUndoesThatMoveEvenAfterSwitching() {
        val fight = duel(MonsterType.ARMORED)
        val pushed = fight.rep(Exercise.PUSHUP, true)
        // The camera has since moved on to squats; the rep taken back is still the push-up.
        val undone = pushed.tick(200, true).undoRep()
        assertEquals(0, undone.reps[Exercise.PUSHUP])
        assertEquals(null, undone.reps[Exercise.SQUAT])
        assertEquals(0, undone.perfects)
        assertEquals(fight.monsterHp, undone.monsterHp)
        assertEquals(0, undone.totalDamage)
    }

    @Test fun takingBackARepUndoesItsDodgeProgressAndSkill() {
        val s = fight()
        val windup = s.tick(s.monster.attackIntervalMs, true)
        val w = windup.windup!!
        val dodging = windup.rep(w.dodge, false)
        assertEquals(1, dodging.windup!!.done)
        assertEquals(0, dodging.undoRep().windup!!.done)

        // A power strike taken back gives the full meter back rather than wasting it.
        val ready = fight().copy(power = BattleConfig.POWER_MAX)
        val strike = ready.rep(Exercise.SQUAT, false)
        assertEquals(1, strike.powerStrikes)
        val back = strike.undoRep()
        assertEquals(0, back.powerStrikes)
        assertTrue(back.powerReady)
        assertEquals(ready.stunMs, back.stunMs)
    }

    @Test fun loweringTheGoalPastTodaysWorkCountsTheDay() {
        val day = 200L
        val s = GameSave(goalSets = 8, streak = 3, lastActiveDay = day - 1).withWork(day, 5f)
        assertEquals(day - 1, s.lastActiveDay) // 5 of 8: not yet
        val lowered = s.withGoal(4, day)
        assertTrue(lowered.goalMet(day))
        assertEquals(day, lowered.lastActiveDay)
        assertEquals(4, lowered.streak)
        assertEquals("the streak survives midnight", 4, lowered.currentStreak(day + 1))
        // Raising it again changes nothing already earned, and setting it twice counts once.
        assertEquals(4, lowered.withGoal(8, day).withGoal(4, day).streak)
    }

    @Test fun oneMiscountedTestMoveIsPulledInLine() {
        val full = Difficulty.complete(mapOf(Exercise.PUSHUP to 8, Exercise.SQUAT to 12, Exercise.SITUP to 10, Exercise.JACK to 2))
        assertTrue("a jack test the camera mostly missed", full.getValue(Exercise.JACK) >= 6)
        // Real differences between moves are kept.
        val strong = Difficulty.complete(mapOf(Exercise.PUSHUP to 30, Exercise.SQUAT to 30, Exercise.SITUP to 20, Exercise.JACK to 40))
        assertEquals(30, strong[Exercise.PUSHUP])
        assertEquals(40, strong[Exercise.JACK])
    }

    @Test fun cardioChartsOneMeasure() {
        val run = { d: Float, s: Int -> LogEntry(Lift.RUN, listOf(LiftSet(seconds = s, distance = d))) }
        val save = GameSave(workouts = listOf(
            com.buffup.app.game.WorkoutLog(3, listOf(run(3.1f, 1800))),
            com.buffup.app.game.WorkoutLog(2, listOf(run(0f, 2400))),
            com.buffup.app.game.WorkoutLog(1, listOf(run(2.5f, 1500))),
        ))
        assertEquals(listOf(1L to 2.5f, 3L to 3.1f), save.trend(Lift.RUN))
        val timed = GameSave(workouts = listOf(com.buffup.app.game.WorkoutLog(1, listOf(run(0f, 1800)))))
        assertEquals(listOf(1L to 30f), timed.trend(Lift.RUN))
    }
}
