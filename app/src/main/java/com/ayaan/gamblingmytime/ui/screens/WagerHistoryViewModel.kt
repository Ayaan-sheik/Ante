package com.ayaan.gamblingmytime.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.data.repository.WagerHistoryEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class TodayTotals(val wonMinutes: Int, val lostMinutes: Int)

class WagerHistoryViewModel(repository: EconomyRepository) : ViewModel() {

    val history: StateFlow<List<WagerHistoryEntry>> = repository.observeWagerHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todayTotals: StateFlow<TodayTotals> = repository.observeTodayWagerHistory()
        .map { entries ->
            TodayTotals(
                wonMinutes = entries.filter { it.outcomeMinutes > 0 }.sumOf { it.outcomeMinutes },
                lostMinutes = entries.filter { it.outcomeMinutes < 0 }.sumOf { -it.outcomeMinutes }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayTotals(0, 0))

    class Factory(private val repository: EconomyRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            WagerHistoryViewModel(repository) as T
    }
}
