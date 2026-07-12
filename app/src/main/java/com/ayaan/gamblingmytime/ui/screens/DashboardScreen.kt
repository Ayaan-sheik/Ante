package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.domain.economy.EconomyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToApps: () -> Unit,
    onNavigateToCasino: () -> Unit,
    onNavigateToBlocked: () -> Unit,
    onNavigateToHistory: () -> Unit = {},
    onNavigateToStats: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val viewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(AppContainer.economyRepository())
    )
    val economyStates by viewModel.economyStates.collectAsState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("GamblingMyTime") },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding: PaddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Wager your remaining screen time to win more.",
                style = MaterialTheme.typography.bodyMedium
            )

            if (economyStates.isEmpty()) {
                Text(
                    text = "No apps monitored yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(economyStates, key = { it.packageName }) { state ->
                        AppEconomyCard(state)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onNavigateToApps, modifier = Modifier.weight(1f)) {
                    Text("Add Apps")
                }
                Button(onClick = onNavigateToCasino, modifier = Modifier.weight(1f)) {
                    Text("Casino Lobby")
                }
            }
            Button(onClick = onNavigateToStats, modifier = Modifier.fillMaxWidth()) {
                Text("Stats")
            }
            Button(onClick = onNavigateToHistory, modifier = Modifier.fillMaxWidth()) {
                Text("Wager History")
            }
        }
    }
}

@Composable
private fun AppEconomyCard(state: EconomyState, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = state.appName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (state.isBusted) "BUSTED — back tomorrow" else "${state.remainingMinutes} min left",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (state.isBusted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { state.usedFraction },
                modifier = Modifier.fillMaxWidth(),
                color = if (state.isBusted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
            Text(
                text = "${state.usedMinutes} / ${state.dailyLimitMinutes} min used" +
                    if (state.wonMinutes > 0 || state.lostMinutes > 0) {
                        " (won ${state.wonMinutes}, lost ${state.lostMinutes})"
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
