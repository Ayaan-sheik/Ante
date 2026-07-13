package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.domain.economy.EconomyState
import com.ayaan.gamblingmytime.feedback.GameFeedback
import com.ayaan.gamblingmytime.games.CoinFlipEngine
import com.ayaan.gamblingmytime.games.CoinFlipState
import com.ayaan.gamblingmytime.games.CoinSide
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class CoinFlipViewModel(
    private val repository: EconomyRepository,
    private val packageName: String,
    private val engine: CoinFlipEngine = CoinFlipEngine()
) : ViewModel() {

    val economyState: StateFlow<EconomyState?> = repository.observeEconomyState(packageName)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var flipState: CoinFlipState? by mutableStateOf(null)
        private set
    var wagerMinutes: Int by mutableStateOf(1)
        private set
    var tableLimitMessage: String? by mutableStateOf(null)
        private set
    var bustedOut: Boolean by mutableStateOf(false)
        private set
    private var roundId: String? = null

    fun setWager(minutes: Int) {
        wagerMinutes = minutes
    }

    fun startFlip(pick: CoinSide) {
        val max = economyState.value?.wagerableMinutes ?: return
        if (max <= 0) return
        val wager = wagerMinutes.coerceIn(1, max)
        tableLimitMessage = null
        roundId = UUID.randomUUID().toString()
        tick()
        val state = engine.startFlip(wager, pick)
        flipState = state
        if (!state.active) settle(state)
    }

    fun ride(pick: CoinSide) {
        val current = flipState ?: return
        if (!current.active) return
        tick()
        val state = engine.ride(current, pick)
        flipState = state
        if (!state.active) settle(state)
    }

    fun cashOut() {
        val current = flipState ?: return
        if (!current.active) return
        val state = engine.cashOut(current)
        flipState = state
        settle(state)
    }

    fun newRound() {
        flipState = null
        roundId = null
        tableLimitMessage = null
    }

    private fun settle(state: CoinFlipState) {
        val outcome = state.outcomeMinutes ?: return
        viewModelScope.launch {
            val result = runCatching { repository.applyWagerResult(
                packageName,
                GAME_NAME,
                state.initialWagerMinutes,
                outcome,
                roundId = roundId ?: return@launch,
                disclosedOdds = "Each flip is 50/50; a ride risks the accumulated pot"
            ) }.getOrElse {
                tableLimitMessage = "The wager could not be settled. Restore protection and try again."
                return@launch
            }
            tableLimitMessage = if (result.clamped) "Table limit reached — winnings capped." else null
            if (result.busted) {
                bustedOut = true
            } else {
                playOutcomeFeedback(result.appliedOutcomeMinutes)
            }
        }
    }

    /** Fires the win/loss haptic+tone; bust has its own feedback in BustInterstitial. */
    private suspend fun playOutcomeFeedback(outcomeMinutes: Int) {
        val enabled = AppContainer.settingsStore().soundHapticsEnabled.first()
        val context = AppContainer.appContext()
        when {
            outcomeMinutes > 0 -> GameFeedback.win(context, enabled)
            outcomeMinutes < 0 -> GameFeedback.loss(context, enabled)
        }
    }

    private fun tick() {
        viewModelScope.launch {
            GameFeedback.tick(AppContainer.appContext(), AppContainer.settingsStore().soundHapticsEnabled.first())
        }
    }

    class Factory(
        private val repository: EconomyRepository,
        private val packageName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CoinFlipViewModel(repository, packageName) as T
    }

    companion object {
        const val GAME_NAME = "Coin Flip"
    }
}
