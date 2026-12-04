package com.buffup.app.game

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** How a lift is measured. */
enum class LiftKind { WEIGHT, BODYWEIGHT, TIME, CARDIO }

/**
 * Something done at the gym or at home that the camera cannot count. Each one trains the hero
 * stat of the move it is closest to: pushing and pulling build Strength, legs build Legs, and so on.
 */
@Serializable
enum class Lift(val label: String, val stat: Exercise, val kind: LiftKind, val group: String) {
    BENCH("Bench press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    INCLINE("Incline press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    OHP("Overhead press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    DIP("Dips", Exercise.PUSHUP, LiftKind.BODYWEIGHT, "Push"),
    PUSHUP("Push-ups", Exercise.PUSHUP, LiftKind.BODYWEIGHT, "Push"),
    TRICEP("Tricep extension", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    PULLUP("Pull-ups", Exercise.PUSHUP, LiftKind.BODYWEIGHT, "Pull"),
    ROW("Barbell row", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    PULLDOWN("Lat pulldown", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    CURL("Bicep curl", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    SQUAT("Back squat", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    DEADLIFT("Deadlift", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    RDL("Romanian deadlift", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    LEG_PRESS("Leg press", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    LUNGE("Lunges", Exercise.SQUAT, LiftKind.BODYWEIGHT, "Legs"),
    AIR_SQUAT("Bodyweight squats", Exercise.SQUAT, LiftKind.BODYWEIGHT, "Legs"),
    CALF("Calf raise", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    PLANK("Plank", Exercise.SITUP, LiftKind.TIME, "Core"),
    SITUP("Sit-ups", Exercise.SITUP, LiftKind.BODYWEIGHT, "Core"),
    LEG_RAISE("Hanging leg raise", Exercise.SITUP, LiftKind.BODYWEIGHT, "Core"),
    CABLE_CRUNCH("Cable crunch", Exercise.SITUP, LiftKind.WEIGHT, "Core"),
    RUN("Run", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    BIKE("Bike", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    ROWER("Rowing machine", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    ROPE("Jump rope", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    JACKS("Jumping jacks", Exercise.JACK, LiftKind.BODYWEIGHT, "Cardio"),
}

/** One set. Only the fields that fit the lift's [LiftKind] are used. */
@Serializable
data class LiftSet(val reps: Int = 0, val weight: Float = 0f, val seconds: Int = 0, val distance: Float = 0f)

@Serializable
data class LogEntry(val lift: Lift, val sets: List<LiftSet>)

@Serializable
data class WorkoutLog(val day: Long, val entries: List<LogEntry>)

/** Personal records for one lift. Weights are stored in the unit they were logged in: pounds. */
@Serializable
data class LiftBest(
    val weight: Float = 0f,
    /** Estimated one-rep max, by the Epley formula. */
    val oneRm: Float = 0f,
    val reps: Int = 0,
    val seconds: Int = 0,
    val distance: Float = 0f,
    val day: Long = -1,
)

/** What logging a workout earned. */
data class LogSummary(
    val sets: Float,
    val xpGained: Int,
    val goldGained: Int,
    val records: List<Pair<Lift, String>>,
    val statLevelUps: List<Pair<Exercise, Int>>,
    val levelBefore: Int,
    val levelAfter: Int,
    val streak: Int,
    val streakExtended: Boolean,
    val goalMet: Boolean,
)

object Gym {
    /** Weights are kept in pounds; this converts for display and entry. */
    const val KG_PER_LB = 0.45359237f
    const val XP_PER_SET = 40f
    const val GOLD_PER_SET = 5
    /** Sets of one lift that count in one log, so a typo of 99 sets does not break the game. */
    const val MAX_SETS = 10
    const val MAX_WORKOUTS = 200

    fun epley(weight: Float, reps: Int): Float = if (reps <= 0) 0f else weight * (1f + reps / 30f)

    /**
     * How many sets of effort one logged set is worth: any real working set counts as one.
     * Holds count per 30 seconds and cardio per 5 minutes, so an hour run is not worth a week.
     */
    fun effort(lift: Lift, set: LiftSet): Float = when (lift.kind) {
        LiftKind.WEIGHT, LiftKind.BODYWEIGHT -> if (set.reps > 0) 1f else 0f
        LiftKind.TIME -> (set.seconds / 30f).coerceIn(0f, 2f)
        LiftKind.CARDIO -> (set.seconds / 300f).coerceIn(0f, 8f)
    }

    fun effort(entry: LogEntry): Float = entry.sets.take(MAX_SETS).sumOf { effort(entry.lift, it).toDouble() }.toFloat()

    fun weightText(lb: Float, kg: Boolean): String {
        val v = if (kg) lb * KG_PER_LB else lb
        return if (v % 1f == 0f) "${v.toInt()}" else "%.1f".format(v)
    }

    fun unit(kg: Boolean) = if (kg) "kg" else "lb"

    fun duration(seconds: Int): String =
        if (seconds >= 60) "%d:%02d".format(seconds / 60, seconds % 60) else "${seconds}s"

    /** A one-line description of a set, as the history and record cards show it. */
    fun describe(lift: Lift, set: LiftSet, kg: Boolean): String = when (lift.kind) {
        LiftKind.WEIGHT -> "${weightText(set.weight, kg)} ${unit(kg)} × ${set.reps}"
        LiftKind.BODYWEIGHT -> if (set.weight > 0) "${set.reps} reps +${weightText(set.weight, kg)} ${unit(kg)}" else "${set.reps} reps"
        LiftKind.TIME -> duration(set.seconds)
        LiftKind.CARDIO -> buildString {
            append(duration(set.seconds))
            if (set.distance > 0) append(" · ${"%.1f".format(set.distance)} ${if (kg) "km" else "mi"}")
        }
    }

    /** Merges [entry] into [old] records and lists what was beaten, as readable text. */
    fun records(old: LiftBest?, entry: LogEntry, day: Long, kg: Boolean): Pair<LiftBest, List<String>> {
        var best = old ?: LiftBest()
        val first = old == null
        val beaten = mutableListOf<String>()
        for (set in entry.sets.take(MAX_SETS)) {
            when (entry.lift.kind) {
                LiftKind.WEIGHT -> {
                    val orm = epley(set.weight, set.reps)
                    if (set.weight > best.weight) {
                        best = best.copy(weight = set.weight, day = day)
                        if (!first) beaten += "Heaviest: ${weightText(set.weight, kg)} ${unit(kg)}"
                    }
                    if (orm > best.oneRm + 0.01f) {
                        best = best.copy(oneRm = orm, day = day)
                        if (!first) beaten += "Est. 1RM: ${weightText(orm.roundToInt().toFloat(), kg)} ${unit(kg)}"
                    }
                }
                LiftKind.BODYWEIGHT -> if (set.reps > best.reps) {
                    best = best.copy(reps = set.reps, day = day)
                    if (!first) beaten += "Most reps: ${set.reps}"
                }
                LiftKind.TIME -> if (set.seconds > best.seconds) {
                    best = best.copy(seconds = set.seconds, day = day)
                    if (!first) beaten += "Longest: ${duration(set.seconds)}"
                }
                LiftKind.CARDIO -> {
                    if (set.distance > best.distance) {
                        best = best.copy(distance = set.distance, day = day)
                        if (!first) beaten += "Farthest: ${"%.1f".format(set.distance)} ${if (kg) "km" else "mi"}"
                    }
                    if (set.seconds > best.seconds) {
                        best = best.copy(seconds = set.seconds, day = day)
                        if (!first) beaten += "Longest: ${duration(set.seconds)}"
                    }
                }
            }
        }
        // Two records for the same lift in one log read as one line: keep the most telling.
        return best to beaten.distinct().takeLast(1)
    }

    /** The heaviest set of [lift] on each day it was logged, oldest first, for the progress chart. */
    fun GameSave.trend(lift: Lift): List<Pair<Long, Float>> =
        workouts.flatMap { w -> w.entries.filter { it.lift == lift }.map { w.day to it } }
            .groupBy({ it.first }, { it.second })
            .map { (day, entries) ->
                val sets = entries.flatMap { it.sets }
                day to when (lift.kind) {
                    LiftKind.WEIGHT -> sets.maxOf { epley(it.weight, it.reps) }
                    LiftKind.BODYWEIGHT -> sets.maxOf { it.reps }.toFloat()
                    LiftKind.TIME -> sets.maxOf { it.seconds }.toFloat()
                    LiftKind.CARDIO -> sets.maxOf { if (it.distance > 0) it.distance else it.seconds / 60f }
                }
            }
            .sortedBy { it.first }

    /** Lifts this hero has logged, most recent first, so the picker starts with them. */
    fun GameSave.recentLifts(): List<Lift> = workouts.flatMap { w -> w.entries.map { it.lift } }.distinct()

    /** The last sets logged for [lift], to prefill the next entry. */
    fun GameSave.lastSets(lift: Lift): List<LiftSet>? =
        workouts.firstNotNullOfOrNull { w -> w.entries.firstOrNull { it.lift == lift }?.sets }
}
