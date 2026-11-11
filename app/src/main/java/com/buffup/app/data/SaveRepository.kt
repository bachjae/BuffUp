package com.buffup.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.buffup.app.game.GameSave
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore("buffup")

/** Stores the whole save as one JSON string. It is small, and one key keeps writes atomic. */
class SaveRepository(private val context: Context) {
    private val key = stringPreferencesKey("save")
    private val json = Json { ignoreUnknownKeys = true; allowStructuredMapKeys = true; coerceInputValues = true }

    suspend fun load(): GameSave {
        val raw = context.dataStore.data.first()[key] ?: return GameSave()
        // A save that no longer parses is unrecoverable; start fresh rather than crash on launch.
        return runCatching { json.decodeFromString<GameSave>(raw) }.getOrElse { GameSave() }
    }

    suspend fun store(save: GameSave) {
        context.dataStore.edit { it[key] = json.encodeToString(GameSave.serializer(), save) }
    }
}
