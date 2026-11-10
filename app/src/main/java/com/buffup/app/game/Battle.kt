package com.buffup.app.game

import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.comboWindowMs
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.perfectMultiplier
import kotlin.math.roundToInt

enum class BattlePhase { COUNTDOWN, FIGHT, PAUSED, WON, LOST, ENDED }

data class Hit(val seq: Int, val damage: Int, val perfect: Boolean, val weak: Boolean)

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
        const val WEAKNESS_MULTIPLIER = 1.5f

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
) {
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

    /** Advances time. The monster only charges while the player is actually in frame. */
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
            if (!config.training && tracking) {
                val charged = charge + dtMs.toFloat() / config.monster.attackIntervalMs
                next = if (charged >= 1f) {
                    val hp = (heroHp - config.monster.attack).coerceAtLeast(0)
                    next.copy(
                        charge = 0f,
                        heroHp = hp,
                        monsterAttacks = monsterAttacks + 1,
                        phase = if (hp == 0) BattlePhase.LOST else BattlePhase.FIGHT,
                    )
                } else next.copy(charge = charged)
            }
            next
        }
        else -> this
    }

    fun rep(exercise: Exercise, perfect: Boolean): BattleState {
        if (phase != BattlePhase.FIGHT) return this
        val newCombo = combo + 1
        val weak = !config.training && exercise == config.monster.weakness
        var dmg = (config.baseDamage[exercise] ?: 10) * Progression.comboMultiplier(newCombo)
        if (weak) dmg *= BattleConfig.WEAKNESS_MULTIPLIER
        if (perfect) dmg *= config.perfectMultiplier
        val damage = dmg.roundToInt()
        val hp = if (config.training) monsterHp else (monsterHp - damage).coerceAtLeast(0)
        val stagger = if (perfect) BattleConfig.STAGGER_PERFECT else BattleConfig.STAGGER
        return copy(
            monsterHp = hp,
            combo = newCombo,
            bestCombo = maxOf(bestCombo, newCombo),
            sinceLastRepMs = 0,
            reps = reps + (exercise to (reps[exercise] ?: 0) + 1),
            perfects = perfects + if (perfect) 1 else 0,
            totalDamage = totalDamage + damage,
            charge = (charge - stagger).coerceAtLeast(0f),
            lastHit = Hit((lastHit?.seq ?: 0) + 1, damage, perfect, weak),
            phase = if (hp == 0) BattlePhase.WON else BattlePhase.FIGHT,
        )
    }

    fun paused(): BattleState = if (phase == BattlePhase.FIGHT) copy(phase = BattlePhase.PAUSED, combo = 0) else this

    fun resumed(): BattleState = if (phase == BattlePhase.PAUSED) copy(phase = BattlePhase.FIGHT) else this

    /** Ends a training session, or retreats from a fight. */
    fun ended(): BattleState =
        if (finished) this else copy(phase = if (config.training) BattlePhase.ENDED else BattlePhase.LOST)

    fun toResult(): BattleResult = BattleResult(
        stageId = config.stage?.id,
        won = phase == BattlePhase.WON || phase == BattlePhase.ENDED,
        reps = reps,
        perfects = perfects,
        bestCombo = bestCombo,
        heroHpFraction = heroHpFraction,
        durationMs = elapsedMs,
    )
}
