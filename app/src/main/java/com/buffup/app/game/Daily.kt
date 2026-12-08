package com.buffup.app.game

import com.buffup.app.game.Progression.level
import com.buffup.app.game.Progression.owns
import kotlin.random.Random

/** What the daily loot box held. */
data class Loot(val gold: Int, val xp: Int, val item: Cosmetic?, val freeze: Boolean, val jackpot: Boolean)

/**
 * The daily loop: one goal a day measured in sets of work, a streak of days the goal was met,
 * freezes that save a streak through a missed day, a loot box once the goal is met, and a
 * raid boss that every set of the week chips away at.
 */
object Daily {
    const val DEFAULT_GOAL = 4
    val GOAL_OPTIONS = listOf(2, 4, 8)
    const val MAX_FREEZES = 2
    /** A freeze is earned every time the streak reaches a multiple of this. */
    const val FREEZE_EVERY = 7
    /** The raid boss has as much health as this many days of the daily goal. */
    const val RAID_GOAL_DAYS = 5
    const val SETS_LOG_DAYS = 60

    /** The Monday of [day]'s week. Epoch day 0 was a Thursday. */
    fun weekOf(day: Long): Long = day - Math.floorMod(day + 3, 7L)

    fun goalLabel(sets: Int): String = when (sets) {
        GOAL_OPTIONS[0] -> "Light"
        GOAL_OPTIONS[1] -> "Steady"
        else -> "Beast"
    }

    fun GameSave.setsOn(day: Long): Float = setsLog[day] ?: 0f

    fun GameSave.goalMet(day: Long): Boolean = setsOn(day) >= goalSets

    fun GameSave.goalProgress(day: Long): Float = (setsOn(day) / goalSets).coerceIn(0f, 1f)

    /** Streak as it should be shown today: lost once a day is missed with no freeze to cover it. */
    fun GameSave.currentStreak(today: Long): Int = if (lastActiveDay >= today - 1) streak else 0

    /** True when the streak is alive but today's goal is not met yet, so it ends at midnight. */
    fun GameSave.streakAtRisk(today: Long): Boolean = currentStreak(today) > 0 && !goalMet(today)

    /**
     * Records [sets] of work done on [today]: the day's total, the streak once the goal is
     * reached, a freeze every [FREEZE_EVERY] days, and damage to the week's raid boss.
     */
    fun GameSave.withWork(today: Long, sets: Float): GameSave {
        if (sets <= 0f) return this
        val before = setsOn(today)
        val after = before + sets
        var next = copy(setsLog = (setsLog + (today to after)).filterKeys { it > today - SETS_LOG_DAYS })
        if (before < goalSets && after >= goalSets) next = next.credited(today)
        val week = weekOf(today)
        next = if (next.raidWeek == week) next.copy(raidDamage = next.raidDamage + sets)
        else next.copy(raidWeek = week, raidDamage = sets, raidClaimed = false)
        return next
    }

    /** Counts [today] toward the streak once its goal is met, earning a freeze every [FREEZE_EVERY] days. */
    private fun GameSave.credited(today: Long): GameSave {
        if (lastActiveDay == today) return this
        val streak = if (lastActiveDay == today - 1) streak + 1 else 1
        val earned = streak % FREEZE_EVERY == 0
        return copy(
            streak = streak,
            bestStreak = maxOf(bestStreak, streak),
            lastActiveDay = today,
            freezes = if (earned) (freezes + 1).coerceAtMost(MAX_FREEZES) else freezes,
        )
    }

    /**
     * Changes the daily goal. Lowering it below what is already done today meets today's goal,
     * so the day counts toward the streak straight away; otherwise Home would say the goal is
     * done while the streak still lapsed at midnight.
     */
    fun GameSave.withGoal(sets: Int, today: Long): GameSave {
        val next = copy(goalSets = sets.coerceIn(GOAL_OPTIONS.min(), GOAL_OPTIONS.max()))
        return if (next.goalMet(today)) next.credited(today) else next
    }

    /**
     * Spends freezes on days missed since the last goal, so the streak survives them. Called
     * when the day changes. If there are not enough freezes, the streak is left to lapse.
     */
    fun GameSave.frozenThrough(today: Long): GameSave {
        if (streak <= 0 || lastActiveDay < 0 || lastActiveDay >= today - 1) return this
        val missed = (today - 1 - lastActiveDay).toInt()
        if (missed > freezes) return this
        return copy(freezes = freezes - missed, lastActiveDay = today - 1, freezeNotice = missed)
    }

    // ---- Loot ---------------------------------------------------------------------------

    /** The loot box opens once a day, after the goal is met. */
    fun GameSave.lootReady(today: Long): Boolean = goalMet(today) && chestDay != today

    fun GameSave.lootTaken(today: Long): Boolean = chestDay == today

    /**
     * What today's box holds. It is drawn from the day and the streak, so it is the same if the
     * app restarts before it is opened, but cannot be predicted from the home screen.
     */
    fun GameSave.loot(today: Long): Loot {
        val rng = Random(today * 7919 + streak)
        val streakBonus = 10 * currentStreak(today).coerceAtMost(10)
        val jackpot = rng.nextFloat() < 0.08f
        var gold = 30 + rng.nextInt(0, 61) + streakBonus
        if (jackpot) gold *= 3
        val xp = 20 + 5 * level()
        val buyable = GameData.cosmetics.filter { it.unlock is Unlock.Gold && !owns(it) }
        val item = if (buyable.isNotEmpty() && rng.nextFloat() < 0.18f) buyable[rng.nextInt(buyable.size)] else null
        val freeze = freezes < MAX_FREEZES && rng.nextFloat() < 0.12f
        return Loot(gold, xp, item, freeze, jackpot)
    }

    fun GameSave.claimLoot(today: Long): GameSave {
        if (!lootReady(today)) return this
        val l = loot(today)
        return copy(
            gold = gold + l.gold,
            xp = xp + l.xp,
            ownedCosmetics = if (l.item != null) ownedCosmetics + l.item.id else ownedCosmetics,
            freezes = if (l.freeze) freezes + 1 else freezes,
            chestDay = today,
        )
    }

    // ---- Raid boss ----------------------------------------------------------------------

    /** This week's raid boss, the same for everyone that week. */
    fun raidBoss(today: Long): Mob = GameData.raidBosses.let { it[Math.floorMod(weekOf(today) / 7, it.size.toLong()).toInt()] }

    fun GameSave.raidHp(): Float = (goalSets * RAID_GOAL_DAYS).toFloat()

    fun GameSave.raidDone(today: Long): Float = if (raidWeek == weekOf(today)) raidDamage else 0f

    fun GameSave.raidProgress(today: Long): Float = (raidDone(today) / raidHp()).coerceIn(0f, 1f)

    fun GameSave.raidDown(today: Long): Boolean = raidDone(today) >= raidHp()

    fun GameSave.raidReady(today: Long): Boolean = raidDown(today) && !raidClaimed

    fun GameSave.raidGold(): Int = 250 + 25 * level()

    /** The cosmetic the raid boss drops: the cheapest one not owned yet, if any are left. */
    fun GameSave.raidDrop(): Cosmetic? =
        GameData.cosmetics.filter { it.unlock is Unlock.Gold && !owns(it) }.minByOrNull { (it.unlock as Unlock.Gold).price }

    fun GameSave.claimRaid(today: Long): GameSave {
        if (!raidReady(today)) return this
        val drop = raidDrop()
        return copy(
            gold = gold + raidGold(),
            xp = xp + 150 + 10 * level(),
            ownedCosmetics = if (drop != null) ownedCosmetics + drop.id else ownedCosmetics,
            raidClaimed = true,
            raidsWon = raidsWon + 1,
        )
    }
}
