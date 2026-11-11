package com.buffup.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.buffup.app.data.SaveRepository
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
import com.buffup.app.game.Progression.claimChest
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
        viewModelScope.launch { _save.value = repo.load().migrated().rolledToDay(today()) }
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    private fun update(change: (GameSave) -> GameSave) {
        val next = change(_save.value ?: return)
        _save.value = next
        viewModelScope.launch { repo.store(next) }
    }

    /** [fitness] is a preset the player picked, or null if they chose to take the test instead. */
    fun finishOnboarding(name: String, look: HeroLook, fitness: Map<Exercise, Int>?) = update {
        val named = it.copy(heroName = name.trim().ifEmpty { "Hero" }, look = look, onboarded = true)
        if (fitness != null) named.calibrated(fitness) else named
    }

    fun setFitness(measured: Map<Exercise, Int>) = update { it.calibrated(measured) }

    fun nudgeDifficulty(harder: Boolean) = update { it.nudged(harder) }

    fun setLook(look: HeroLook) = update { it.copy(look = look) }

    fun wear(item: Cosmetic) = update { it.wear(item) }

    fun buyCosmetic(item: Cosmetic) = update { it.buyCosmetic(item) }

    fun claim(quest: Quest) = update { it.claimQuest(quest) }

    fun claim(trophy: Trophy) = update { it.claimTrophy(trophy) }

    fun claimChest() = update { it.claimChest(today()) }

    fun buy(relic: Relic) = update { it.buy(relic) }

    fun setVoice(on: Boolean) = update { it.copy(voiceEnabled = on) }

    fun setFrontCamera(front: Boolean) = update { it.copy(frontCamera = front) }

    fun setAutoMove(on: Boolean) = update { it.copy(autoMove = on) }

    fun refreshDay() = update { it.rolledToDay(today()) }

    fun applyResult(result: BattleResult): RewardSummary? {
        val current = _save.value ?: return null
        val (next, summary) = Progression.applyResult(current, result, today())
        update { next }
        return summary
    }
}
