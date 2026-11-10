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
) {
    PUSHUP("Push-ups", "push-up", "Strength", "Power Strike", "ex_pushup",
        "Phone on the floor, side-on. Keep head to feet in frame."),
    SQUAT("Squats", "squat", "Legs", "Quake Stomp", "ex_squat",
        "Prop the phone up and step back until your whole body fits."),
    SITUP("Sit-ups", "sit-up", "Core", "Core Blast", "ex_situp",
        "Phone on the floor, side-on. Keep shoulders to knees in frame."),
    JACK("Jumping Jacks", "jumping jack", "Stamina", "Storm Flurry", "ex_jack",
        "Face the phone and step back so raised hands stay in frame."),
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
) {
    FLYING("Flyer", "ty_flying", Exercise.JACK, Exercise.SITUP, "Jump to reach it. Floor work can't."),
    HEAVY("Heavy", "ty_heavy", Exercise.SQUAT, Exercise.JACK, "Leg power topples it. Flailing won't."),
    ARMORED("Armored", "ty_armored", Exercise.PUSHUP, Exercise.SQUAT, "Raw strength cracks the shell."),
    SLIPPERY("Slippery", "ty_slippery", Exercise.SITUP, Exercise.PUSHUP, "A tight core pins it down.");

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
    REGEN("Regenerates", "Heals when you stop for 5 seconds."),
    ENRAGE("Enrages", "Attacks faster below 30% HP."),
    SHIFTER("Shape-shifter", "Changes type every 20 seconds."),
}

data class Monster(
    val name: String,
    val art: String,
    val maxHp: Int,
    val attack: Int,
    val attackIntervalMs: Long,
    val type: MonsterType,
    val taunt: String,
    val traits: Set<Trait> = emptySet(),
) {
    val weakness: Exercise get() = type.weak
}

data class Stage(
    val id: Int,
    val zone: Int,
    val monster: Monster,
    val isBoss: Boolean,
    val goldReward: Int = (20 + 10 * id) * if (isBoss) 2 else 1,
    val xpReward: Int = (20 + 8 * id) * if (isBoss) 2 else 1,
) {
    val isDaily: Boolean get() = id == DAILY_ID

    companion object {
        const val DAILY_ID = 99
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
    val heroName: String = "",
    val onboarded: Boolean = false,
    val xp: Int = 0,
    val gold: Int = 0,
    val statXp: Map<Exercise, Int> = emptyMap(),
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
)
