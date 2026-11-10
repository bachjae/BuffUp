package com.buffup.app.game

import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Pure game rules: levels, damage, quests and how a finished battle changes the save. */
object Progression {
    const val XP_PER_REP = 5
    const val XP_PER_PERFECT = 3
    const val BASE_COMBO_WINDOW_MS = 4000L
    const val MAX_HISTORY = 20

    /** Total XP needed to reach [level]. */
    fun xpForLevel(level: Int): Int = 40 * (level - 1) * level

    fun levelFor(xp: Int): Int {
        var level = 1
        while (xpForLevel(level + 1) <= xp) level++
        return level
    }

    /** Progress through the current level, 0..1. */
    fun levelProgress(xp: Int): Float {
        val level = levelFor(xp)
        val lo = xpForLevel(level)
        val hi = xpForLevel(level + 1)
        return ((xp - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f)
    }

    fun statLevel(statXp: Int): Int = 1 + sqrt(statXp / 5f).toInt()

    fun statXpForLevel(level: Int): Int = 5 * (level - 1) * (level - 1)

    fun statProgress(statXp: Int): Float {
        val level = statLevel(statXp)
        val lo = statXpForLevel(level)
        val hi = statXpForLevel(level + 1)
        return ((statXp - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f)
    }

    fun GameSave.level(): Int = levelFor(xp)

    fun GameSave.statLevel(ex: Exercise): Int = statLevel(statXp[ex] ?: 0)

    fun GameSave.maxHp(): Int {
        var hp = 100 + 15 * (level() - 1)
        if (GameData.RELIC_CHARM in relics) hp += 40
        if (GameData.RELIC_PLATE in relics) hp += 80
        return hp
    }

    /** Damage of one plain rep, before combo, weakness and perfect bonuses. */
    fun GameSave.baseDamage(ex: Exercise): Int {
        val raw = 10 + 2 * (statLevel(ex) - 1)
        var mult = if (GameData.exerciseRelic(ex) in relics) 1.25f else 1f
        if (GameData.weaponExercise(look.weapon) == ex) mult += 0.1f
        return (raw * mult).roundToInt()
    }

    fun GameSave.perfectMultiplier(): Float = if (GameData.RELIC_LENS in relics) 2f else 1.5f

    fun GameSave.comboWindowMs(): Long =
        BASE_COMBO_WINDOW_MS + (if (GameData.RELIC_HOURGLASS in relics) 1500 else 0) +
            (if (look.weapon == GameData.WEAPON_SWORD) 500 else 0)

    fun comboMultiplier(combo: Int): Float = 1f + 0.05f * (combo - 1).coerceIn(0, 10)

    fun GameSave.isUnlocked(stageId: Int): Boolean =
        stageId == 1 || (stageStars[stageId - 1] ?: 0) > 0

    /** The next stage the hero has not beaten yet, or the last one when all are cleared. */
    fun GameSave.nextStage(): Stage =
        GameData.stages.firstOrNull { (stageStars[it.id] ?: 0) == 0 } ?: GameData.stages.last()

    fun starsFor(hpFraction: Float): Int = when {
        hpFraction >= 0.6f -> 3
        hpFraction >= 0.3f -> 2
        else -> 1
    }

    // ---- Daily quests -------------------------------------------------------------------

    const val QUEST_REPS = "reps"
    const val QUEST_WINS = "wins"
    const val QUEST_COMBO = "combo"

    fun dailyQuests(day: Long, level: Int): List<Quest> {
        val rng = Random(day)
        val ex = Exercise.entries[rng.nextInt(Exercise.entries.size)]
        val reps = 15 + 5 * level.coerceAtMost(9)
        val combo = (5 + level / 2).coerceAtMost(12)
        return listOf(
            Quest(QUEST_REPS, "Do $reps ${ex.label.lowercase()}", ex.art, reps, 40, 30, ex),
            Quest(QUEST_WINS, "Win 2 battles", "ic_sword", 2, 50, 40),
            Quest(QUEST_COMBO, "Reach a ${combo}x combo", "ic_flame", combo, 30, 30),
        )
    }

    /** Clears quest progress when the calendar day has changed. */
    fun GameSave.rolledToDay(day: Long): GameSave =
        if (questDay == day) this
        else copy(questDay = day, questProgress = emptyMap(), questsClaimed = emptySet())

    fun GameSave.questProgress(q: Quest): Int = (questProgress[q.id] ?: 0).coerceAtMost(q.target)

    fun GameSave.canClaim(q: Quest): Boolean = q.id !in questsClaimed && questProgress(q) >= q.target

    fun GameSave.claimQuest(q: Quest): GameSave =
        if (!canClaim(q)) this
        else copy(gold = gold + q.rewardGold, xp = xp + q.rewardXp, questsClaimed = questsClaimed + q.id)

    /** Streak as it should be shown today: it is lost once a full day is skipped. */
    fun GameSave.currentStreak(today: Long): Int =
        if (lastActiveDay >= today - 1) streak else 0

    fun GameSave.buy(relic: Relic): GameSave =
        if (relic.id in relics || gold < relic.price) this
        else copy(gold = gold - relic.price, relics = relics + relic.id)

    // ---- Wardrobe ------------------------------------------------------------------------

    fun GameSave.owns(c: Cosmetic): Boolean = when (val u = c.unlock) {
        Unlock.Free -> true
        is Unlock.Gold -> c.id in ownedCosmetics
        is Unlock.Boss -> (stageStars[u.stageId] ?: 0) > 0
        is Unlock.Level -> level() >= u.level
    }

    fun unlockText(c: Cosmetic): String = when (val u = c.unlock) {
        Unlock.Free -> "Free"
        is Unlock.Gold -> "${u.price} gold"
        is Unlock.Boss -> "Beat ${GameData.stage(u.stageId).monster.name}"
        is Unlock.Level -> "Reach level ${u.level}"
    }

    fun GameSave.buyCosmetic(c: Cosmetic): GameSave {
        val price = (c.unlock as? Unlock.Gold)?.price ?: return this
        return if (owns(c) || gold < price) this
        else copy(gold = gold - price, ownedCosmetics = ownedCosmetics + c.id).wear(c)
    }

    fun GameSave.wear(c: Cosmetic): GameSave = if (!owns(c)) this else copy(
        look = when (c.slot) {
            Slot.OUTFIT -> look.copy(outfit = c.index)
            Slot.ACCESSORY -> look.copy(accessory = c.index)
            Slot.WEAPON -> look.copy(weapon = c.index)
        }
    )

    fun GameSave.wearing(c: Cosmetic): Boolean = when (c.slot) {
        Slot.OUTFIT -> look.outfit == c.index
        Slot.ACCESSORY -> look.accessory == c.index
        Slot.WEAPON -> look.weapon == c.index
    }

    fun GameSave.dailyBossDone(today: Long): Boolean = dailyBossDay == today

    // ---- Battle results -----------------------------------------------------------------

    fun applyResult(save0: GameSave, result: BattleResult, today: Long): Pair<GameSave, RewardSummary> {
        val save = save0.rolledToDay(today)
        val totalReps = result.reps.values.sum()
        val stage = result.stage
        val wonStage = stage != null && result.won
        val daily = stage?.isDaily == true
        // The daily boss pays once per day and never counts as a map stage.
        val firstClear = wonStage && if (daily) !save.dailyBossDone(today) else (save.stageStars[stage!!.id] ?: 0) == 0

        var xpGain = totalReps * XP_PER_REP + result.perfects * XP_PER_PERFECT
        var goldGain = 0
        var stars = 0
        if (wonStage) {
            stars = starsFor(result.heroHpFraction)
            xpGain += stage!!.xpReward
            goldGain = when {
                daily -> if (firstClear) stage.goldReward else 0
                else -> stage.goldReward * if (firstClear) 2 else 1
            }
        } else if (stage == null) {
            goldGain = totalReps / 2
        }
        if (GameData.RELIC_COIN in save.relics) goldGain = (goldGain * 1.25f).roundToInt()

        val newStatXp = save.statXp.toMutableMap()
        val newTotals = save.totalReps.toMutableMap()
        val statUps = mutableListOf<Pair<Exercise, Int>>()
        for ((ex, n) in result.reps) {
            if (n <= 0) continue
            val before = statLevel(newStatXp[ex] ?: 0)
            newStatXp[ex] = (newStatXp[ex] ?: 0) + n
            newTotals[ex] = (newTotals[ex] ?: 0) + n
            val after = statLevel(newStatXp[ex] ?: 0)
            if (after > before) statUps += ex to after
        }

        val quests = dailyQuests(today, save.level())
        val progress = save.questProgress.toMutableMap()
        quests.first { it.id == QUEST_REPS }.exercise?.let { ex ->
            progress[QUEST_REPS] = (progress[QUEST_REPS] ?: 0) + (result.reps[ex] ?: 0)
        }
        if (wonStage) progress[QUEST_WINS] = (progress[QUEST_WINS] ?: 0) + 1
        progress[QUEST_COMBO] = maxOf(progress[QUEST_COMBO] ?: 0, result.bestCombo)

        var streak = save.streak
        var extended = false
        if (totalReps > 0 && save.lastActiveDay != today) {
            streak = if (save.lastActiveDay == today - 1) save.streak + 1 else 1
            extended = true
        }

        val record = SessionRecord(
            day = today,
            title = stage?.monster?.name ?: "Training",
            art = stage?.monster?.art ?: "mob_dummy",
            won = result.won,
            reps = totalReps,
            xp = xpGain,
        )

        val newStars = if (wonStage && !daily) {
            save.stageStars + (stage!!.id to maxOf(save.stageStars[stage.id] ?: 0, stars))
        } else save.stageStars

        val updated = save.copy(
            xp = save.xp + xpGain,
            gold = save.gold + goldGain,
            statXp = newStatXp,
            totalReps = newTotals,
            stageStars = newStars,
            streak = streak,
            bestStreak = maxOf(save.bestStreak, streak),
            lastActiveDay = if (totalReps > 0) today else save.lastActiveDay,
            questProgress = progress,
            battlesWon = save.battlesWon + if (wonStage) 1 else 0,
            bestCombo = maxOf(save.bestCombo, result.bestCombo),
            history = if (totalReps > 0) (listOf(record) + save.history).take(MAX_HISTORY) else save.history,
            dailyBossDay = if (wonStage && daily) today else save.dailyBossDay,
        )
        val newItems = GameData.cosmetics.filter { updated.owns(it) && !save.owns(it) }
        val summary = RewardSummary(
            result = result,
            xpGained = xpGain,
            goldGained = goldGain,
            stars = stars,
            firstClear = firstClear,
            levelBefore = save.level(),
            levelAfter = updated.level(),
            statLevelUps = statUps,
            streak = streak,
            streakExtended = extended,
            newItems = newItems,
        )
        return updated to summary
    }
}
