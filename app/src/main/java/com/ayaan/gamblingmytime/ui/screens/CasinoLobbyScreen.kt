package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.domain.economy.EconomyState
import com.ayaan.gamblingmytime.ui.components.AnteCard
import com.ayaan.gamblingmytime.ui.components.AnteEmptyState
import com.ayaan.gamblingmytime.ui.components.AntePageHeader
import com.ayaan.gamblingmytime.ui.components.AnteScreenPadding
import com.ayaan.gamblingmytime.ui.components.AnteSectionSpacing
import com.ayaan.gamblingmytime.ui.components.AnteStatusPill
import com.ayaan.gamblingmytime.ui.components.formatRemainingTime

@Composable
fun CasinoLobbyScreen(
    modifier: Modifier = Modifier,
    preselectedPackage: String? = null,
    onPlayBlackjack: (String) -> Unit = {},
    onPlayCoinFlip: (String) -> Unit = {},
    onPlayRoulette: (String) -> Unit = {}
) {
    val viewModel: CasinoLobbyViewModel = viewModel(
        factory = CasinoLobbyViewModel.Factory(AppContainer.economyRepository())
    )
    val states by viewModel.economyStates.collectAsState()
    val policy by AppContainer.database().policyDao().observeGlobalPolicy().collectAsState(initial = null)
    var selectedPackage by remember { mutableStateOf(preselectedPackage) }

    LaunchedEffect(states) {
        if (selectedPackage == null || states.none { it.packageName == selectedPackage && it.canWager }) {
            selectedPackage = states.firstOrNull { it.canWager }?.packageName
        }
    }
    val selected = states.firstOrNull { it.packageName == selectedPackage }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = AnteScreenPadding,
            vertical = AnteSectionSpacing
        ),
        verticalArrangement = Arrangement.spacedBy(AnteSectionSpacing)
    ) {
        item {
            AntePageHeader(
                title = "Time wagers",
                subtitle = "Optional, explicit risk. Every outcome changes today's allowance immediately."
            )
        }
        item {
            Text(
                "Today's total allowance is capped at ${(policy?.winningsCapMultiplier ?: 3.0).toInt()}× each base limit.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (states.none { it.canWager }) {
            item {
                AnteEmptyState(
                    title = if (states.isEmpty()) "No app selected" else "No wagerable time",
                    body = if (states.isEmpty()) "Create an app commitment first."
                    else "A full minute is required. Reached limits remain locked."
                )
            }
        } else {
            item { Text("Choose a commitment", style = MaterialTheme.typography.titleLarge) }
            items(states, key = { it.packageName }) { state ->
                CommitmentChoice(
                    state = state,
                    selected = state.packageName == selectedPackage,
                    onClick = { selectedPackage = state.packageName }
                )
            }
            if (selected?.canWager == true) {
                item {
                    AnteCard {
                        Text("Choose a format", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Rules and odds are shown again before time is placed at risk.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GameAction("Blackjack", "Single deck · blackjack pays 3:2") {
                            onPlayBlackjack(selected.packageName)
                        }
                        GameAction("Coin flip", "50/50 · optional double-or-nothing ladder") {
                            onPlayCoinFlip(selected.packageName)
                        }
                        GameAction("Roulette", "European single-zero · displayed fixed payouts") {
                            onPlayRoulette(selected.packageName)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommitmentChoice(state: EconomyState, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = state.canWager, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(state.appName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Up to ${state.wagerableMinutes} whole min may be wagered",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnteStatusPill(
                if (state.canWager) formatRemainingTime(state.remainingSeconds) else "Unavailable",
                positive = state.canWager
            )
        }
    }
}

@Composable
private fun GameAction(title: String, detail: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(detail, style = MaterialTheme.typography.labelSmall)
        }
    }
}
