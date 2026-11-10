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

data class Monster(
    val name: String,
    val art: String,
    val maxHp: Int,
    val attack: Int,
    val attackIntervalMs: Long,
    val weakness: Exercise,
    val taunt: String,
)

data class Stage(
    val id: Int,
    val zone: Int,
    val monster: Monster,
    val isBoss: Boolean,
) {
    val goldReward: Int get() = (20 + 10 * id) * if (isBoss) 2 else 1
    val xpReward: Int get() = (20 + 8 * id) * if (isBoss) 2 else 1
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
)

/** What a finished battle or training session reports back. */
data class BattleResult(
    val stageId: Int?,
    val won: Boolean,
    val reps: Map<Exercise, Int>,
    val perfects: Int,
    val bestCombo: Int,
    val heroHpFraction: Float,
    val durationMs: Long,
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
)
