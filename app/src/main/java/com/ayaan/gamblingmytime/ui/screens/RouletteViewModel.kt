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
import com.ayaan.gamblingmytime.games.RouletteBet
import com.ayaan.gamblingmytime.games.RouletteEngine
import com.ayaan.gamblingmytime.games.RouletteRoundResult
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class RouletteViewModel(
    private val repository: EconomyRepository,
    private val packageName: String,
    private val engine: RouletteEngine = RouletteEngine()
) : ViewModel() {

    val economyState: StateFlow<EconomyState?> = repository.observeEconomyState(packageName)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var wagerMinutes: Int by mutableStateOf(1)
        private set
    var selectedBet: RouletteBet by mutableStateOf(RouletteBet.ColorBet(com.ayaan.gamblingmytime.games.PocketColor.RED))
        private set
    var lastResult: RouletteRoundResult? by mutableStateOf(null)
        private set
    var tableLimitMessage: String? by mutableStateOf(null)
        private set
    var bustedOut: Boolean by mutableStateOf(false)
        private set

    fun setWager(minutes: Int) {
        wagerMinutes = minutes
    }

    fun selectBet(bet: RouletteBet) {
        selectedBet = bet
        lastResult = null
    }

    fun spin() {
        val max = economyState.value?.wagerableMinutes ?: return
        if (max <= 0) return
        val wager = wagerMinutes.coerceIn(1, max)
        tableLimitMessage = null
        tick()
        val roundId = UUID.randomUUID().toString()
        val result = engine.spinAndSettle(selectedBet, wager)
        lastResult = result
        viewModelScope.launch {
            val outcome = runCatching { repository.applyWagerResult(
                packageName,
                GAME_NAME,
                wager,
                result.outcomeMinutes,
                roundId = roundId,
                disclosedOdds = "European single-zero wheel; displayed payout applies"
            ) }.getOrElse {
                tableLimitMessage = "The wager could not be settled. Restore protection and try again."
                return@launch
            }
            tableLimitMessage = if (outcome.clamped) "Table limit reached — winnings capped." else null
            if (outcome.busted) {
                bustedOut = true
            } else {
                playOutcomeFeedback(outcome.appliedOutcomeMinutes)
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

    fun newRound() {
        lastResult = null
        tableLimitMessage = null
    }

    class Factory(
        private val repository: EconomyRepository,
        private val packageName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RouletteViewModel(repository, packageName) as T
    }

    companion object {
        const val GAME_NAME = "Roulette"
    }
}
