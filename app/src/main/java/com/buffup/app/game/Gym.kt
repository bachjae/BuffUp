package com.buffup.app.game

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** How a lift is measured. */
@Serializable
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

    // Added Dec 2026. New entries go at the end: saves store lifts by name, so order is free,
    // but keeping the originals first keeps old saves and diffs easy to read.
    DB_BENCH("Dumbbell bench press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    DB_PRESS("Dumbbell shoulder press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    CLOSE_BENCH("Close-grip bench press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    PUSH_PRESS("Push press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    CHEST_FLY("Chest fly", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    CABLE_FLY("Cable fly", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    CHEST_PRESS("Machine chest press", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    LATERAL_RAISE("Lateral raise", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    FRONT_RAISE("Front raise", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    PUSHDOWN("Tricep pushdown", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    SKULL_CRUSHER("Skull crusher", Exercise.PUSHUP, LiftKind.WEIGHT, "Push"),
    CHINUP("Chin-ups", Exercise.PUSHUP, LiftKind.BODYWEIGHT, "Pull"),
    DB_ROW("Dumbbell row", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    CABLE_ROW("Seated cable row", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    MACHINE_ROW("Machine row", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    FACE_PULL("Face pull", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    REAR_DELT("Rear delt fly", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    SHRUG("Shrugs", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    HAMMER_CURL("Hammer curl", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    PREACHER_CURL("Preacher curl", Exercise.PUSHUP, LiftKind.WEIGHT, "Pull"),
    INVERTED_ROW("Inverted row", Exercise.PUSHUP, LiftKind.BODYWEIGHT, "Pull"),
    FRONT_SQUAT("Front squat", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    GOBLET_SQUAT("Goblet squat", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    HACK_SQUAT("Hack squat", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    SPLIT_SQUAT("Bulgarian split squat", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    HIP_THRUST("Hip thrust", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    LEG_CURL("Leg curl", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    LEG_EXT("Leg extension", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    STEP_UP("Step-ups", Exercise.SQUAT, LiftKind.BODYWEIGHT, "Legs"),
    GLUTE_BRIDGE("Glute bridge", Exercise.SQUAT, LiftKind.BODYWEIGHT, "Legs"),
    WALL_SIT("Wall sit", Exercise.SQUAT, LiftKind.TIME, "Legs"),
    KB_SWING("Kettlebell swing", Exercise.SQUAT, LiftKind.WEIGHT, "Legs"),
    CRUNCH("Crunches", Exercise.SITUP, LiftKind.BODYWEIGHT, "Core"),
    SIDE_PLANK("Side plank", Exercise.SITUP, LiftKind.TIME, "Core"),
    RUSSIAN_TWIST("Russian twist", Exercise.SITUP, LiftKind.BODYWEIGHT, "Core"),
    AB_WHEEL("Ab wheel", Exercise.SITUP, LiftKind.BODYWEIGHT, "Core"),
    DEAD_BUG("Dead bug", Exercise.SITUP, LiftKind.BODYWEIGHT, "Core"),
    HOLLOW_HOLD("Hollow hold", Exercise.SITUP, LiftKind.TIME, "Core"),
    MOUNTAIN_CLIMBER("Mountain climbers", Exercise.SITUP, LiftKind.BODYWEIGHT, "Core"),
    BURPEE("Burpees", Exercise.JACK, LiftKind.BODYWEIGHT, "Cardio"),
    HIGH_KNEES("High knees", Exercise.JACK, LiftKind.BODYWEIGHT, "Cardio"),
    BOX_JUMP("Box jumps", Exercise.JACK, LiftKind.BODYWEIGHT, "Cardio"),
    WALK("Walk", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    STAIRS("Stair climber", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    ELLIPTICAL("Elliptical", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    SWIM("Swim", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    HIIT("HIIT class", Exercise.JACK, LiftKind.CARDIO, "Cardio"),
    SPORT("Sport", Exercise.JACK, LiftKind.CARDIO, "Cardio"),

    /** A move the hero added themselves; its name and kind live on the entry. */
    CUSTOM("Custom", Exercise.PUSHUP, LiftKind.WEIGHT, "Custom"),
}

/** A move the hero added by name, with how it is measured and the stat it trains. */
@Serializable
data class CustomLift(val name: String, val kind: LiftKind, val stat: Exercise)

/**
 * One set. Only the fields that fit the lift's [LiftKind] are used. [done] is ticked when the
 * set is finished during a live session; sets saved before ticking existed are all done.
 */
@Serializable
data class LiftSet(
    val reps: Int = 0,
    val weight: Float = 0f,
    val seconds: Int = 0,
    val distance: Float = 0f,
    val done: Boolean = true,
)

@Serializable
data class LogEntry(val lift: Lift, val sets: List<LiftSet>, val custom: CustomLift? = null) {
    val label: String get() = custom?.name ?: lift.label
    val kind: LiftKind get() = custom?.kind ?: lift.kind
    val stat: Exercise get() = custom?.stat ?: lift.stat
    /** Identifies the move across workouts: the lift's name, or the custom move's name. */
    val key: String get() = custom?.let { Gym.customKey(it.name) } ?: lift.name
}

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
    /** The move's name, and what was beaten. */
    val records: List<Pair<String, String>>,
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
    const val MAX_CUSTOM = 60
    const val MIN_REST = 15
    const val MAX_REST = 600

    fun epley(weight: Float, reps: Int): Float = if (reps <= 0) 0f else weight * (1f + reps / 30f)

    /**
     * How many sets of effort one logged set is worth: any real working set counts as one.
     * Holds count per 30 seconds and cardio per 5 minutes, so an hour run is not worth a week.
     */
    fun effort(lift: Lift, set: LiftSet): Float = effort(lift.kind, set)

    fun effort(kind: LiftKind, set: LiftSet): Float = when (kind) {
        LiftKind.WEIGHT, LiftKind.BODYWEIGHT -> if (set.reps > 0) 1f else 0f
        LiftKind.TIME -> (set.seconds / 30f).coerceIn(0f, 2f)
        LiftKind.CARDIO -> (set.seconds / 300f).coerceIn(0f, 8f)
    }

    fun effort(entry: LogEntry): Float = entry.sets.take(MAX_SETS).sumOf { effort(entry.kind, it).toDouble() }.toFloat()

    fun customKey(name: String): String = "custom:" + name.trim().lowercase()

    fun weightText(lb: Float, kg: Boolean): String {
        val v = if (kg) lb * KG_PER_LB else lb
        return if (v % 1f == 0f) "${v.toInt()}" else "%.1f".format(v)
    }

    fun unit(kg: Boolean) = if (kg) "kg" else "lb"

    fun duration(seconds: Int): String =
        if (seconds >= 60) "%d:%02d".format(seconds / 60, seconds % 60) else "${seconds}s"

    /** A one-line description of a set, as the history and record cards show it. */
    fun describe(lift: Lift, set: LiftSet, kg: Boolean): String = describe(lift.kind, set, kg)

    fun describe(kind: LiftKind, set: LiftSet, kg: Boolean): String = when (kind) {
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
            when (entry.kind) {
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

    /** The best set of a move on each day it was logged, oldest first, for the progress chart. */
    fun GameSave.trend(lift: Lift): List<Pair<Long, Float>> = trend(lift.name)

    fun GameSave.trend(key: String): List<Pair<Long, Float>> {
        val logged = workouts.flatMap { w -> w.entries.filter { it.key == key && it.sets.isNotEmpty() }.map { w.day to it } }
        // Cardio charts one measure throughout: distance once any session has one, else minutes.
        // Mixing the two put a 3-mile run next to a 30-minute one as if it were ten times worse.
        val byDistance = tracksDistance(key)
        return logged.groupBy({ it.first }, { it.second })
            .mapNotNull { (day, entries) ->
                val sets = entries.flatMap { it.sets }
                val value = when (entries.first().kind) {
                    LiftKind.WEIGHT -> sets.maxOf { epley(it.weight, it.reps) }
                    LiftKind.BODYWEIGHT -> sets.maxOf { it.reps }.toFloat()
                    LiftKind.TIME -> sets.maxOf { it.seconds }.toFloat()
                    LiftKind.CARDIO -> if (byDistance) sets.maxOf { it.distance }.takeIf { it > 0 } else sets.maxOf { it.seconds / 60f }
                }
                value?.let { day to it }
            }
            .sortedBy { it.first }
    }

    /** True when a cardio move has been logged with a distance, so its chart shows distance. */
    fun GameSave.tracksDistance(key: String): Boolean =
        workouts.any { w -> w.entries.any { e -> e.key == key && e.sets.any { it.distance > 0 } } }

    /** Moves this hero has logged, most recent first, so the picker starts with them. */
    fun GameSave.recentMoves(): List<LogEntry> =
        workouts.flatMap { w -> w.entries }.distinctBy { it.key }.map { it.copy(sets = emptyList()) }

    fun GameSave.recentLifts(): List<Lift> = workouts.flatMap { w -> w.entries.map { it.lift } }.filter { it != Lift.CUSTOM }.distinct()

    /** The last sets logged for [lift], to prefill the next entry. */
    fun GameSave.lastSets(lift: Lift): List<LiftSet>? = lastSets(lift.name)

    fun GameSave.lastSets(key: String): List<LiftSet>? =
        workouts.firstNotNullOfOrNull { w -> w.entries.firstOrNull { it.key == key }?.sets }

    /** The record for a move, whether built in or the hero's own. */
    fun GameSave.best(entry: LogEntry): LiftBest? = if (entry.custom != null) customBests[entry.key] else bests[entry.lift]

    /**
     * Replaces workout [index] with [entries], dropping empty sets; no entries deletes it. The
     * records are worked out again from the corrected history.
     */
    fun editWorkout(save: GameSave, index: Int, entries: List<LogEntry>): GameSave {
        if (index !in save.workouts.indices) return save
        val kept = entries.map { e -> e.copy(sets = e.sets.take(MAX_SETS).filter { effort(e.kind, it) > 0f }.map { it.copy(done = true) }) }
            .filter { it.sets.isNotEmpty() }
        val workouts = save.workouts.toMutableList()
        if (kept.isEmpty()) workouts.removeAt(index) else workouts[index] = workouts[index].copy(entries = kept)
        return recomputeBests(save.copy(workouts = workouts))
    }

    /**
     * Records worked out again from every saved workout, for after one is edited or deleted.
     * Experience already earned is kept; only the records follow the corrected history.
     */
    fun recomputeBests(save: GameSave): GameSave {
        var bests = emptyMap<Lift, LiftBest>()
        var custom = emptyMap<String, LiftBest>()
        for (w in save.workouts.asReversed()) for (e in w.entries) {
            if (e.custom != null) custom = custom + (e.key to records(custom[e.key], e, w.day, save.useKg).first)
            else bests = bests + (e.lift to records(bests[e.lift], e, w.day, save.useKg).first)
        }
        return save.copy(bests = bests, customBests = custom)
    }
}
