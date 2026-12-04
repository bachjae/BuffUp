package com.buffup.app.game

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
    /** Half the damage was soaked up by a guarded monster. */
    val blocked: Boolean = false,
) {
    val weak: Boolean get() = effect > 0
    val resisted: Boolean get() = effect < 0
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
) {
    val training: Boolean get() = stage == null
    val gauntlet: Boolean get() = stage?.isGauntlet == true

    /** Length of the breather before wave [next]: longer when the phone has to be moved. */
    fun restMs(next: Int): Long =
        if (waves[next].weakness.floor != waves[next - 1].weakness.floor) REST_MOVE_MS else REST_MS

    companion object {
        const val STAGGER_PERFECT = 1.4f

        const val POWER_MAX = 8
        const val POWER_MULTIPLIER = 3f

        const val SHIFT_EVERY_MS = 20_000L
        /** A regenerator starts healing once the hero has been still this long and the combo has lapsed. */
        const val REGEN_AFTER_MS = 5_000L
        /** Fraction of max HP healed per second while regenerating. */
        const val REGEN_PER_SECOND = 0.015f
        const val ENRAGE_BELOW = 0.3f
        const val ENRAGE_SPEED = 1.4f
        /** Combo a guarded monster has to be hit with before it stops blocking. */
        const val GUARD_COMBO = 4
        const val GUARD_BLOCK = 0.5f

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
                powerMax = if (GameData.RELIC_DRUM in save.relics) 6 else POWER_MAX,
                powerMultiplier = if (weapon == GameData.WEAPON_FLAIL) 4f else POWER_MULTIPLIER,
                powerHeal = if (weapon == GameData.WEAPON_SCYTHE) 0.05f else 0f,
                waveHeal = if (GameData.RELIC_WIND in save.relics) WAVE_HEAL * 2 else WAVE_HEAL,
                armor = if (GameData.RELIC_BRACER in save.relics) 0.8f else 1f,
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
    /** True right after a rep, so a miscount can be taken back once. */
    val undoable: Boolean = false,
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
    /** True while a guarded monster is still blocking: the combo has not broken its guard yet. */
    val guarding: Boolean
        get() = !config.training && Trait.GUARD in traits && combo < BattleConfig.GUARD_COMBO - 1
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

        val speed = if (enraged) BattleConfig.ENRAGE_SPEED else 1f
        val charged = charge + speed * dtMs / monster.attackIntervalMs
        return if (charged >= 1f) {
            val hp = (heroHp - (monster.attack * config.armor).roundToInt().coerceAtLeast(1)).coerceAtLeast(0)
            next.copy(
                charge = 0f,
                heroHp = hp,
                monsterAttacks = monsterAttacks + 1,
                phase = if (hp == 0) BattlePhase.LOST else BattlePhase.FIGHT,
            )
        } else next.copy(charge = charged)
    }

    fun rep(exercise: Exercise, perfect: Boolean): BattleState {
        if (phase != BattlePhase.FIGHT) return this
        val newCombo = combo + 1
        val strike = powerReady
        val mult = multiplier(exercise)
        // A power strike smashes straight through a guard.
        val blocked = !config.training && !strike && Trait.GUARD in traits && newCombo < BattleConfig.GUARD_COMBO
        var dmg = (config.damage[exercise] ?: 10f) * Progression.comboMultiplier(newCombo) * mult
        if (perfect) dmg *= config.perfectMultiplier
        if (strike) dmg *= config.powerMultiplier
        if (blocked) dmg *= BattleConfig.GUARD_BLOCK
        val damage = dmg.roundToInt().coerceAtLeast(1)
        val hp = if (config.training) monsterHp else (monsterHp - damage).coerceAtLeast(0)
        val base = config.stagger[exercise] ?: 0.2f
        val stagger = when {
            strike -> 1f
            perfect -> base * BattleConfig.STAGGER_PERFECT
            else -> base
        }
        val healed = if (strike) (config.heroMaxHp * config.powerHeal).roundToInt() else 0
        val next = copy(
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
            power = if (strike) 0 else (power + if (perfect) 2 else 1).coerceAtMost(config.powerMax),
            powerStrikes = powerStrikes + if (strike) 1 else 0,
            regenCarry = 0f,
            undoable = true,
            lastHit = Hit(
                seq = (lastHit?.seq ?: 0) + 1,
                damage = damage,
                perfect = perfect,
                effect = if (mult > 1f) 1 else if (mult < 1f) -1 else 0,
                power = strike,
                blocked = blocked,
            ),
        )
        return if (hp == 0 && !config.training) next.afterKill() else next
    }

    /** The monster fell: either the stage is won, or the next one steps up after a breather. */
    private fun afterKill(): BattleState {
        if (wave == config.waves.lastIndex) return copy(kills = kills + 1, phase = BattlePhase.WON)
        val up = config.waves[wave + 1]
        return copy(
            kills = kills + 1,
            wave = wave + 1,
            monsterHp = up.maxHp,
            type = up.type,
            charge = 0f,
            sinceShiftMs = 0,
            regenCarry = 0f,
            heroHp = (heroHp + (config.heroMaxHp * config.waveHeal).roundToInt()).coerceAtMost(config.heroMaxHp),
            phase = BattlePhase.REST,
            restMs = config.restMs(wave + 1),
        )
    }

    /**
     * Takes back the last rep when the camera counted one that wasn't done: the count drops by
     * one, the monster gets its health back and the combo breaks. Only the latest rep, once.
     */
    fun undoRep(exercise: Exercise): BattleState {
        val had = reps[exercise] ?: 0
        if (phase != BattlePhase.FIGHT || !undoable || had <= 0) return this
        val damage = lastHit?.damage ?: 0
        return copy(
            reps = reps + (exercise to had - 1),
            monsterHp = (monsterHp + damage).coerceAtMost(monster.maxHp),
            totalDamage = (totalDamage - damage).coerceAtLeast(0),
            combo = 0,
            power = (power - 1).coerceAtLeast(0),
            undoable = false,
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
