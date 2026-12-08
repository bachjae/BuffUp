package com.buffup.app.notify

import com.buffup.app.game.Daily
import com.buffup.app.game.Daily.currentStreak
import com.buffup.app.game.Daily.goalMet
import com.buffup.app.game.Daily.raidBoss
import com.buffup.app.game.Daily.setsOn
import com.buffup.app.game.Daily.streakAtRisk
import com.buffup.app.game.GameSave
import kotlin.math.ceil

/** A notification to show: a title and one line. */
data class Nudge(val title: String, val text: String)

/**
 * What the reminders say. Pure, so the wording is tested without Android.
 *
 * Only two reminders a day at most: the one the player chose, and a last call in the evening
 * while a streak is at stake. Nothing is sent once the day's goal is met.
 */
object Nudges {
    /** The evening last call, in minutes after midnight. */
    const val LAST_CALL_MINUTES = 20 * 60 + 30

    enum class Kind { DAILY, LAST_CALL }

    fun nudge(save: GameSave, today: Long, kind: Kind): Nudge? {
        if (!save.onboarded || !save.remindersOn || save.goalMet(today)) return null
        val streak = save.currentStreak(today)
        val left = ceil((save.goalSets - save.setsOn(today)).toDouble()).toInt().coerceAtLeast(1)
        val sets = if (left == 1) "1 set" else "$left sets"
        val boss = raidBoss(today)
        return when (kind) {
            Kind.LAST_CALL -> if (!save.streakAtRisk(today)) null else Nudge(
                "Your $streak-day streak ends at midnight",
                if (save.freezes > 0) "$sets saves it. A freeze will cover you otherwise, but why spend it?"
                else "$sets saves it. ${boss.name} is counting on you to quit.",
            )
            Kind.DAILY -> {
                val lines = listOf(
                    "${boss.name}: \"${boss.taunt}\" Prove it wrong with $sets.",
                    "Today's loot box is locked. $sets opens it.",
                    "$sets today. A gym session counts, so does a quick fight at home.",
                    "${boss.name} is still standing this week. $sets hits it.",
                )
                Nudge(
                    if (streak > 0) "Day ${streak + 1} is waiting" else "Time to get buff",
                    lines[Math.floorMod(today, lines.size.toLong()).toInt()],
                )
            }
        }
    }

    /** Minutes after midnight at which [kind] fires, or null if it is switched off. */
    fun minutes(save: GameSave, kind: Kind): Int? = when (kind) {
        Kind.DAILY -> save.reminderMinutes
        // A last call before the chosen reminder would be a first call; skip it then.
        Kind.LAST_CALL -> LAST_CALL_MINUTES.takeIf { save.reminderMinutes < it - 30 }
    }

    @Suppress("unused")
    private val keep = Daily.DEFAULT_GOAL
}
