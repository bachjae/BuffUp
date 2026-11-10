package com.buffup.app.game

import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.comboWindowMs
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.perfectMultiplier
import kotlin.math.roundToInt

enum class BattlePhase { COUNTDOWN, FIGHT, PAUSED, WON, LOST, ENDED }

/** One landed rep. [effect] is +1 when the move was super effective, -1 when resisted. */
data class Hit(
    val seq: Int,
    val damage: Int,
    val perfect: Boolean,
    val effect: Int,
    val power: Boolean,
) {
    val weak: Boolean get() = effect > 0
    val resisted: Boolean get() = effect < 0
}

/** Fixed numbers for one battle, captured from the save when it starts. */
data class BattleConfig(
    val stage: Stage?,
    val monster: Monster,
    val heroMaxHp: Int,
    val baseDamage: Map<Exercise, Int>,
    val perfectMultiplier: Float,
    val comboWindowMs: Long,
    val countdownMs: Long = 5000,
) {
    val training: Boolean get() = stage == null

    companion object {
        /** How far one rep knocks back the monster's attack charge. */
        const val STAGGER = 0.2f
        const val STAGGER_PERFECT = 0.35f

        /** Reps' worth of charge needed before the next rep becomes a power strike. */
        const val POWER_MAX = 8
        const val POWER_MULTIPLIER = 3f

        const val SHIFT_EVERY_MS = 20_000L
        const val REGEN_AFTER_MS = 5_000L
        /** Fraction of max HP healed per second while regenerating. */
        const val REGEN_PER_SECOND = 0.015f
        const val ENRAGE_BELOW = 0.3f
        const val ENRAGE_SPEED = 1.4f

        fun from(save: GameSave, stage: Stage?): BattleConfig = BattleConfig(
            stage = stage,
            monster = stage?.monster ?: GameData.trainingDummy,
            heroMaxHp = save.maxHp(),
            baseDamage = Exercise.entries.associateWith { save.baseDamage(it) },
            perfectMultiplier = save.perfectMultiplier(),
            comboWindowMs = save.comboWindowMs(),
        )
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
    val monsterHp: Int = config.monster.maxHp,
    val heroHp: Int = config.heroMaxHp,
    val charge: Float = 0f,
    val combo: Int = 0,
    val bestCombo: Int = 0,
    val sinceLastRepMs: Long = 0,
    val reps: Map<Exercise, Int> = emptyMap(),
    val perfects: Int = 0,
    val totalDamage: Int = 0,
    val elapsedMs: Long = 0,
    val lastHit: Hit? = null,
    val monsterAttacks: Int = 0,
    /** The monster's current type. Shape-shifters change it mid-fight. */
    val type: MonsterType = config.monster.type,
    val shifts: Int = 0,
    val sinceShiftMs: Long = 0,
    val power: Int = 0,
    val powerStrikes: Int = 0,
    /** Healing not yet large enough to add a whole hit point. */
    val regenCarry: Float = 0f,
) {
    private val traits get() = config.monster.traits

    val totalReps: Int get() = reps.values.sum()
    val finished: Boolean
        get() = phase == BattlePhase.WON || phase == BattlePhase.LOST || phase == BattlePhase.ENDED
    val monsterHpFraction: Float
        get() = if (config.training) 1f else monsterHp.toFloat() / config.monster.maxHp
    val heroHpFraction: Float get() = heroHp.toFloat() / config.heroMaxHp
    /** 1 right after a rep, 0 when the combo is about to drop. */
    val comboTimeLeft: Float
        get() = if (combo == 0) 0f
        else (1f - sinceLastRepMs.toFloat() / config.comboWindowMs).coerceIn(0f, 1f)
    val powerReady: Boolean get() = power >= BattleConfig.POWER_MAX
    val enraged: Boolean
        get() = !config.training && Trait.ENRAGE in traits && monsterHpFraction < BattleConfig.ENRAGE_BELOW
    val regenerating: Boolean
        get() = !config.training && Trait.REGEN in traits && phase == BattlePhase.FIGHT &&
            sinceLastRepMs > BattleConfig.REGEN_AFTER_MS && monsterHp < config.monster.maxHp
    /** Seconds until a shape-shifter changes type, or null if it never does. */
    val shiftInSeconds: Int?
        get() = if (config.training || Trait.SHIFTER !in traits) null
        else ((BattleConfig.SHIFT_EVERY_MS - sinceShiftMs + 999) / 1000).toInt()

    /** How well a move works right now: 1.5 super effective, 0.5 resisted, 1 otherwise. */
    fun multiplier(exercise: Exercise): Float = if (config.training) 1f else type.multiplier(exercise)

    /** Advances time. The monster only acts while the player is actually in frame. */
    fun tick(dtMs: Long, tracking: Boolean): BattleState = when (phase) {
        BattlePhase.COUNTDOWN -> {
            val left = countdownMs - dtMs
            if (left <= 0) copy(phase = BattlePhase.FIGHT, countdownMs = 0) else copy(countdownMs = left)
        }
        BattlePhase.FIGHT -> {
            val since = sinceLastRepMs + dtMs
            var next = copy(
                elapsedMs = elapsedMs + dtMs,
                sinceLastRepMs = since,
                combo = if (since > config.comboWindowMs) 0 else combo,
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
            val heal = regenCarry + config.monster.maxHp * BattleConfig.REGEN_PER_SECOND * dtMs / 1000f
            val whole = heal.toInt()
            next = next.copy(
                monsterHp = (monsterHp + whole).coerceAtMost(config.monster.maxHp),
                regenCarry = heal - whole,
            )
        }

        val speed = if (enraged) BattleConfig.ENRAGE_SPEED else 1f
        val charged = charge + speed * dtMs / config.monster.attackIntervalMs
        return if (charged >= 1f) {
            val hp = (heroHp - config.monster.attack).coerceAtLeast(0)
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
        var dmg = (config.baseDamage[exercise] ?: 10) * Progression.comboMultiplier(newCombo) * mult
        if (perfect) dmg *= config.perfectMultiplier
        if (strike) dmg *= BattleConfig.POWER_MULTIPLIER
        val damage = dmg.roundToInt()
        val hp = if (config.training) monsterHp else (monsterHp - damage).coerceAtLeast(0)
        val stagger = when {
            strike -> 1f
            perfect -> BattleConfig.STAGGER_PERFECT
            else -> BattleConfig.STAGGER
        }
        return copy(
            monsterHp = hp,
            combo = newCombo,
            bestCombo = maxOf(bestCombo, newCombo),
            sinceLastRepMs = 0,
            reps = reps + (exercise to (reps[exercise] ?: 0) + 1),
            perfects = perfects + if (perfect) 1 else 0,
            totalDamage = totalDamage + damage,
            charge = (charge - stagger).coerceAtLeast(0f),
            power = if (strike) 0 else (power + if (perfect) 2 else 1).coerceAtMost(BattleConfig.POWER_MAX),
            powerStrikes = powerStrikes + if (strike) 1 else 0,
            regenCarry = 0f,
            lastHit = Hit(
                seq = (lastHit?.seq ?: 0) + 1,
                damage = damage,
                perfect = perfect,
                effect = if (mult > 1f) 1 else if (mult < 1f) -1 else 0,
                power = strike,
            ),
            phase = if (hp == 0) BattlePhase.WON else BattlePhase.FIGHT,
        )
    }

    fun paused(): BattleState = if (phase == BattlePhase.FIGHT) copy(phase = BattlePhase.PAUSED, combo = 0) else this

    fun resumed(): BattleState = if (phase == BattlePhase.PAUSED) copy(phase = BattlePhase.FIGHT) else this

    /** Ends a training session, or retreats from a fight. */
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
    )
}
