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
import com.ayaan.gamblingmytime.games.BlackjackEngine
import com.ayaan.gamblingmytime.games.BlackjackPhase
import com.ayaan.gamblingmytime.games.BlackjackRoundState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class BlackjackViewModel(
    private val repository: EconomyRepository,
    private val packageName: String,
    private val engine: BlackjackEngine = BlackjackEngine()
) : ViewModel() {

    val economyState: StateFlow<EconomyState?> = repository.observeEconomyState(packageName)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var roundState: BlackjackRoundState? by mutableStateOf(null)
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

    fun deal() {
        val max = economyState.value?.wagerableMinutes ?: return
        if (max <= 0) return
        val wager = wagerMinutes.coerceIn(1, max)
        tableLimitMessage = null
        roundId = UUID.randomUUID().toString()
        tick()
        val state = engine.startRound(wager)
        roundState = state
        if (state.phase == BlackjackPhase.SETTLED) settle(state)
    }

    fun hit() {
        val current = roundState ?: return
        tick()
        val state = engine.hit(current)
        roundState = state
        if (state.phase == BlackjackPhase.SETTLED) settle(state)
    }

    fun stand() {
        val current = roundState ?: return
        tick()
        val state = engine.stand(current)
        roundState = state
        if (state.phase == BlackjackPhase.SETTLED) settle(state)
    }

    fun doubleDown() {
        val current = roundState ?: return
        val bankroll = economyState.value?.wagerableMinutes ?: return
        if (bankroll < current.wagerMinutes * 2) return
        tick()
        val state = engine.doubleDown(current, bankroll)
        roundState = state
        if (state.phase == BlackjackPhase.SETTLED) settle(state)
    }

    /** Clears round state so the wager selector + "Deal" button show again. */
    fun newRound() {
        roundState = null
        roundId = null
        tableLimitMessage = null
    }

    fun canDoubleDown(): Boolean {
        val state = roundState ?: return false
        val bankroll = economyState.value?.wagerableMinutes ?: return false
        return state.phase == BlackjackPhase.PLAYER_TURN &&
            state.playerHand.size == 2 &&
            bankroll >= state.wagerMinutes * 2
    }

    private fun settle(state: BlackjackRoundState) {
        val outcome = state.outcomeMinutes ?: return
        viewModelScope.launch {
            val result = runCatching { repository.applyWagerResult(
                packageName,
                GAME_NAME,
                state.wagerMinutes,
                outcome,
                roundId = roundId ?: return@launch,
                disclosedOdds = "Single deck; blackjack 3:2; dealer stands on 17"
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
            BlackjackViewModel(repository, packageName) as T
    }

    companion object {
        const val GAME_NAME = "Blackjack"
    }
}
