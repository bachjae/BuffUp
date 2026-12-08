package com.buffup.app.game

import com.buffup.app.game.Difficulty.capacity
import com.buffup.app.game.Difficulty.ratingAfter
import com.buffup.app.game.Difficulty.tested
import com.buffup.app.game.Daily.frozenThrough
import com.buffup.app.game.Daily.goalMet
import com.buffup.app.game.Daily.withWork
import com.buffup.app.game.Gym.effort
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Pure game rules: levels, damage, quests and how a finished battle changes the save. */
object Progression {
    /** Experience for one full set of any move; see [Difficulty] for what a set is. */
    const val XP_PER_SET = 60f
    const val XP_PER_PERFECT = 2
    /** Stat training points for one full set. */
    const val STAT_PER_SET = 12f
    /** Free training pays this share of what the same reps would earn in a fight. */
    const val TRAINING_SHARE = 0.3f
    /** Stats may run this many levels ahead of what the story expects, and no further. */
    const val STAT_HEADROOM = 2
    const val BASE_HP = 100
    const val HP_PER_LEVEL = 8
    const val BASE_COMBO_WINDOW_MS = 4000L
    const val MAX_HISTORY = 20
    const val SAVE_VERSION = 2
    private const val DAY_LOG_DAYS = 60

    /** Total XP needed to reach [level]. */
    fun xpForLevel(level: Int): Int = 60 * (level - 1) * level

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

    fun statLevel(statXp: Float): Int = 1 + sqrt(statXp / 5f + 0.0001f).toInt()

    fun statXpForLevel(level: Int): Float = 5f * (level - 1) * (level - 1)

    fun statProgress(statXp: Float): Float {
        val level = statLevel(statXp)
        val lo = statXpForLevel(level)
        val hi = statXpForLevel(level + 1)
        return ((statXp - lo) / (hi - lo)).coerceIn(0f, 1f)
    }

    fun GameSave.level(): Int = levelFor(xp)

    /**
     * The highest level a stat can reach for now. It rises with every new stage beaten, so the
     * way to hit harder is to push on through the story, not to grind the same reps.
     */
    fun GameSave.statCap(): Int = GameData.parStatLevel(nextStage().id).toInt() + STAT_HEADROOM

    fun GameSave.statCapped(ex: Exercise): Boolean = statLevel(ex) >= statCap()

    fun GameSave.statLevel(ex: Exercise): Int = statLevel(statXp[ex] ?: 0f)

    fun GameSave.maxHp(): Int {
        var hp = BASE_HP + HP_PER_LEVEL * (level() - 1)
        if (GameData.RELIC_CHARM in relics) hp += 40
        if (GameData.RELIC_PLATE in relics) hp += 80
        return hp
    }

    /**
     * How hard a move hits before it is weighed against the hero's fitness: the stat, plus
     * relics and the weapon in hand. [Difficulty.repDamage] turns this into damage per rep.
     */
    fun GameSave.baseDamage(ex: Exercise): Float {
        val raw = 10f + 2f * (statLevel(ex) - 1)
        var mult = if (GameData.exerciseRelic(ex) in relics) 1.25f else 1f
        if (GameData.weaponExercise(look.weapon) == ex) mult += 0.1f
        if (look.weapon == GameData.WEAPON_SABER) mult += 0.05f
        return raw * mult
    }

    fun GameSave.perfectMultiplier(): Float = if (GameData.RELIC_LENS in relics) 2f else 1.5f

    fun comboMultiplier(combo: Int): Float = 1f + 0.03f * (combo - 1).coerceIn(0, 10)

    private fun GameSave.cleared(stageId: Int): Boolean = (stageStars[stageId] ?: 0) > 0

    fun GameSave.isUnlocked(stageId: Int): Boolean = stageId == 1 || cleared(stageId - 1)

    /** The first stage the hero has not beaten yet. The story has no last stage. */
    fun GameSave.nextStage(): Stage {
        var id = 1
        while (cleared(id)) id++
        return GameData.stage(id)
    }

    fun starsFor(hpFraction: Float): Int = when {
        hpFraction >= 0.6f -> 3
        hpFraction >= 0.3f -> 2
        else -> 1
    }

    // ---- Saves from older versions -------------------------------------------------------

    /**
     * Brings a stored save up to date. Version 2 rebuilt the map around multi-monster stages,
     * so stars earned on the old one no longer describe anything: the hero keeps level, gold,
     * stats and wardrobe (including boss drops already won) and walks the new map from the start.
     */
    fun GameSave.migrated(): GameSave {
        if (version >= SAVE_VERSION) return this
        if (!onboarded) return copy(version = SAVE_VERSION)
        val oldBossDrops = mapOf(5 to listOf("o_armor", "a_helm"), 10 to listOf("o_ninja", "w_staff"), 15 to listOf("o_champ", "a_crown"))
        val kept = oldBossDrops.filterKeys { (stageStars[it] ?: 0) > 0 }.values.flatten()
        return copy(
            version = SAVE_VERSION,
            stageStars = emptyMap(),
            ownedCosmetics = ownedCosmetics + kept,
            questProgress = emptyMap(),
            questsClaimed = emptySet(),
        )
    }

    // ---- Daily quests -------------------------------------------------------------------

    const val QUEST_REPS = "reps"
    const val QUEST_WINS = "wins"
    const val QUEST_COMBO = "combo"
    const val QUEST_PERFECT = "perfect"
    const val QUEST_KILLS = "kills"
    const val QUEST_POWER = "power"

    /** Three quests a day: reps of one move sized to the hero, and two picked from the rest. */
    fun dailyQuests(day: Long, save: GameSave): List<Quest> {
        val rng = Random(day)
        val level = save.level()
        val ex = Exercise.entries[rng.nextInt(Exercise.entries.size)]
        val reps = (save.tested(ex) * 2).coerceAtLeast(8)
        val combo = (8 + level / 2).coerceAtMost(20)
        val perfect = (5 + level / 2).coerceAtMost(15)
        val others = listOf(
            Quest(QUEST_WINS, "Win 2 battles", "ic_sword", 2, 50, 40),
            Quest(QUEST_COMBO, "Reach a ${combo}x combo", "ic_flame", combo, 30, 30),
            Quest(QUEST_PERFECT, "Land $perfect perfect reps", "ic_star", perfect, 40, 30),
            Quest(QUEST_KILLS, "Defeat 6 monsters", "ic_skull", 6, 50, 40),
            Quest(QUEST_POWER, "Unleash 3 skills", "ic_bolt", 3, 40, 30),
        ).shuffled(rng).take(2)
        return listOf(Quest(QUEST_REPS, "Do $reps ${ex.label.lowercase()}", ex.art, reps, 40, 30, ex)) + others
    }

    /**
     * Brings the save to [day]: spends streak freezes on any days missed, and clears quest
     * progress when the calendar day has changed.
     */
    fun GameSave.rolledToDay(day: Long): GameSave {
        val frozen = frozenThrough(day)
        return if (frozen.questDay == day) frozen
        else frozen.copy(questDay = day, questProgress = emptyMap(), questsClaimed = emptySet())
    }

    fun GameSave.questProgress(q: Quest): Int = (questProgress[q.id] ?: 0).coerceAtMost(q.target)

    fun GameSave.canClaim(q: Quest): Boolean = q.id !in questsClaimed && questProgress(q) >= q.target

    fun GameSave.claimQuest(q: Quest): GameSave =
        if (!canClaim(q)) this
        else copy(gold = gold + q.rewardGold, xp = xp + q.rewardXp, questsClaimed = questsClaimed + q.id)

    // ---- Trophies ------------------------------------------------------------------------

    fun GameSave.trophyProgress(t: Trophy): Int = t.progress(this).coerceAtMost(t.target)

    fun GameSave.canClaim(t: Trophy): Boolean = t.id !in trophiesClaimed && t.progress(this) >= t.target

    fun GameSave.claimTrophy(t: Trophy): GameSave =
        if (!canClaim(t)) this else copy(gold = gold + t.rewardGold, trophiesClaimed = trophiesClaimed + t.id)

    // ---- Shop and wardrobe ---------------------------------------------------------------

    fun GameSave.buy(relic: Relic): GameSave =
        if (relic.id in relics || gold < relic.price) this
        else copy(gold = gold - relic.price, relics = relics + relic.id)

    fun GameSave.owns(c: Cosmetic): Boolean = c.id in ownedCosmetics || when (val u = c.unlock) {
        Unlock.Free -> true
        is Unlock.Gold -> false
        is Unlock.Boss -> cleared(u.stageId)
        is Unlock.Level -> level() >= u.level
    }

    fun unlockText(c: Cosmetic): String = when (val u = c.unlock) {
        Unlock.Free -> "Free"
        is Unlock.Gold -> "${u.price} gold"
        is Unlock.Boss -> "Beat ${GameData.stage(u.stageId).mob.name}"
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

    fun GameSave.gauntletUnlocked(): Boolean = cleared(GameData.GAUNTLET_UNLOCK_STAGE)

    /** Stores fitness numbers from the test or a preset, and starts the rating afresh. */
    fun GameSave.calibrated(measured: Map<Exercise, Int>): GameSave =
        copy(fitness = Difficulty.complete(measured), calibrated = true, rating = 1f)

    // ---- Battle results -----------------------------------------------------------------

    fun applyResult(save0: GameSave, result: BattleResult, today: Long): Pair<GameSave, RewardSummary> {
        val save = save0.rolledToDay(today)
        val totalReps = result.reps.values.sum()
        val stage = result.stage
        val gauntlet = stage?.isGauntlet == true
        val daily = stage?.isDaily == true
        val wonStage = stage != null && !gauntlet && result.won
        // The daily boss pays once per day and never counts as a map stage.
        val firstClear = wonStage && if (daily) !save.dailyBossDone(today) else (save.stageStars[stage.id] ?: 0) == 0

        // Work done, in sets: the same effort earns the same reward whatever the hero's fitness.
        val effort = result.reps.entries.sumOf { (ex, n) -> (n / save.capacity(ex)).toDouble() }.toFloat()
        // Practice against the dummy is worth a fraction of a real fight.
        val share = if (stage == null) TRAINING_SHARE else 1f
        var xpGain = ((effort * XP_PER_SET + result.perfects * XP_PER_PERFECT) * share).roundToInt()
        var goldGain = 0
        var stars = 0
        when {
            wonStage -> {
                stars = starsFor(result.heroHpFraction)
                xpGain += stage.xpReward
                goldGain = when {
                    daily -> if (firstClear) stage.goldReward else 0
                    else -> stage.goldReward * if (firstClear) 2 else 1
                }
            }
            gauntlet -> {
                xpGain += result.kills * 6
                goldGain = result.kills * (8 + stage.level / 4)
            }
            stage == null -> goldGain = (effort * 4).roundToInt()
        }
        if (GameData.RELIC_COIN in save.relics) goldGain = (goldGain * 1.25f).roundToInt()

        val newStatXp = save.statXp.toMutableMap()
        val newTotals = save.totalReps.toMutableMap()
        val statUps = mutableListOf<Pair<Exercise, Int>>()
        val statCeiling = statXpForLevel(save.statCap())
        for ((ex, n) in result.reps) {
            if (n <= 0) continue
            val had = newStatXp[ex] ?: 0f
            val before = statLevel(had)
            newStatXp[ex] = maxOf(had, (had + n * STAT_PER_SET * share / save.capacity(ex)).coerceAtMost(statCeiling))
            newTotals[ex] = (newTotals[ex] ?: 0) + n
            val after = statLevel(newStatXp[ex] ?: 0f)
            if (after > before) statUps += ex to after
        }

        val progress = save.questProgress.toMutableMap()
        fun add(id: String, n: Int) { progress[id] = (progress[id] ?: 0) + n }
        dailyQuests(today, save).first { it.id == QUEST_REPS }.exercise?.let { add(QUEST_REPS, result.reps[it] ?: 0) }
        if (wonStage) add(QUEST_WINS, 1)
        add(QUEST_PERFECT, result.perfects)
        add(QUEST_KILLS, result.kills)
        add(QUEST_POWER, result.powerStrikes)
        progress[QUEST_COMBO] = maxOf(progress[QUEST_COMBO] ?: 0, result.bestCombo)


        val record = SessionRecord(
            day = today,
            title = when {
                gauntlet -> "Gauntlet · wave ${result.kills + 1}"
                else -> stage?.mob?.name ?: "Training"
            },
            art = stage?.takeIf { !gauntlet }?.mob?.art ?: if (gauntlet) "ic_tower" else "mob_dummy",
            won = result.won || gauntlet,
            reps = totalReps,
            xp = xpGain,
        )

        val newStars = if (wonStage && !daily) {
            save.stageStars + (stage.id to maxOf(save.stageStars[stage.id] ?: 0, stars))
        } else save.stageStars
        val newRecord = gauntlet && result.kills > save.bestGauntlet
        val rating = save.ratingAfter(result, stars)

        val worked = save.withWork(today, effort)
        val extended = worked.lastActiveDay == today && save.lastActiveDay != today
        val updated = worked.copy(
            xp = save.xp + xpGain,
            gold = save.gold + goldGain,
            statXp = newStatXp,
            totalReps = newTotals,
            stageStars = newStars,
            questProgress = progress,
            battlesWon = save.battlesWon + if (wonStage) 1 else 0,
            bestCombo = maxOf(save.bestCombo, result.bestCombo),
            history = if (totalReps > 0) (listOf(record) + save.history).take(MAX_HISTORY) else save.history,
            dailyBossDay = if (wonStage && daily) today else save.dailyBossDay,
            rating = rating,
            dayLog = if (totalReps > 0) {
                (save.dayLog + (today to (save.dayLog[today] ?: 0) + totalReps)).filterKeys { it > today - DAY_LOG_DAYS }
            } else save.dayLog,
            totalPerfects = save.totalPerfects + result.perfects,
            monstersDefeated = save.monstersDefeated + result.kills,
            activeMs = save.activeMs + result.durationMs,
            bestGauntlet = maxOf(save.bestGauntlet, if (gauntlet) result.kills else 0),
        )
        val summary = RewardSummary(
            result = result,
            xpGained = xpGain,
            goldGained = goldGain,
            stars = stars,
            firstClear = firstClear,
            levelBefore = save.level(),
            levelAfter = updated.level(),
            statLevelUps = statUps,
            streak = updated.streak,
            streakExtended = extended,
            goalMet = !save.goalMet(today) && updated.goalMet(today),
            raidSets = effort,
            newItems = GameData.cosmetics.filter { updated.owns(it) && !save.owns(it) },
            ratingBefore = save.rating,
            ratingAfter = rating,
            newRecord = newRecord,
            newTrophies = GameData.trophies.filter { updated.canClaim(it) && !save.canClaim(it) },
        )
        return updated to summary
    }

    // ---- Logged workouts ----------------------------------------------------------------

    /**
     * Logs a workout done away from the camera. Each working set counts as a set of effort for
     * the stat its lift trains: it earns experience, gold and stat points, counts toward the
     * daily goal and the streak, hits the raid boss, and can set personal records.
     */
    fun applyLog(save0: GameSave, entries0: List<LogEntry>, today: Long): Pair<GameSave, LogSummary> {
        val save = save0.rolledToDay(today)
        val entries = entries0.map { e -> e.copy(sets = e.sets.take(Gym.MAX_SETS).filter { Gym.effort(e.kind, it) > 0f }.map { it.copy(done = true) }) }
            .filter { it.sets.isNotEmpty() }
        val sets = entries.sumOf { effort(it).toDouble() }.toFloat()
        val xpGain = (sets * Gym.XP_PER_SET).roundToInt()
        val goldGain = (sets * Gym.GOLD_PER_SET).roundToInt()

        val newStatXp = save.statXp.toMutableMap()
        val statUps = mutableListOf<Pair<Exercise, Int>>()
        val ceiling = statXpForLevel(save.statCap())
        for ((stat, statSets) in entries.groupBy { it.stat }.mapValues { (_, es) -> es.sumOf { effort(it).toDouble() }.toFloat() }) {
            val had = newStatXp[stat] ?: 0f
            val before = statLevel(had)
            newStatXp[stat] = maxOf(had, (had + statSets * STAT_PER_SET).coerceAtMost(ceiling))
            val after = statLevel(newStatXp[stat] ?: 0f)
            if (after > before) statUps += stat to after
        }

        val bests = save.bests.toMutableMap()
        val customBests = save.customBests.toMutableMap()
        val records = mutableListOf<Pair<String, String>>()
        for (e in entries) {
            if (e.custom != null) {
                val (best, beaten) = Gym.records(customBests[e.key], e, today, save.useKg)
                customBests[e.key] = best
                beaten.forEach { records += e.label to it }
            } else {
                val (best, beaten) = Gym.records(bests[e.lift], e, today, save.useKg)
                bests[e.lift] = best
                beaten.forEach { records += e.label to it }
            }
        }

        // Bodyweight moves the camera also counts feed today's rep quest and the rep totals.
        val camera = mapOf(Lift.PUSHUP to Exercise.PUSHUP, Lift.AIR_SQUAT to Exercise.SQUAT, Lift.SITUP to Exercise.SITUP, Lift.JACKS to Exercise.JACK)
        val reps = entries.mapNotNull { e -> (if (e.custom == null) camera[e.lift] else null)?.let { it to e.sets.sumOf { s -> s.reps } } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        val progress = save.questProgress.toMutableMap()
        dailyQuests(today, save).first { it.id == QUEST_REPS }.exercise?.let { ex ->
            reps[ex]?.let { progress[QUEST_REPS] = (progress[QUEST_REPS] ?: 0) + it }
        }
        val totals = save.totalReps.toMutableMap()
        reps.forEach { (ex, n) -> totals[ex] = (totals[ex] ?: 0) + n }
        val totalReps = reps.values.sum()

        val worked = save.withWork(today, sets)
        val updated = worked.copy(
            xp = save.xp + xpGain,
            gold = save.gold + goldGain,
            statXp = newStatXp,
            totalReps = totals,
            questProgress = progress,
            bests = bests,
            customBests = customBests,
            draftLog = null,
            workouts = if (entries.isEmpty()) save.workouts else (listOf(WorkoutLog(today, entries)) + save.workouts).take(Gym.MAX_WORKOUTS),
            workoutsLogged = save.workoutsLogged + if (entries.isEmpty()) 0 else 1,
            recordsSet = save.recordsSet + records.size,
            dayLog = if (totalReps > 0) {
                (save.dayLog + (today to (save.dayLog[today] ?: 0) + totalReps)).filterKeys { it > today - DAY_LOG_DAYS }
            } else save.dayLog,
            history = if (entries.isEmpty()) save.history else (listOf(
                SessionRecord(today, "Logged workout", "ic_dumbbell", true, totalReps, xpGain)
            ) + save.history).take(MAX_HISTORY),
        )
        return updated to LogSummary(
            sets = sets,
            xpGained = xpGain,
            goldGained = goldGain,
            records = records,
            statLevelUps = statUps,
            levelBefore = save.level(),
            levelAfter = updated.level(),
            streak = updated.streak,
            streakExtended = updated.lastActiveDay == today && save.lastActiveDay != today,
            goalMet = !save.goalMet(today) && updated.goalMet(today),
        )
    }
}
