package com.buffup.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.buffup.app.data.SaveRepository
import com.buffup.app.game.Daily
import com.buffup.app.game.Daily.claimLoot
import com.buffup.app.game.Daily.claimRaid
import com.buffup.app.game.Daily.loot
import com.buffup.app.game.Daily.lootReady
import com.buffup.app.game.Daily.raidReady
import com.buffup.app.game.Daily.withGoal
import com.buffup.app.game.CustomLift
import com.buffup.app.game.Gym
import com.buffup.app.game.LogEntry
import com.buffup.app.game.LogSummary
import com.buffup.app.game.Loot
import com.buffup.app.notify.Reminders
import com.buffup.app.game.BattleResult
import com.buffup.app.game.Cosmetic
import com.buffup.app.game.Difficulty.nudged
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.buy
import com.buffup.app.game.Progression.buyCosmetic
import com.buffup.app.game.Progression.calibrated
import com.buffup.app.game.Progression.claimQuest
import com.buffup.app.game.Progression.claimTrophy
import com.buffup.app.game.Progression.migrated
import com.buffup.app.game.Progression.rolledToDay
import com.buffup.app.game.Progression.wear
import com.buffup.app.game.Quest
import com.buffup.app.game.Relic
import com.buffup.app.game.RewardSummary
import com.buffup.app.game.Trophy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SaveRepository(app)
    private val _save = MutableStateFlow<GameSave?>(null)

    /** Null until the stored save has been read. */
    val save: StateFlow<GameSave?> = _save

    init {
        viewModelScope.launch {
            val loaded = repo.load().migrated().rolledToDay(today())
            _save.value = loaded
            sideEffects(null, loaded)
        }
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    private fun update(change: (GameSave) -> GameSave) {
        val next = change(_save.value ?: return)
        val before = _save.value
        _save.value = next
        viewModelScope.launch { repo.store(next) }
        sideEffects(before, next)
    }

    /** Keeps the widget and reminders in step with the save. */
    private fun sideEffects(before: GameSave?, next: GameSave) {
        val app = getApplication<Application>()
        runCatching { Reminders.updateWidgets(app, next) }
        if (before == null || before.remindersOn != next.remindersOn || before.reminderMinutes != next.reminderMinutes ||
            before.onboarded != next.onboarded || before.goalSets != next.goalSets
        ) runCatching { Reminders.schedule(app, next) }
    }

    /** [fitness] is a preset the player picked, or null if they chose to take the test instead. */
    fun finishOnboarding(name: String, look: HeroLook, fitness: Map<Exercise, Int>?) = update {
        val named = it.copy(heroName = name.trim().ifEmpty { "Hero" }, look = look, onboarded = true)
        if (fitness != null) named.calibrated(fitness) else named
    }

    fun setFitness(measured: Map<Exercise, Int>, enter: Map<Exercise, Float> = emptyMap()) =
        update { it.calibrated(measured).let { s -> s.copy(repEnter = s.repEnter + enter) } }

    fun nudgeDifficulty(harder: Boolean) = update { it.nudged(harder) }

    fun setLook(look: HeroLook) = update { it.copy(look = look) }

    fun wear(item: Cosmetic) = update { it.wear(item) }

    fun buyCosmetic(item: Cosmetic) = update { it.buyCosmetic(item) }

    fun claim(quest: Quest) = update { it.claimQuest(quest) }

    fun claim(trophy: Trophy) = update { it.claimTrophy(trophy) }

    /** Opens today's loot box, or returns null if it isn't ready. */
    fun claimLoot(): Loot? {
        val current = _save.value ?: return null
        if (!current.lootReady(today())) return null
        val loot = current.loot(today())
        update { it.claimLoot(today()) }
        return loot
    }

    fun claimRaid() = update { if (it.raidReady(today())) it.claimRaid(today()) else it }

    fun setGoal(sets: Int) = update { it.rolledToDay(today()).withGoal(sets, today()) }

    fun setUnits(kg: Boolean) = update { it.copy(useKg = kg) }

    fun setReminders(on: Boolean) = update { it.copy(remindersOn = on) }

    fun setReminderTime(minutes: Int) = update { it.copy(reminderMinutes = minutes.coerceIn(0, 24 * 60 - 1)) }

    fun dismissFreezeNotice() = update { it.copy(freezeNotice = 0) }

    fun logWorkout(entries: List<LogEntry>): LogSummary? {
        val current = _save.value ?: return null
        val (next, summary) = Progression.applyLog(current, entries, today())
        if (summary.sets <= 0f) return null
        update { next }
        return summary
    }

    private var draftJob: kotlinx.coroutines.Job? = null

    /**
     * Keeps the workout being logged in the save, so closing the app or the system killing it
     * loses nothing. Stored after a short pause, since every keystroke changes it.
     */
    fun setDraft(entries: List<LogEntry>?) {
        val current = _save.value ?: return
        val next = current.copy(draftLog = entries?.takeIf { it.isNotEmpty() })
        if (next == current) return
        _save.value = next
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            kotlinx.coroutines.delay(400)
            repo.store(_save.value ?: return@launch)
        }
    }

    fun addCustomLift(lift: CustomLift) = update { save ->
        save.copy(customLifts = (listOf(lift) + save.customLifts).distinctBy { Gym.customKey(it.name) }.take(Gym.MAX_CUSTOM))
    }

    fun setRestSeconds(seconds: Int) = update { it.copy(restSeconds = seconds.coerceIn(Gym.MIN_REST, Gym.MAX_REST)) }

    /** Corrects a past workout. Records follow the fix; experience already earned stays. */
    fun editWorkout(index: Int, entries: List<LogEntry>) = update { Gym.editWorkout(it, index, entries) }

    fun buy(relic: Relic) = update { it.buy(relic) }

    fun setVoice(on: Boolean) = update { it.copy(voiceEnabled = on) }

    fun setFrontCamera(front: Boolean) = update { it.copy(frontCamera = front) }

    fun setAutoMove(on: Boolean) = update { it.copy(autoMove = on) }

    fun refreshDay() = update { it.rolledToDay(today()) }

    fun applyResult(result: BattleResult): RewardSummary? {
        val current = _save.value ?: return null
        val (next, summary) = Progression.applyResult(current, result, today())
        update { next.copy(repEnter = next.repEnter + result.repEnter) }
        return summary
    }
}
