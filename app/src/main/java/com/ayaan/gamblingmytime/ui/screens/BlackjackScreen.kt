package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.games.BlackjackPhase
import com.ayaan.gamblingmytime.games.BlackjackResult
import com.ayaan.gamblingmytime.games.BlackjackRoundState
import com.ayaan.gamblingmytime.games.Card as GameCard
import com.ayaan.gamblingmytime.ui.components.BustInterstitial
import com.ayaan.gamblingmytime.ui.components.WagerSelector
import com.ayaan.gamblingmytime.ui.components.WagerConfirmationDialog

@Composable
fun BlackjackScreen(
    packageName: String,
    onBackToDashboard: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: BlackjackViewModel = viewModel(
        factory = BlackjackViewModel.Factory(AppContainer.economyRepository(), packageName)
    )
    val economyState by viewModel.economyState.collectAsState()
    val round = viewModel.roundState
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingRisk by remember { mutableStateOf(0) }

    pendingAction?.let { action ->
        WagerConfirmationDialog(
            appName = economyState?.appName ?: packageName,
            minutesAtRisk = pendingRisk,
            availableMinutes = economyState?.wagerableMinutes ?: 0,
            possibleGain = "up to 1.5× the confirmed stake for a natural blackjack",
            odds = "Blackjack pays 3:2; the dealer stands on 17.",
            onConfirm = { pendingAction = null; action() },
            onDismiss = { pendingAction = null }
        )
    }

    if (viewModel.bustedOut) {
        BustInterstitial(
            appName = economyState?.appName ?: packageName,
            onBackToDashboard = onBackToDashboard,
            modifier = modifier,
            packageName = packageName
        )
        return
    }

    Scaffold(modifier = modifier) { padding: PaddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = "Blackjack", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${economyState?.appName ?: packageName} · ${economyState?.remainingMinutes ?: 0} min available",
                style = MaterialTheme.typography.bodyMedium
            )

            if (round == null) {
                WagerSelector(
                    wagerMinutes = viewModel.wagerMinutes,
                    maxMinutes = economyState?.wagerableMinutes ?: 1,
                    onWagerChange = viewModel::setWager
                )
                Button(onClick = {
                    pendingRisk = viewModel.wagerMinutes
                    pendingAction = viewModel::deal
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Deal")
                }
            } else {
                HandDisplay(
                    title = "Dealer",
                    cards = round.dealerHand,
                    hideSecondCard = round.dealerHoleCardHidden,
                    total = if (round.dealerHoleCardHidden) null else round.dealerTotal
                )
                HandDisplay(title = "You", cards = round.playerHand, hideSecondCard = false, total = round.playerTotal)

                if (round.phase == BlackjackPhase.PLAYER_TURN) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::hit, modifier = Modifier.weight(1f)) { Text("Hit") }
                        Button(onClick = viewModel::stand, modifier = Modifier.weight(1f)) { Text("Stand") }
                        if (viewModel.canDoubleDown()) {
                            OutlinedButton(onClick = {
                                pendingRisk = round.wagerMinutes
                                pendingAction = viewModel::doubleDown
                            }, modifier = Modifier.weight(1f)) {
                                Text("Double")
                            }
                        }
                    }
                } else if (round.phase == BlackjackPhase.SETTLED) {
                    ResultBanner(round)
                    viewModel.tableLimitMessage?.let {
                        Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = viewModel::newRound, modifier = Modifier.fillMaxWidth()) {
                        Text("Play Again")
                    }
                }
            }

            OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                Text("Leave Table")
            }
        }
    }
}

@Composable
private fun HandDisplay(title: String, cards: List<GameCard>, hideSecondCard: Boolean, total: Int?, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$title" + (total?.let { " · $it" } ?: " · ?"),
            style = MaterialTheme.typography.titleMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cards.forEachIndexed { index, card ->
                val hidden = hideSecondCard && index == 1
                CardFace(card = card, hidden = hidden)
            }
        }
    }
}

@Composable
private fun CardFace(card: GameCard, hidden: Boolean, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp), contentAlignment = Alignment.Center) {
            Text(
                text = if (hidden) "🂠" else "${card.rank.symbol}${card.suit.symbol}",
                style = MaterialTheme.typography.titleLarge,
                color = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant
                else if (card.suit.isRed) Color(0xFFE74C3C) else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ResultBanner(round: BlackjackRoundState, modifier: Modifier = Modifier) {
    val (label, color) = when (round.result) {
        BlackjackResult.PLAYER_BLACKJACK -> "Blackjack! +${round.outcomeMinutes} min" to MaterialTheme.colorScheme.primary
        BlackjackResult.PLAYER_WIN -> "You win +${round.outcomeMinutes} min" to MaterialTheme.colorScheme.primary
        BlackjackResult.PUSH -> "Push — wager returned" to MaterialTheme.colorScheme.onSurface
        BlackjackResult.DEALER_WIN -> "Dealer wins ${round.outcomeMinutes} min" to MaterialTheme.colorScheme.error
        BlackjackResult.PLAYER_BUST -> "Bust! ${round.outcomeMinutes} min" to MaterialTheme.colorScheme.error
        null -> "" to MaterialTheme.colorScheme.onSurface
    }
    Text(text = label, style = MaterialTheme.typography.titleLarge, color = color, modifier = modifier)
}
