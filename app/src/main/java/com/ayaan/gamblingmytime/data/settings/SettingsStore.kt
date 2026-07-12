package com.ayaan.gamblingmytime.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "gamblingmytime_settings")

/**
 * Holds simple app-wide gambling settings backed by Jetpack DataStore.
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val WINNINGS_CAP_MULTIPLIER = doublePreferencesKey("winnings_cap_multiplier")
        val SOUND_HAPTICS_ENABLED = booleanPreferencesKey("sound_haptics_enabled")
    }

    companion object {
        const val DEFAULT_WINNINGS_CAP_MULTIPLIER = 3.0
        const val DEFAULT_SOUND_HAPTICS_ENABLED = true
    }

    /** Max multiple of the daily limit a user may accumulate via winnings. */
    val winningsCapMultiplier: Flow<Double> = context.dataStore.data.map { prefs ->
        prefs[Keys.WINNINGS_CAP_MULTIPLIER] ?: DEFAULT_WINNINGS_CAP_MULTIPLIER
    }

    suspend fun setWinningsCapMultiplier(multiplier: Double) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WINNINGS_CAP_MULTIPLIER] = multiplier
        }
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
}
