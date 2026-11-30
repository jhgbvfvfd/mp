package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kpzi_user_prefs")

class UserPreferencesRepository(private val context: Context) {
    private val keyPlayerId = stringPreferencesKey("player_id")
    private val keyPlayerName = stringPreferencesKey("player_name")

    val userProfile: Flow<UserProfile> = context.dataStore.data.map { prefs ->
        val id = prefs[keyPlayerId] ?: ""
        val name = prefs[keyPlayerName]?.takeIf { it.isNotBlank() } ?: "Kpzi"
        UserProfile(playerId = id, playerName = name)
    }

    suspend fun ensurePlayerId(): UserProfile {
        val current = context.dataStore.data.first()
        val existingId = current[keyPlayerId]
        val existingName = current[keyPlayerName]?.takeIf { it.isNotBlank() } ?: "Kpzi"
        if (!existingId.isNullOrBlank()) {
            return UserProfile(existingId, existingName)
        }
        val generatedId = "player_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        context.dataStore.edit { prefs ->
            prefs[keyPlayerId] = generatedId
            if (prefs[keyPlayerName].isNullOrBlank()) {
                prefs[keyPlayerName] = existingName
            }
        }
        return UserProfile(generatedId, existingName)
    }

    suspend fun updatePlayerName(newName: String) {
        val clean = newName.trim().take(24)
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            prefs[keyPlayerName] = clean
        }
    }
}
