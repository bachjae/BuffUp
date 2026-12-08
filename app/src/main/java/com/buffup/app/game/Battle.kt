package com.buffup.app.game

import com.buffup.app.game.Difficulty.capacity
import com.buffup.app.game.Difficulty.comboWindowMs
import com.buffup.app.game.Difficulty.monsters
import com.buffup.app.game.Difficulty.repDamage
import com.buffup.app.game.Difficulty.stagger
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.perfectMultiplier
import kotlin.math.ceil
import kotlin.math.roundToInt

/** [REST] is the breather between two monsters of the same stage. */
enum class BattlePhase { COUNTDOWN, FIGHT, REST, PAUSED, WON, LOST, ENDED }

/** One landed rep. [effect] is +1 when the move was super effective, -1 when resisted. */
data class Hit(
    val seq: Int,
    val damage: Int,
    val perfect: Boolean,
    val effect: Int,
    val power: Boolean,
    /** Most of the damage was soaked up by a guarded monster's shield. */
    val blocked: Boolean = false,
    /** The rep that finished a dodge, turned straight into a counter attack. */
    val counter: Boolean = false,
    /** The skill a full power meter unleashed: it depends on the move that spent it. */
    val skill: Exercise? = null,
    /** Landed while the monster's guard was broken. */
    val open: Boolean = false,
    /** The bonus for finishing a called combo, not a rep of its own. */
    val bonus: Boolean = false,
    /** The move that landed it; null for a combo bonus. */
    val exercise: Exercise? = null,
) {
    val weak: Boolean get() = effect > 0
    val resisted: Boolean get() = effect < 0
}

/**
 * A big attack being wound up. The hero has [leftMs] to do [need] reps of [dodge]; finishing
 * in time dodges it and turns the last rep into a counter attack. Otherwise it lands hard.
 */
data class Windup(
    val strike: String,
    val dodge: Exercise,
    val need: Int,
    val done: Int = 0,
    val leftMs: Long,
    val totalMs: Long,
) {
    val timeLeft: Float get() = (leftMs.toFloat() / totalMs).coerceIn(0f, 1f)
}

/**
 * What the latest rep changed, so a miscounted one can be taken back exactly: the move it was
 * counted as, and everything it touched besides the rep count.
 */
data class RepUndo(
    val exercise: Exercise,
    val perfect: Boolean,
    /** Damage it dealt, plus a called combo's bonus if it finished one. */
    val damage: Int,
    val healed: Int,
    val power: Int,
    val strike: Boolean,
    val bestCombo: Int,
    val windup: Windup?,
    val counter: Boolean,
    val dodges: Int,
    val stunMs: Long,
    val ward: Boolean,
    val shield: Int,
    val openMs: Long,
    val guardBreaks: Int,
    val call: Call?,
    val callsWon: Int,
)

/** One part of a called combo: [reps] of [move]. */
data class CallStep(val move: Exercise, val reps: Int)

/**
 * A combo the monster dares the hero to pull off in time, such as six squats then six jumping
 * jacks. Finishing it lands a big bonus hit; running out of time costs nothing.
 */
data class Call(
    val steps: List<CallStep>,
    val step: Int = 0,
    val done: Int = 0,
    val leftMs: Long,
    val totalMs: Long,
) {
    val current: CallStep get() = steps[step.coerceAtMost(steps.lastIndex)]
    val timeLeft: Float get() = (leftMs.toFloat() / totalMs).coerceIn(0f, 1f)
}

/** Fixed numbers for one battle, captured from the save when it starts. */
data class BattleConfig(
    val stage: Stage?,
    /** The monsters to beat, in order. Training has a single dummy that never falls. */
    val waves: List<Monster>,
    val heroMaxHp: Int,
    /** Damage of one plain rep of each move. */
    val damage: Map<Exercise, Float>,
    val perfectMultiplier: Float,
    /** How long a combo survives after a rep of each move. */
    val comboWindowMs: Map<Exercise, Long>,
    /** How far one rep of each move knocks back the monster's attack charge. */
    val stagger: Map<Exercise, Float>,
    /** Reps' worth of charge needed before the next rep becomes a power strike. */
    val powerMax: Int = POWER_MAX,
    val powerMultiplier: Float = POWER_MULTIPLIER,
    /** Fraction of max HP a power strike gives back. */
    val powerHeal: Float = 0f,
    /** Fraction of max HP recovered in the breather after each monster. */
    val waveHeal: Float = WAVE_HEAL,
    /** Multiplier on the damage the hero takes. */
    val armor: Float = 1f,
    val countdownMs: Long = 5000,
    /** Reps of each move that make one set for this hero, so timed moments scale to them. */
    val capacity: Map<Exercise, Float> = Difficulty.DEFAULT.mapValues { it.value.toFloat() },
) {
    val training: Boolean get() = stage == null
    val gauntlet: Boolean get() = stage?.isGauntlet == true

    /** How long one rep of [ex] takes this hero at fitness-test pace. */
    fun repMs(ex: Exercise): Long =
        (Difficulty.TEST_SECONDS * 1000f / (capacity[ex] ?: 10f)).toLong().coerceIn(500L, 8000L)

    /** Hits it takes to break the shield of a guarded monster weak to [ex]. */
    fun guardReps(ex: Exercise): Int = ((capacity[ex] ?: 10f) * GUARD_SHARE).roundToInt().coerceIn(3, 12)

    /** Reps of [ex] in one step of a called combo. */
    fun callReps(ex: Exercise): Int = ((capacity[ex] ?: 10f) * CALL_SHARE).roundToInt().coerceIn(3, 10)

    /** Reps of [ex] needed to dodge: about four seconds of work, whatever the move. */
    fun dodgeReps(ex: Exercise): Int = (DODGE_MS.toFloat() / repMs(ex)).roundToInt().coerceIn(2, 5)

    /** Time to dodge: a little faster than test pace, plus a moment to react. */
    fun dodgeWindowMs(ex: Exercise): Long = (dodgeReps(ex) * repMs(ex) * DODGE_PACE).toLong() + REACT_MS

    /** Shield of [monster] when it steps up: none unless it is guarded. */
    fun shieldOf(monster: Monster): Int =
        if (!training && Trait.GUARD in monster.traits) guardReps(monster.weakness) else 0

    /** Length of the breather before wave [next]: longer when the phone has to be moved. */
    fun restMs(next: Int): Long =
        if (waves[next].weakness.floor != waves[next - 1].weakness.floor) REST_MOVE_MS else REST_MS

    companion object {
        const val STAGGER_PERFECT = 1.4f

        const val POWER_MAX = 12
        const val POWER_MULTIPLIER = 2f

        const val SHIFT_EVERY_MS = 20_000L
        /** A regenerator starts healing once the hero has been still this long and the combo has lapsed. */
        const val REGEN_AFTER_MS = 5_000L
        /** Fraction of max HP healed per second while regenerating. */
        const val REGEN_PER_SECOND = 0.015f
        const val ENRAGE_BELOW = 0.3f
        const val ENRAGE_SPEED = 1.4f
        /** Share of damage that gets through a guarded monster's shield. */
        const val GUARD_BLOCK = 0.4f
        /** Shield strength, as a share of one set of the monster's weak move. */
        const val GUARD_SHARE = 0.3f
        /** Damage multiplier while the guard is broken. */
        const val OPEN_MULTIPLIER = 1.5f
        const val OPEN_MIN_MS = 4_000L
        const val OPEN_MAX_MS = 10_000L

        /** A dodge takes about this long at fitness-test pace. */
        const val DODGE_MS = 4_000L
        /** The dodge window allows this many rep-lengths per rep: a bit quicker than a steady pace. */
        const val DODGE_PACE = 1.25f
        const val REACT_MS = 1_000L
        const val COUNTER_MULTIPLIER = 2f
        /** How much harder an undodged attack lands, per attack interval of wind-up. */
        const val WINDUP_CREDIT = 1f

        /** Push-ups: the classic, heaviest blow. */
        const val STRIKE_BONUS = 1.25f
        /** Squats: a lighter hit that stuns the monster, cancelling a wind-up. */
        const val STOMP_SHARE = 0.75f
        const val STUN_MS = 5_000L
        /** Sit-ups: share of max HP healed. */
        const val BLAST_HEAL = 0.12f

        /** Time in the fight between called combos. */
        const val CALL_EVERY_MS = 30_000L
        const val CALL_SHARE = 0.25f
        const val CALL_PACE = 1.3f
        const val CALL_GRACE_MS = 2_000L
        /** A finished called combo takes this share of the monster's max HP. */
        const val CALL_BONUS = 0.1f

        const val WAVE_HEAL = 0.15f
        const val REST_MS = 7_000L
        const val REST_MOVE_MS = 12_000L

        fun from(save: GameSave, stage: Stage?): BattleConfig {
            val weapon = save.look.weapon
            return BattleConfig(
                stage = stage,
                waves = stage?.let { save.monsters(it) } ?: listOf(GameData.trainingDummy),
                heroMaxHp = save.maxHp(),
                damage = Exercise.entries.associateWith { save.repDamage(it) },
                perfectMultiplier = save.perfectMultiplier(),
                comboWindowMs = Exercise.entries.associateWith { save.comboWindowMs(it) },
                stagger = Exercise.entries.associateWith { save.stagger(it) },
                powerMax = if (GameData.RELIC_DRUM in save.relics) 9 else POWER_MAX,
                powerMultiplier = if (weapon == GameData.WEAPON_FLAIL) 2.5f else POWER_MULTIPLIER,
                powerHeal = if (weapon == GameData.WEAPON_SCYTHE) 0.05f else 0f,
                waveHeal = if (GameData.RELIC_WIND in save.relics) WAVE_HEAL * 2 else WAVE_HEAL,
                armor = if (GameData.RELIC_BRACER in save.relics) 0.8f else 1f,
                capacity = Exercise.entries.associateWith { save.capacity(it) },
            )
        }
    }
}

/**
 * Immutable battle snapshot. Reps come in through [rep], time through [tick]; both return the
 * next snapshot so the rules stay testable without a camera or a clock.
 */
data class BattleState(
    val config: BattleConfig,
    val phase: BattlePhase = BattlePhase.COUNTDOWN,
    val countdownMs: Long = config.countdownMs,
    /** Index of the monster being fought. */
    val wave: Int = 0,
    val monsterHp: Int = config.waves[0].maxHp,
    val heroHp: Int = config.heroMaxHp,
    val charge: Float = 0f,
    val combo: Int = 0,
    val bestCombo: Int = 0,
    val sinceLastRepMs: Long = 0,
    /** How long the current combo lasts, set by the move of the last rep. */
    val comboWindowMs: Long = 0,
    val reps: Map<Exercise, Int> = emptyMap(),
    val perfects: Int = 0,
    val totalDamage: Int = 0,
    val elapsedMs: Long = 0,
    val lastHit: Hit? = null,
    val monsterAttacks: Int = 0,
    /** The monster's current type. Shape-shifters change it mid-fight. */
    val type: MonsterType = config.waves[0].type,
    val shifts: Int = 0,
    val sinceShiftMs: Long = 0,
    val power: Int = 0,
    val powerStrikes: Int = 0,
    /** Healing not yet large enough to add a whole hit point. */
    val regenCarry: Float = 0f,
    val kills: Int = 0,
    /** Time left in the breather between monsters. */
    val restMs: Long = 0,
    /** The phase to return to when a pause ends. */
    val pausedFrom: BattlePhase = BattlePhase.FIGHT,
    /** The latest rep, kept so a miscount can be taken back once. Null when there is none. */
    val undo: RepUndo? = null,
    /** The big attack being wound up, if any. */
    val windup: Windup? = null,
    val dodges: Int = 0,
    /** Time left before a stunned monster can act again. */
    val stunMs: Long = 0,
    /** A ward that will block the next attack completely. */
    val ward: Boolean = false,
    val wardBlocks: Int = 0,
    /** Hits left on a guarded monster's shield; 0 when it has none or it is broken. */
    val shield: Int = config.shieldOf(config.waves[0]),
    /** Time left while a broken guard leaves the monster open. */
    val openMs: Long = 0,
    val guardBreaks: Int = 0,
    val call: Call? = null,
    val sinceCallMs: Long = 0,
    val calls: Int = 0,
    val callsWon: Int = 0,
    val callsMissed: Int = 0,
) {
    val monster: Monster get() = config.waves[wave]
    private val traits get() = monster.traits

    val waveCount: Int get() = config.waves.size
    val totalReps: Int get() = reps.values.sum()
    val finished: Boolean
        get() = phase == BattlePhase.WON || phase == BattlePhase.LOST || phase == BattlePhase.ENDED
    val monsterHpFraction: Float
        get() = if (config.training) 1f else monsterHp.toFloat() / monster.maxHp
    val heroHpFraction: Float get() = heroHp.toFloat() / config.heroMaxHp
    /** 1 right after a rep, 0 when the combo is about to drop. */
    val comboTimeLeft: Float
        get() = if (combo == 0 || comboWindowMs == 0L) 0f
        else (1f - sinceLastRepMs.toFloat() / comboWindowMs).coerceIn(0f, 1f)
    val powerReady: Boolean get() = power >= config.powerMax
    val enraged: Boolean
        get() = !config.training && Trait.ENRAGE in traits && monsterHpFraction < BattleConfig.ENRAGE_BELOW
    val regenerating: Boolean
        get() = !config.training && Trait.REGEN in traits && phase == BattlePhase.FIGHT &&
            sinceLastRepMs > maxOf(BattleConfig.REGEN_AFTER_MS, comboWindowMs) && monsterHp < monster.maxHp
    /** True while a guarded monster's shield is up. */
    val guarding: Boolean get() = shield > 0
    /** True while a broken guard leaves the monster open to bigger hits. */
    val open: Boolean get() = openMs > 0
    val stunned: Boolean get() = stunMs > 0
    /** True right after a rep, so a miscount can be taken back once. */
    val undoable: Boolean get() = undo != null
    val shieldMax: Int get() = config.shieldOf(monster)
    /** Seconds until a shape-shifter changes type, or null if it never does. */
    val shiftInSeconds: Int?
        get() = if (config.training || Trait.SHIFTER !in traits) null
        else ((BattleConfig.SHIFT_EVERY_MS - sinceShiftMs + 999) / 1000).toInt()

    /** How well a move works right now: 1.5 super effective, 0.5 resisted, 1 otherwise. */
    fun multiplier(exercise: Exercise): Float = if (config.training) 1f else type.multiplier(exercise)

    /** Roughly how many more reps of [exercise] the current monster will take. */
    fun repsToGo(exercise: Exercise): Int {
        val perRep = (config.damage[exercise] ?: 10f) * multiplier(exercise) * Progression.comboMultiplier(combo + 1)
        return ceil(monsterHp / perRep.coerceAtLeast(0.1f)).toInt().coerceAtLeast(1)
    }

    /** Advances time. The monster only acts while the player is actually in frame. */
    fun tick(dtMs: Long, tracking: Boolean): BattleState = when (phase) {
        BattlePhase.COUNTDOWN -> {
            val left = countdownMs - dtMs
            if (left <= 0) copy(phase = BattlePhase.FIGHT, countdownMs = 0) else copy(countdownMs = left)
        }
        BattlePhase.REST -> {
            val left = restMs - dtMs
            // The combo clock stands still during the breather, so a streak survives it.
            if (left <= 0) copy(phase = BattlePhase.FIGHT, restMs = 0, sinceLastRepMs = 0)
            else copy(restMs = left, elapsedMs = elapsedMs + dtMs)
        }
        BattlePhase.FIGHT -> {
            val since = sinceLastRepMs + dtMs
            var next = copy(
                elapsedMs = elapsedMs + dtMs,
                sinceLastRepMs = since,
                combo = if (since > comboWindowMs) 0 else combo,
            )
            if (!config.training && tracking) next = next.monsterTurn(dtMs)
            next
        }
        else -> this
    }

    private fun monsterTurn(dtMs: Long): BattleState {
        var next = this

        if (Trait.SHIFTER in traits) {
            val t = sinceShiftMs + dtMs
            next = if (t >= BattleConfig.SHIFT_EVERY_MS) {
                next.copy(type = type.partner, shifts = shifts + 1, sinceShiftMs = t - BattleConfig.SHIFT_EVERY_MS)
            } else next.copy(sinceShiftMs = t)
        }

        if (next.regenerating) {
            val heal = regenCarry + monster.maxHp * BattleConfig.REGEN_PER_SECOND * dtMs / 1000f
            val whole = heal.toInt()
            next = next.copy(
                monsterHp = (monsterHp + whole).coerceAtMost(monster.maxHp),
                regenCarry = heal - whole,
            )
        }

        if (openMs > 0) {
            val left = (openMs - dtMs).coerceAtLeast(0)
            // The monster gets its guard back up once the opening passes.
            next = next.copy(openMs = left, shield = if (left == 0L) shieldMax else shield)
        }

        next = next.callTurn(dtMs)

        if (stunMs > 0) return next.copy(stunMs = (stunMs - dtMs).coerceAtLeast(0))

        val windup = next.windup
        if (windup != null) {
            val left = windup.leftMs - dtMs
            return if (left > 0) next.copy(windup = windup.copy(leftMs = left)) else next.copy(windup = null).landed(windup)
        }

        val speed = if (enraged) BattleConfig.ENRAGE_SPEED else 1f
        val charged = charge + speed * dtMs / monster.attackIntervalMs
        return if (charged >= 1f) {
            // The attack is telegraphed rather than landing at once: the hero gets a chance to dodge.
            val dodge = type.dodge
            val window = config.dodgeWindowMs(dodge)
            next.copy(
                charge = 0f,
                windup = Windup(type.strike, dodge, config.dodgeReps(dodge), leftMs = window, totalMs = window),
            )
        } else next.copy(charge = charged)
    }

    /**
     * A wound-up attack that was not dodged. It hits harder than a plain attack used to, by as
     * much as the wind-up delayed it, so a hero who never dodges takes the same damage overall.
     */
    private fun landed(windup: Windup): BattleState {
        if (ward) return copy(ward = false, wardBlocks = wardBlocks + 1)
        val scale = 1f + windup.totalMs.toFloat() / monster.attackIntervalMs * BattleConfig.WINDUP_CREDIT
        val hp = (heroHp - (monster.attack * config.armor * scale).roundToInt().coerceAtLeast(1)).coerceAtLeast(0)
        return copy(
            heroHp = hp,
            monsterAttacks = monsterAttacks + 1,
            phase = if (hp == 0) BattlePhase.LOST else BattlePhase.FIGHT,
        )
    }

    /** Runs the clock on a called combo, and calls a new one every so often. */
    private fun callTurn(dtMs: Long): BattleState {
        val call = call
        if (call != null) {
            val left = call.leftMs - dtMs
            return if (left > 0) copy(call = call.copy(leftMs = left))
            else copy(call = null, callsMissed = callsMissed + 1, sinceCallMs = 0)
        }
        val since = sinceCallMs + dtMs
        if (since < BattleConfig.CALL_EVERY_MS || windup != null) return copy(sinceCallMs = since)
        // Standing fights mix the two standing moves, alternating which comes first; floor fights
        // ask for a burst of the move that works, so nobody has to roll over.
        val steps = if (type.weak.floor) listOf(type.weak)
        else listOf(Exercise.SQUAT, Exercise.JACK).let { if (calls % 2 == 0) it else it.reversed() }
        val plan = steps.map { CallStep(it, config.callReps(it)) }
        val time = plan.sumOf { (it.reps * config.repMs(it.move) * BattleConfig.CALL_PACE).toLong() } + BattleConfig.CALL_GRACE_MS
        return copy(call = Call(plan, leftMs = time, totalMs = time), calls = calls + 1, sinceCallMs = 0)
    }

    fun rep(exercise: Exercise, perfect: Boolean): BattleState {
        if (phase != BattlePhase.FIGHT) return this
        val newCombo = combo + 1
        val strike = powerReady
        val skill = exercise.takeIf { strike }
        val mult = multiplier(exercise)

        // Dodging: the last rep of the called move dodges the wind-up and counters.
        var windup = windup
        var counter = false
        if (windup != null && exercise == windup.dodge) {
            windup = windup.copy(done = windup.done + 1)
            if (windup.done >= windup.need) { counter = true; windup = null }
        }
        // A squat skill stomps the ground and stuns the monster out of its wind-up.
        if (skill == Exercise.SQUAT && !config.training) windup = null

        // A skill smashes straight through a guard; otherwise each hit chips the shield.
        val blocked = guarding && !strike
        val shieldLeft = when {
            !guarding -> shield
            strike -> 0
            else -> (shield - if (perfect) 2 else 1).coerceAtLeast(0)
        }
        val broke = guarding && shieldLeft == 0
        val opened = open && !blocked

        var dmg = (config.damage[exercise] ?: 10f) * Progression.comboMultiplier(newCombo) * mult
        if (perfect) dmg *= config.perfectMultiplier
        if (strike) dmg *= config.powerMultiplier * when (skill) {
            Exercise.PUSHUP -> BattleConfig.STRIKE_BONUS
            Exercise.SQUAT -> BattleConfig.STOMP_SHARE
            else -> 1f
        }
        if (counter) dmg *= BattleConfig.COUNTER_MULTIPLIER
        if (blocked) dmg *= BattleConfig.GUARD_BLOCK
        if (opened) dmg *= BattleConfig.OPEN_MULTIPLIER
        val damage = dmg.roundToInt().coerceAtLeast(1)
        val hp = if (config.training) monsterHp else (monsterHp - damage).coerceAtLeast(0)
        val base = config.stagger[exercise] ?: 0.2f
        val stagger = when {
            strike -> 1f
            perfect -> base * BattleConfig.STAGGER_PERFECT
            else -> base
        }
        val healShare = (if (strike) config.powerHeal else 0f) + (if (skill == Exercise.SITUP) BattleConfig.BLAST_HEAL else 0f)
        val healed = (config.heroMaxHp * healShare).roundToInt()
        val openFor = (config.guardReps(monster.weakness) * config.repMs(monster.weakness))
            .coerceIn(BattleConfig.OPEN_MIN_MS, BattleConfig.OPEN_MAX_MS)
        var next = copy(
            monsterHp = hp,
            heroHp = (heroHp + healed).coerceAtMost(config.heroMaxHp),
            combo = newCombo,
            bestCombo = maxOf(bestCombo, newCombo),
            sinceLastRepMs = 0,
            comboWindowMs = config.comboWindowMs[exercise] ?: Progression.BASE_COMBO_WINDOW_MS,
            reps = reps + (exercise to (reps[exercise] ?: 0) + 1),
            perfects = perfects + if (perfect) 1 else 0,
            totalDamage = totalDamage + damage,
            charge = (charge - stagger).coerceAtLeast(0f),
            power = if (strike) 0 else (power + 1).coerceAtMost(config.powerMax),
            powerStrikes = powerStrikes + if (strike) 1 else 0,
            regenCarry = 0f,
            undo = RepUndo(
                exercise = exercise, perfect = perfect, damage = damage, healed = (heroHp + healed).coerceAtMost(config.heroMaxHp) - heroHp,
                power = power, strike = strike, bestCombo = bestCombo, windup = this.windup, counter = counter,
                dodges = dodges, stunMs = stunMs, ward = ward, shield = shield, openMs = openMs,
                guardBreaks = guardBreaks, call = call, callsWon = callsWon,
            ),
            lastHit = Hit(
                seq = (lastHit?.seq ?: 0) + 1,
                damage = damage,
                perfect = perfect,
                effect = if (mult > 1f) 1 else if (mult < 1f) -1 else 0,
                power = strike,
                blocked = blocked,
                counter = counter,
                skill = skill,
                open = opened,
                exercise = exercise,
            ),
            windup = windup,
            dodges = dodges + if (counter) 1 else 0,
            stunMs = if (skill == Exercise.SQUAT && !config.training) BattleConfig.STUN_MS else stunMs,
            ward = ward || skill == Exercise.JACK,
            shield = shieldLeft,
            openMs = if (broke) openFor else openMs,
            guardBreaks = guardBreaks + if (broke) 1 else 0,
        )
        if (hp > 0) next = next.advanceCall(exercise)
        return if (next.monsterHp == 0 && !config.training) next.afterKill() else next
    }

    /** Counts a rep toward a called combo, landing the bonus hit when the last one is in. */
    private fun advanceCall(exercise: Exercise): BattleState {
        val call = call ?: return this
        if (exercise != call.current.move) return this
        val done = call.done + 1
        if (done < call.current.reps) return copy(call = call.copy(done = done))
        if (call.step < call.steps.lastIndex) return copy(call = call.copy(step = call.step + 1, done = 0))
        val bonus = (monster.maxHp * BattleConfig.CALL_BONUS).roundToInt().coerceAtLeast(1)
        val hp = (monsterHp - bonus).coerceAtLeast(0)
        return copy(
            undo = undo?.copy(damage = undo.damage + (monsterHp - hp)),
            call = null,
            callsWon = callsWon + 1,
            monsterHp = hp,
            totalDamage = totalDamage + bonus,
            lastHit = Hit(seq = (lastHit?.seq ?: 0) + 1, damage = bonus, perfect = false, effect = 0, power = false, bonus = true),
        )
    }

    /** The monster fell: either the stage is won, or the next one steps up after a breather. */
    private fun afterKill(): BattleState {
        if (wave == config.waves.lastIndex) return copy(kills = kills + 1, phase = BattlePhase.WON, undo = null)
        val up = config.waves[wave + 1]
        return copy(
            undo = null,
            kills = kills + 1,
            wave = wave + 1,
            monsterHp = up.maxHp,
            type = up.type,
            charge = 0f,
            sinceShiftMs = 0,
            regenCarry = 0f,
            windup = null,
            stunMs = 0,
            shield = config.shieldOf(up),
            openMs = 0,
            call = null,
            sinceCallMs = 0,
            heroHp = (heroHp + (config.heroMaxHp * config.waveHeal).roundToInt()).coerceAtMost(config.heroMaxHp),
            phase = BattlePhase.REST,
            restMs = config.restMs(wave + 1),
        )
    }

    /**
     * Takes back the last rep when the camera counted one that wasn't done: the count drops by
     * one, and everything the rep did is put back as it was (the monster's health, the power
     * meter, progress on a dodge or a called combo, a skill's effect). Clocks keep running, and
     * the combo breaks. Only the latest rep, once, and never the one that felled a monster.
     */
    fun undoRep(): BattleState {
        val u = undo ?: return this
        val had = reps[u.exercise] ?: 0
        if (phase != BattlePhase.FIGHT || had <= 0) return this
        // Time has passed since the rep: timers that it cleared come back with that time spent.
        val since = sinceLastRepMs
        val windupBack = when {
            u.windup == null -> windup
            windup == null -> u.windup.copy(leftMs = (u.windup.leftMs - since).coerceAtLeast(BattleConfig.REACT_MS))
            else -> windup.copy(done = u.windup.done)
        }
        val callBack = when {
            u.call == null -> call
            call == null -> u.call.copy(leftMs = (u.call.leftMs - since).coerceAtLeast(BattleConfig.CALL_GRACE_MS))
            else -> call.copy(step = u.call.step, done = u.call.done)
        }
        return copy(
            reps = reps + (u.exercise to had - 1),
            perfects = (perfects - if (u.perfect) 1 else 0).coerceAtLeast(0),
            monsterHp = (monsterHp + u.damage).coerceAtMost(monster.maxHp),
            totalDamage = (totalDamage - u.damage).coerceAtLeast(0),
            heroHp = (heroHp - u.healed).coerceAtLeast(1),
            combo = 0,
            bestCombo = u.bestCombo,
            power = u.power,
            powerStrikes = (powerStrikes - if (u.strike) 1 else 0).coerceAtLeast(0),
            windup = windupBack,
            dodges = u.dodges,
            stunMs = if (u.strike && u.exercise == Exercise.SQUAT) (u.stunMs - since).coerceAtLeast(0) else stunMs,
            ward = if (u.strike && u.exercise == Exercise.JACK) u.ward else ward,
            // A guard that was up before the rep goes back up as it was, broken or chipped.
            shield = if (u.shield > 0) u.shield else shield,
            openMs = if (u.shield > 0) u.openMs else openMs,
            guardBreaks = u.guardBreaks,
            call = callBack,
            callsWon = u.callsWon,
            undo = null,
        )
    }

    /** Cuts the breather short. */
    fun skipRest(): BattleState =
        if (phase == BattlePhase.REST) copy(phase = BattlePhase.FIGHT, restMs = 0, sinceLastRepMs = 0) else this

    fun paused(): BattleState = when (phase) {
        BattlePhase.FIGHT -> copy(phase = BattlePhase.PAUSED, pausedFrom = BattlePhase.FIGHT, combo = 0)
        BattlePhase.REST -> copy(phase = BattlePhase.PAUSED, pausedFrom = BattlePhase.REST)
        else -> this
    }

    fun resumed(): BattleState = if (phase == BattlePhase.PAUSED) copy(phase = pausedFrom) else this

    /**
     * Ends a training session, or retreats from a fight. A gauntlet has no way to win, so
     * leaving one simply banks the run.
     */
    fun ended(): BattleState =
        if (finished) this else copy(phase = if (config.training) BattlePhase.ENDED else BattlePhase.LOST)

    fun toResult(): BattleResult = BattleResult(
        stage = config.stage,
        won = phase == BattlePhase.WON || phase == BattlePhase.ENDED,
        reps = reps,
        perfects = perfects,
        bestCombo = bestCombo,
        heroHpFraction = heroHpFraction,
        durationMs = elapsedMs,
        powerStrikes = powerStrikes,
        kills = kills,
        waves = if (config.training) 0 else config.waves.size,
    )
}
