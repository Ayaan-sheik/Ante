package com.ayaan.gamblingmytime.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayaan.gamblingmytime.data.settings.SettingsStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val settingsStore: SettingsStore) : ViewModel() {

    val soundHapticsEnabled: StateFlow<Boolean> = settingsStore.soundHapticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsStore.DEFAULT_SOUND_HAPTICS_ENABLED)

    val winningsCapMultiplier: StateFlow<Double> = settingsStore.winningsCapMultiplier
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsStore.DEFAULT_WINNINGS_CAP_MULTIPLIER)

    fun setSoundHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSoundHapticsEnabled(enabled) }
    }

    fun setWinningsCapMultiplier(multiplier: Double) {
        viewModelScope.launch { settingsStore.setWinningsCapMultiplier(multiplier) }
    }

    class Factory(private val settingsStore: SettingsStore) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsStore) as T
    }
}
