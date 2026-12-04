package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "anime_color_prefs")

data class UserPreferences(
    val autoSwitchColor: Boolean = true,
    val hapticsEnabled: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {
    private val autoSwitchKey = booleanPreferencesKey("auto_switch_color")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            autoSwitchColor = prefs[autoSwitchKey] ?: true,
            hapticsEnabled = prefs[hapticsKey] ?: true
        )
    }

    suspend fun setAutoSwitchColor(enabled: Boolean) {
        context.dataStore.edit { it[autoSwitchKey] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[hapticsKey] = enabled }
    }
}
