package com.ayaan.gamblingmytime.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ayaan.gamblingmytime.ui.theme.AnteThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "gamblingmytime_settings")

/**
 * Holds presentation-only preferences. Enforcement policy belongs in encrypted Room.
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val SOUND_HAPTICS_ENABLED = booleanPreferencesKey("sound_haptics_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }

    companion object {
        const val DEFAULT_SOUND_HAPTICS_ENABLED = true
        val DEFAULT_THEME_MODE = AnteThemeMode.CAPPUCCINO
        const val DEFAULT_REDUCED_MOTION = false
    }

    /** Whether [com.ayaan.gamblingmytime.feedback.GameFeedback] haptics/tones fire. Default on. */
    val soundHapticsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SOUND_HAPTICS_ENABLED] ?: DEFAULT_SOUND_HAPTICS_ENABLED
    }

    suspend fun setSoundHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOUND_HAPTICS_ENABLED] = enabled
        }
    }

    val themeMode: Flow<AnteThemeMode> = context.dataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { stored ->
            AnteThemeMode.entries.firstOrNull { it.name == stored }
        } ?: DEFAULT_THEME_MODE
    }

    suspend fun setThemeMode(mode: AnteThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    val reducedMotion: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.REDUCED_MOTION] ?: DEFAULT_REDUCED_MOTION
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }
}
