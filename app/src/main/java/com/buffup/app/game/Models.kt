package com.buffup.app.game

import kotlinx.serialization.Serializable

/** The four moves the camera can track. Each one trains its own hero stat. */
@Serializable
enum class Exercise(
    val label: String,
    val singular: String,
    val stat: String,
    val attack: String,
    val art: String,
    val cameraTip: String,
    /** Done lying down, so the phone has to see the floor. */
    val floor: Boolean,
) {
    PUSHUP("Push-ups", "push-up", "Strength", "Power Strike", "ex_pushup",
        "Phone on the floor, side-on. Keep head to feet in frame.", true),
    SQUAT("Squats", "squat", "Legs", "Quake Stomp", "ex_squat",
        "Prop the phone up and step back until your whole body fits.", false),
    SITUP("Sit-ups", "sit-up", "Core", "Core Blast", "ex_situp",
        "Phone on the floor, side-on. Keep shoulders to knees in frame.", true),
    JACK("Jumping Jacks", "jumping jack", "Stamina", "Storm Flurry", "ex_jack",
        "Face the phone and step back so raised hands stay in frame.", false),
}

/**
 * What kind of body a monster has, which decides the move that hurts it most and the move
 * it shrugs off. Types pair up by posture so a boss can switch between two without the
 * player having to move the phone.
 */
enum class MonsterType(
    val label: String,
    val art: String,
    val weak: Exercise,
    val resist: Exercise,
    val hint: String,
    /** The big attack this type winds up, and what the hero does to get out of its way. */
    val strike: String,
    val dodgeVerb: String,
) {
    FLYING("Flyer", "ty_flying", Exercise.JACK, Exercise.SITUP, "Jump to reach it. Floor work can't.", "Dive", "Duck"),
    HEAVY("Heavy", "ty_heavy", Exercise.SQUAT, Exercise.JACK, "Leg power topples it. Flailing won't.", "Slam", "Jump"),
    ARMORED("Armored", "ty_armored", Exercise.PUSHUP, Exercise.SQUAT, "Raw strength cracks the shell.", "Ram", "Brace"),
    SLIPPERY("Slippery", "ty_slippery", Exercise.SITUP, Exercise.PUSHUP, "A tight core pins it down.", "Lash", "Brace");

    /**
     * The move that gets the hero out of the way of [strike]. Standing fights call for the
     * other standing move (duck a dive, jump a slam). On the floor nobody should have to roll
     * over mid-fight, so the hero braces with the move they are already doing.
     */
    val dodge: Exercise get() = if (weak.floor) weak else partner.weak

    /** The other type that is fought from the same position: standing, or on the floor. */
    val partner: MonsterType
        get() = when (this) {
            FLYING -> HEAVY
            HEAVY -> FLYING
            ARMORED -> SLIPPERY
            SLIPPERY -> ARMORED
        }

    fun multiplier(ex: Exercise): Float = when (ex) {
        weak -> 1.5f
        resist -> 0.5f
        else -> 1f
    }
}

enum class Trait(val label: String, val description: String) {
    REGEN("Regenerates", "Heals whenever you stop moving."),
    ENRAGE("Enrages", "Attacks faster below 30% HP."),
    SHIFTER("Shape-shifter", "Changes type every 20 seconds."),
    GUARD("Guarded", "A shield soaks up most of each hit. Break it to open the monster up."),
}

/** A kind of monster, before it is sized to the hero who fights it. */
data class Mob(
    val name: String,
    val art: String,
    val type: MonsterType,
    val taunt: String,
    val traits: Set<Trait> = emptySet(),
) {
    val weakness: Exercise get() = type.weak
}

/**
 * One monster in a stage. [effort] is how much work it takes, in sets: 1.0 is as many reps of
 * the monster's weak move as the hero can do in the 30-second fitness test.
 */
data class Wave(val mob: Mob, val effort: Float, val boss: Boolean = false)

/** A monster as it is fought, with numbers scaled to one hero. */
data class Monster(
    val name: String,
    val art: String,
    val maxHp: Int,
    val attack: Int,
    val attackIntervalMs: Long,
    val type: MonsterType,
    val taunt: String,
    val traits: Set<Trait> = emptySet(),
    val boss: Boolean = false,
) {
    val weakness: Exercise get() = type.weak
}

enum class StageKind { STORY, DAILY, GAUNTLET }

data class Stage(
    val id: Int,
    val zone: Int,
    val waves: List<Wave>,
    val isBoss: Boolean,
    val kind: StageKind = StageKind.STORY,
    /** The story stage this fight is balanced against; for a story stage, its own id. */
    val level: Int = id,
    val goldReward: Int = (20 + 6 * level) * if (isBoss) 2 else 1,
    val xpReward: Int = (20 + 6 * level) * if (isBoss) 2 else 1,
) {
    val isDaily: Boolean get() = kind == StageKind.DAILY
    val isGauntlet: Boolean get() = kind == StageKind.GAUNTLET
    val isStory: Boolean get() = kind == StageKind.STORY

    /** The monster the stage is named after: the last one to appear. */
    val mob: Mob get() = waves.last().mob
    val effort: Float get() = waves.sumOf { it.effort.toDouble() }.toFloat()

    companion object {
        const val DAILY_ID = 999
        const val GAUNTLET_ID = 998
    }
}

data class Zone(val id: Int, val name: String, val blurb: String, val art: String)

data class Relic(
    val id: String,
    val name: String,
    val art: String,
    val description: String,
    val price: Int,
)

data class Quest(
    val id: String,
    val title: String,
    val art: String,
    val target: Int,
    val rewardGold: Int,
    val rewardXp: Int,
    val exercise: Exercise? = null,
)

/** A lifetime goal. [progress] reads how far a save has come toward [target]. */
data class Trophy(
    val id: String,
    val title: String,
    val description: String,
    val art: String,
    val target: Int,
    val rewardGold: Int,
    val progress: (GameSave) -> Int,
)

enum class Slot(val label: String) { OUTFIT("Outfit"), ACCESSORY("Headgear"), WEAPON("Weapon") }

sealed interface Unlock {
    data object Free : Unlock
    data class Gold(val price: Int) : Unlock
    data class Boss(val stageId: Int) : Unlock
    data class Level(val level: Int) : Unlock
}

/** Something the hero can wear. [index] picks its layer strip in assets/hero. */
data class Cosmetic(
    val id: String,
    val slot: Slot,
    val index: Int,
    val name: String,
    val unlock: Unlock,
    val perk: String? = null,
)

/** How the hero looks. Numbers pick layer strips in assets/hero. */
@Serializable
data class HeroLook(
    val body: Int = 0,
    val skin: Int = 0,
    val hair: Int = 0,
    val hairColor: Int = 0,
    val outfit: Int = 0,
    val accessory: Int = 1,
    val weapon: Int = 0,
) {
    companion object {
        const val BODIES = 2
        const val SKINS = 4
        /** Eight drawn styles, plus bald. */
        const val HAIR_STYLES = 9
        const val HAIR_COLORS = 6
    }
}

@Serializable
data class SessionRecord(
    val day: Long,
    val title: String,
    val art: String,
    val won: Boolean,
    val reps: Int,
    val xp: Int,
)

/** Everything that is persisted between launches. */
@Serializable
data class GameSave(
    /** Bumped when stored data changes meaning; see [Progression.migrated]. */
    val version: Int = 0,
    val heroName: String = "",
    val onboarded: Boolean = false,
    val xp: Int = 0,
    val gold: Int = 0,
    /** Training points per stat. One full set of a move is worth [Progression.STAT_PER_SET]. */
    val statXp: Map<Exercise, Float> = emptyMap(),
    val totalReps: Map<Exercise, Int> = emptyMap(),
    val stageStars: Map<Int, Int> = emptyMap(),
    val relics: Set<String> = emptySet(),
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastActiveDay: Long = -1,
    val questDay: Long = -1,
    val questProgress: Map<String, Int> = emptyMap(),
    val questsClaimed: Set<String> = emptySet(),
    val battlesWon: Int = 0,
    val bestCombo: Int = 0,
    val voiceEnabled: Boolean = true,
    val frontCamera: Boolean = true,
    val history: List<SessionRecord> = emptyList(),
    val look: HeroLook = HeroLook(),
    val ownedCosmetics: Set<String> = emptySet(),
    val dailyBossDay: Long = -1,
    /** The day the daily chest was last opened. */
    val chestDay: Long = -1,
    /** Reps of each move done in the 30-second fitness test, or picked from a preset. */
    val fitness: Map<Exercise, Int> = emptyMap(),
    /** True once the hero has taken the test or picked a level. */
    val calibrated: Boolean = false,
    /** Scales every fight. Drifts up after easy wins and down after losses. */
    val rating: Float = 1f,
    /** Switch to the monster's weak move automatically when a new one appears. */
    val autoMove: Boolean = true,
    /** Reps per calendar day, for the weekly chart. Old days are dropped. */
    val dayLog: Map<Long, Int> = emptyMap(),
    val totalPerfects: Int = 0,
    val monstersDefeated: Int = 0,
    val activeMs: Long = 0,
    val bestGauntlet: Int = 0,
    val trophiesClaimed: Set<String> = emptySet(),
    /** Sets of work a day must reach to count toward the streak and open the daily loot. */
    val goalSets: Int = Daily.DEFAULT_GOAL,
    /** Sets of work per calendar day, from fights and logged workouts. Old days are dropped. */
    val setsLog: Map<Long, Float> = emptyMap(),
    /** Banked streak freezes. One is spent for each missed day, so a streak survives it. */
    val freezes: Int = 0,
    /** Days a freeze covered at the last day change, shown once on the home screen. */
    val freezeNotice: Int = 0,
    /** The week (its Monday) the raid boss's damage belongs to. */
    val raidWeek: Long = -1,
    val raidDamage: Float = 0f,
    /** True once this week's raid boss has fallen and its reward was taken. */
    val raidClaimed: Boolean = false,
    val raidsWon: Int = 0,
    /** Logged gym and home workouts, newest first. */
    val workouts: List<WorkoutLog> = emptyList(),
    /** Personal records per lift. */
    val bests: Map<Lift, LiftBest> = emptyMap(),
    val useKg: Boolean = false,
    val remindersOn: Boolean = true,
    /** Minutes after midnight for the daily reminder. */
    val reminderMinutes: Int = 18 * 60,
    val workoutsLogged: Int = 0,
    val recordsSet: Int = 0,
    /**
     * How deep a rep of each move has to go to count, learned from this hero's own range so a
     * shorter range still scores. Missing moves use the default.
     */
    val repEnter: Map<Exercise, Float> = emptyMap(),
    /** Records for moves the hero added themselves, by [Gym.customKey]. */
    val customBests: Map<String, LiftBest> = emptyMap(),
    /** Moves the hero added themselves, newest first. */
    val customLifts: List<CustomLift> = emptyList(),
    /** A workout being logged right now, kept so closing the app loses nothing. */
    val draftLog: List<LogEntry>? = null,
    /** Seconds of rest the timer starts after each ticked set. */
    val restSeconds: Int = 90,
)

/** What a finished battle or training session reports back. */
data class BattleResult(
    /** Null for free training. */
    val stage: Stage?,
    val won: Boolean,
    val reps: Map<Exercise, Int>,
    val perfects: Int,
    val bestCombo: Int,
    val heroHpFraction: Float,
    val durationMs: Long,
    val powerStrikes: Int = 0,
    /** Monsters defeated, out of [waves]. */
    val kills: Int = if (won && stage != null) stage.waves.size else 0,
    val waves: Int = stage?.waves?.size ?: 0,
    /** The rep depth the camera learned for each move during this session. */
    val repEnter: Map<Exercise, Float> = emptyMap(),
)

data class RewardSummary(
    val result: BattleResult,
    val xpGained: Int,
    val goldGained: Int,
    val stars: Int,
    val firstClear: Boolean,
    val levelBefore: Int,
    val levelAfter: Int,
    val statLevelUps: List<Pair<Exercise, Int>>,
    val streak: Int,
    val streakExtended: Boolean,
    /** Cosmetics this result unlocked. */
    val newItems: List<Cosmetic> = emptyList(),
    val ratingBefore: Float = 1f,
    val ratingAfter: Float = 1f,
    /** True when a gauntlet run beat the previous best. */
    val newRecord: Boolean = false,
    /** Trophies that became claimable because of this result. */
    val newTrophies: List<Trophy> = emptyList(),
    /** True when this session took the day past its goal. */
    val goalMet: Boolean = false,
    /** Sets this session dealt to the weekly raid boss. */
    val raidSets: Float = 0f,
)
