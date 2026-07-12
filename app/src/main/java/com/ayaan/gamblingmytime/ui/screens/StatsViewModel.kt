package com.ayaan.gamblingmytime.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.domain.stats.StatsAggregator
import com.ayaan.gamblingmytime.domain.stats.StatsSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val LAST_N_DAYS = 7L

class StatsViewModel(repository: EconomyRepository) : ViewModel() {

    val lifetimeStats: StateFlow<StatsSummary> = combine(
        repository.observeWagerHistory(),
        repository.observeAllDailyLedgers()
    ) { wagers, ledgers ->
        StatsAggregator.aggregate(wagers, bustsCount = ledgers.count { it.busted })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsSummary.EMPTY)

    val last7DaysStats: StateFlow<StatsSummary> = combine(
        repository.observeWagerHistorySince(LAST_N_DAYS),
        repository.observeDailyLedgersSince(LAST_N_DAYS)
    ) { wagers, ledgers ->
        StatsAggregator.aggregate(wagers, bustsCount = ledgers.count { it.busted })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsSummary.EMPTY)

    class Factory(private val repository: EconomyRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            StatsViewModel(repository) as T
    }
}
