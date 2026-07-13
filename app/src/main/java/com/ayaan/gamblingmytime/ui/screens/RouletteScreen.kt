package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.games.PocketColor
import com.ayaan.gamblingmytime.games.RouletteBet
import com.ayaan.gamblingmytime.ui.components.BustInterstitial
import com.ayaan.gamblingmytime.ui.components.WagerSelector
import com.ayaan.gamblingmytime.ui.components.WagerConfirmationDialog

private data class BetOption(val label: String, val bet: RouletteBet)

private val BET_OPTIONS = listOf(
    BetOption("Red (1:1)", RouletteBet.ColorBet(PocketColor.RED)),
    BetOption("Black (1:1)", RouletteBet.ColorBet(PocketColor.BLACK)),
    BetOption("Odd (1:1)", RouletteBet.Parity(even = false)),
    BetOption("Even (1:1)", RouletteBet.Parity(even = true)),
    BetOption("1st Dozen (2:1)", RouletteBet.Dozen(1)),
    BetOption("2nd Dozen (2:1)", RouletteBet.Dozen(2)),
    BetOption("3rd Dozen (2:1)", RouletteBet.Dozen(3)),
    BetOption("Lucky 7 (35:1)", RouletteBet.Straight(7))
)

@Composable
fun RouletteScreen(
    packageName: String,
    onBackToDashboard: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: RouletteViewModel = viewModel(
        factory = RouletteViewModel.Factory(AppContainer.economyRepository(), packageName)
    )
    val economyState by viewModel.economyState.collectAsState()
    val result = viewModel.lastResult
    var confirmSpin by remember { mutableStateOf(false) }

    if (confirmSpin) {
        WagerConfirmationDialog(
            appName = economyState?.appName ?: packageName,
            minutesAtRisk = viewModel.wagerMinutes,
            availableMinutes = economyState?.wagerableMinutes ?: 0,
            possibleGain = when (val bet = viewModel.selectedBet) {
                is RouletteBet.ColorBet, is RouletteBet.Parity -> "1× the stake"
                is RouletteBet.Dozen -> "2× the stake"
                is RouletteBet.Straight -> "35× the stake"
            },
            odds = "This uses a 37-pocket single-zero wheel; the selected payout is shown before the spin.",
            onConfirm = { confirmSpin = false; viewModel.spin() },
            onDismiss = { confirmSpin = false }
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
            Text(text = "Roulette", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${economyState?.appName ?: packageName} · ${economyState?.remainingMinutes ?: 0} min available",
                style = MaterialTheme.typography.bodyMedium
            )

            if (result == null) {
                WagerSelector(
                    wagerMinutes = viewModel.wagerMinutes,
                    maxMinutes = economyState?.wagerableMinutes ?: 1,
                    onWagerChange = viewModel::setWager
                )
                Text(text = "Pick a bet (one per spin)", style = MaterialTheme.typography.titleMedium)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BET_OPTIONS) { option ->
                        FilterChip(
                            selected = viewModel.selectedBet == option.bet,
                            onClick = { viewModel.selectBet(option.bet) },
                            label = { Text(option.label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Button(onClick = { confirmSpin = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Spin")
                }
            } else {
                val colorLabel = when (result.color) {
                    PocketColor.RED -> "Red"
                    PocketColor.BLACK -> "Black"
                    PocketColor.GREEN -> "Green"
                }
                Text(
                    text = "Landed on ${result.number} ($colorLabel)",
                    style = MaterialTheme.typography.headlineSmall
                )
                val won = result.outcomeMinutes >= 0
                Text(
                    text = if (won) "+${result.outcomeMinutes} min" else "${result.outcomeMinutes} min",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (won) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                viewModel.tableLimitMessage?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                Button(onClick = viewModel::newRound, modifier = Modifier.fillMaxWidth()) {
                    Text("Spin Again")
                }
            }

            OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                Text("Leave Table")
            }
        }
    }
}
