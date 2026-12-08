package com.buffup.app.game

import com.buffup.app.game.Progression.baseDamage
import com.buffup.app.game.Progression.nextStage
import kotlin.math.roundToInt

/**
 * Sizes every fight to the hero who is fighting it.
 *
 * The yardstick is a set: the reps of a move the hero managed in the 30-second fitness test.
 * Monster health, the monster's patience, experience and stat gains are all counted in sets,
 * so a beginner and an athlete face the same amount of work relative to what each can do.
 * On top of that a rating drifts up after easy wins and down after losses.
 */
object Difficulty {
    const val TEST_SECONDS = 30

    /** Reps in 30 seconds assumed for a hero who has not been tested: a modest beginner. */
    val DEFAULT: Map<Exercise, Int> = mapOf(
        Exercise.PUSHUP to 8, Exercise.SQUAT to 12, Exercise.SITUP to 10, Exercise.JACK to 20,
    )

    const val MIN_REPS = 3
    const val MAX_REPS = 90
    const val MIN_RATING = 0.3f
    const val MAX_RATING = 4f

    /** Starting points for players who would rather not take the test. */
    enum class Preset(val label: String, val blurb: String, val factor: Float) {
        BEGINNER("Just starting", "Short fights while you find your feet.", 0.6f),
        REGULAR("Fairly active", "You exercise now and then.", 1f),
        ATHLETE("Athlete", "You train most days.", 1.8f),
    }

    fun preset(p: Preset): Map<Exercise, Int> =
        DEFAULT.mapValues { (it.value * p.factor).roundToInt().coerceAtLeast(MIN_REPS) }

    /**
     * Turns test results into a full set of numbers. A move that was skipped, or where nothing
     * was counted, is estimated from how the others compare with the defaults.
     */
    fun complete(measured: Map<Exercise, Int>): Map<Exercise, Int> {
        val known = trimmed(measured.filterValues { it > 0 })
        if (known.isEmpty()) return DEFAULT
        val factor = known.map { (ex, n) -> n.toFloat() / DEFAULT.getValue(ex) }.average().toFloat()
        return Exercise.entries.associateWith { ex ->
            (known[ex] ?: (DEFAULT.getValue(ex) * factor).roundToInt()).coerceIn(MIN_REPS, MAX_REPS)
        }
    }

    /**
     * Pulls in a result far out of line with the others. When the camera loses someone for most
     * of one 30-second test, that move would otherwise count as a whole set every few reps, its
     * reps would hit far too hard and pay far too much. With three or more moves measured, each
     * is kept within [OUTLIER_FACTOR] times of the typical one, measured against the defaults.
     */
    private fun trimmed(known: Map<Exercise, Int>): Map<Exercise, Int> {
        if (known.size < 3) return known
        val ratios = known.map { (ex, n) -> n.toFloat() / DEFAULT.getValue(ex) }.sorted()
        val mid = ratios.size / 2
        val median = if (ratios.size % 2 == 1) ratios[mid] else (ratios[mid - 1] + ratios[mid]) / 2
        return known.mapValues { (ex, n) ->
            val base = DEFAULT.getValue(ex)
            n.coerceIn((base * median / OUTLIER_FACTOR).roundToInt(), (base * median * OUTLIER_FACTOR).roundToInt().coerceAtLeast(1))
        }
    }

    /** How far one move's test may stray from the typical one before it is pulled in. */
    const val OUTLIER_FACTOR = 3f

    /** Reps of [ex] from the fitness test, or the default for an untested hero. */
    fun GameSave.tested(ex: Exercise): Int = (fitness[ex] ?: DEFAULT.getValue(ex)).coerceIn(MIN_REPS, MAX_REPS)

    /** Reps of [ex] that make one set for this hero right now. */
    fun GameSave.capacity(ex: Exercise): Float = tested(ex) * rating

    private fun GameSave.meanCapacity(): Float = Exercise.entries.map { capacity(it) }.average().toFloat()

    /**
     * Damage of one plain rep. Moves the hero can do fewer of hit harder, so a set of any move
     * deals the same damage: push-ups land heavy blows, jumping jacks a flurry of light ones.
     */
    fun GameSave.repDamage(ex: Exercise): Float = baseDamage(ex) * meanCapacity() / capacity(ex)

    /** Sets of work an at-par hero is expected to save through combos, perfects and power strikes. */
    // Was 2.0. Simulated fights at par ran about a quarter longer than the stage's planned sets,
    // so monsters now carry a quarter less health.
    private const val PAR_MULTIPLIER = 1.5f

    /** One full set knocks the monster's attack back by this many whole charges. */
    private const val STAGGER_PER_SET = 2.5f

    /** How far one rep knocks back the monster's attack charge. */
    fun GameSave.stagger(ex: Exercise): Float = (STAGGER_PER_SET / capacity(ex)).coerceIn(0.03f, 0.5f)

    /**
     * How long a combo survives after a rep of [ex]: a couple of rep-lengths at test pace, so
     * slow moves are not punished for being slow.
     */
    fun GameSave.comboWindowMs(ex: Exercise): Long {
        val base = (2.4f * TEST_SECONDS * 1000 / capacity(ex)).toLong().coerceIn(Progression.BASE_COMBO_WINDOW_MS, 9000L)
        return base + (if (GameData.RELIC_HOURGLASS in relics) 1500 else 0) +
            (if (look.weapon == GameData.WEAPON_SWORD) 500 else 0)
    }

    /** About how many reps of its weak move a monster takes. */
    fun GameSave.targetReps(wave: Wave): Int = (wave.effort * capacity(wave.mob.weakness)).roundToInt().coerceAtLeast(2)

    fun GameSave.targetReps(stage: Stage): Int = stage.waves.sumOf { targetReps(it) }

    /** Rough length of a stage in minutes at a steady pace, breathers included. */
    fun minutes(stage: Stage): Int =
        ((stage.effort * 50 + (stage.waves.size - 1) * 8) / 60f).roundToInt().coerceAtLeast(1)

    private const val ATTACK_INTERVAL_MS = 8000L
    private const val BOSS_INTERVAL_MS = 7000L
    /** Attacks a hero at a steady pace takes per set of work. */
    private const val ATTACKS_PER_SET = 3.75f
    /** Share of the hero's health, healing included, a steady hero loses over a stage. */
    private const val THREAT = 0.52f

    /** Damage of one monster hit in [stage], sized against the hero the story expects there. */
    fun attackFor(stage: Stage): Int {
        // A gauntlet has no end, so its monsters hit like those of the story stage it is set at.
        val ref = if (stage.isGauntlet) GameData.stage(stage.level) else stage
        val parHp = Progression.BASE_HP + Progression.HP_PER_LEVEL * (GameData.parHeroLevel(stage.level) - 1)
        val pool = parHp * (1f + BattleConfig.WAVE_HEAL * (ref.waves.size - 1))
        // The first zone is a warm-up: its monsters hit softly while the player learns the ropes.
        val warmUp = (0.55f + 0.075f * (stage.level - 1)).coerceAtMost(1f)
        return (warmUp * THREAT * pool / (ref.effort * ATTACKS_PER_SET)).roundToInt().coerceAtLeast(4)
    }

    /** The monsters of [stage] as this hero will meet them. */
    fun GameSave.monsters(stage: Stage): List<Monster> {
        val perSet = meanCapacity() * GameData.parDamage(stage.level) * PAR_MULTIPLIER
        val attack = attackFor(stage)
        return stage.waves.mapIndexed { i, wave ->
            val m = wave.mob
            Monster(
                name = m.name, art = m.art,
                maxHp = (wave.effort * perSet).roundToInt().coerceAtLeast(10),
                // Gauntlet monsters hit a little harder each wave, so every run ends somewhere.
                attack = if (stage.isGauntlet) (attack * (1f + 0.04f * i)).roundToInt() else attack,
                attackIntervalMs = if (wave.boss) BOSS_INTERVAL_MS else ATTACK_INTERVAL_MS,
                type = m.type, taunt = m.taunt, traits = m.traits, boss = wave.boss,
            )
        }
    }

    /**
     * The rating after a fight. Only fights at the edge of the hero's progress count: a clean
     * win there means fights can be harder, a loss that they were too hard.
     */
    fun GameSave.ratingAfter(result: BattleResult, stars: Int): Float {
        val stage = result.stage ?: return rating
        if (stage.isGauntlet || result.reps.values.sum() < 3) return rating
        if (stage.isStory && stage.id != nextStage().id) return rating
        val factor = when {
            !result.won -> 0.88f
            stars >= 3 -> 1.04f
            stars == 2 -> 1f
            else -> 0.95f
        }
        return (rating * factor).coerceIn(MIN_RATING, MAX_RATING)
    }

    /** A manual nudge from the settings screen. */
    fun GameSave.nudged(harder: Boolean): GameSave =
        copy(rating = (rating * if (harder) 1.1f else 0.9f).coerceIn(MIN_RATING, MAX_RATING))
}

/**
 * One timed effort of the fitness test: a countdown to get into position, then
 * [Difficulty.TEST_SECONDS] seconds in which every rep counts.
 */
data class FitnessTest(
    val exercise: Exercise,
    val phase: Phase = Phase.READY,
    val leftMs: Long = COUNTDOWN_MS,
    val reps: Int = 0,
) {
    enum class Phase { READY, COUNTDOWN, ACTIVE, DONE }

    fun started(): FitnessTest = if (phase == Phase.READY) copy(phase = Phase.COUNTDOWN, leftMs = COUNTDOWN_MS) else this

    fun tick(dtMs: Long): FitnessTest = when (phase) {
        Phase.COUNTDOWN -> {
            val left = leftMs - dtMs
            if (left <= 0) copy(phase = Phase.ACTIVE, leftMs = ACTIVE_MS) else copy(leftMs = left)
        }
        Phase.ACTIVE -> {
            val left = leftMs - dtMs
            if (left <= 0) copy(phase = Phase.DONE, leftMs = 0) else copy(leftMs = left)
        }
        else -> this
    }

    fun rep(): FitnessTest = if (phase == Phase.ACTIVE) copy(reps = reps + 1) else this

    companion object {
        const val COUNTDOWN_MS = 8000L
        const val ACTIVE_MS = Difficulty.TEST_SECONDS * 1000L
    }
}
