package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.domain.economy.EconomyState

@Composable
fun CasinoLobbyScreen(
    preselectedPackage: String? = null,
    onPlayBlackjack: (String) -> Unit = {},
    onPlayCoinFlip: (String) -> Unit = {},
    onPlayRoulette: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val viewModel: CasinoLobbyViewModel = viewModel(
        factory = CasinoLobbyViewModel.Factory(AppContainer.economyRepository())
    )
    val economyStates by viewModel.economyStates.collectAsState()
    var selectedPackage by remember { mutableStateOf(preselectedPackage) }

    // Once states load, default the selection to the preselected app (if wagerable) or the first
    // wagerable app — but don't fight the user if they've already tapped a different card.
    LaunchedEffect(economyStates) {
        if (selectedPackage == null || economyStates.none { it.packageName == selectedPackage }) {
            selectedPackage = economyStates.firstOrNull { it.canWager }?.packageName
        }
    }

    val wagerableStates = economyStates.filter { it.canWager }
    val selectedState = economyStates.firstOrNull { it.packageName == selectedPackage }

    Scaffold(modifier = modifier) { padding: PaddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "Casino Lobby", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Pick an app's bankroll, then pick your poison.",
                style = MaterialTheme.typography.bodyMedium
            )

            if (economyStates.isEmpty()) {
                EmptyLobbyState("No apps monitored yet. Add one from the Apps tab first.")
            } else if (wagerableStates.isEmpty()) {
                EmptyLobbyState("Every monitored app is out of minutes. Come back tomorrow.")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(economyStates, key = { it.packageName }) { state ->
                        AppSelectCard(
                            state = state,
                            selected = state.packageName == selectedPackage,
                            onClick = { if (state.canWager) selectedPackage = state.packageName }
                        )
                    }
                }

                if (selectedState != null && selectedState.canWager) {
                    GamePickerRow(
                        onPlayBlackjack = { onPlayBlackjack(selectedState.packageName) },
                        onPlayCoinFlip = { onPlayCoinFlip(selectedState.packageName) },
                        onPlayRoulette = { onPlayRoulette(selectedState.packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLobbyState(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "🥱 Nothing to wager", style = MaterialTheme.typography.titleLarge)
        Text(text = message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun AppSelectCard(
    state: EconomyState,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = state.canWager, onClick = onClick),
        colors = if (state.isBusted) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.appName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (state.isBusted) FontWeight.Normal else FontWeight.Bold
                )
                Text(
                    text = if (state.isBusted) "BUSTED" else "${state.remainingMinutes} min",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (state.isBusted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
            if (state.isBusted) {
                Text(
                    text = "You went bust. See you tomorrow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GamePickerRow(
    onPlayBlackjack: () -> Unit,
    onPlayCoinFlip: () -> Unit,
    onPlayRoulette: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = "Pick your game", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onPlayBlackjack, modifier = Modifier.fillMaxWidth()) {
            Text("🃏 Blackjack")
        }
        Button(onClick = onPlayCoinFlip, modifier = Modifier.fillMaxWidth()) {
            Text("🪙 Coin Flip Ladder")
        }
        Button(onClick = onPlayRoulette, modifier = Modifier.fillMaxWidth()) {
            Text("🎡 Roulette")
        }
    }
}
