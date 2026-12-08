package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.RepeatModeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonicaDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonica_prefs")

data class UserPlaybackPrefs(
    val darkTheme: Boolean = true,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.ALL,
    val eqEnabled: Boolean = false,
    val eqPreset: Int = 0,
    val bassBoost: Int = 250,
)

class PlayerPreferences(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = intPreferencesKey("eq_preset")
        val BASS_BOOST = intPreferencesKey("bass_boost")
    }

    val prefsFlow: Flow<UserPlaybackPrefs> = context.sonicaDataStore.data.map { prefs ->
        val repeatOrdinal = prefs[Keys.REPEAT_MODE] ?: RepeatModeState.ALL.ordinal
        UserPlaybackPrefs(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false,
            repeatMode = RepeatModeState.entries.getOrElse(repeatOrdinal) { RepeatModeState.ALL },
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPreset = prefs[Keys.EQ_PRESET] ?: 0,
            bassBoost = prefs[Keys.BASS_BOOST] ?: 250,
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.sonicaDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setShuffle(enabled: Boolean) {
        context.sonicaDataStore.edit { it[Keys.SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeState) {
        context.sonicaDataStore.edit { it[Keys.REPEAT_MODE] = mode.ordinal }
    }

    suspend fun setEqSettings(enabled: Boolean, preset: Int, bassBoost: Int) {
        context.sonicaDataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = preset
            it[Keys.BASS_BOOST] = bassBoost
        }
    }
}
