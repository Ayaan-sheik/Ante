package com.ayaan.gamblingmytime.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayaan.gamblingmytime.data.settings.SettingsStore
import com.ayaan.gamblingmytime.ui.theme.AnteThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val settingsStore: SettingsStore) : ViewModel() {

    val soundHapticsEnabled: StateFlow<Boolean> = settingsStore.soundHapticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsStore.DEFAULT_SOUND_HAPTICS_ENABLED)

    val themeMode: StateFlow<AnteThemeMode> = settingsStore.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsStore.DEFAULT_THEME_MODE)

    val reducedMotion: StateFlow<Boolean> = settingsStore.reducedMotion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsStore.DEFAULT_REDUCED_MOTION)

    fun setSoundHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSoundHapticsEnabled(enabled) }
    }

    fun setThemeMode(mode: AnteThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setReducedMotion(enabled) }
    }

    class Factory(private val settingsStore: SettingsStore) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsStore) as T
    }
}
