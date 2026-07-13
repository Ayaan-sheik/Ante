package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
fun DashboardScreen(
    onNavigateToApps: () -> Unit,
    onNavigateToWager: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(AppContainer.economyRepository())
    )
    val states by viewModel.economyStates.collectAsState()
    val totalRemaining = states.sumOf { it.remainingSeconds }
    val activeCount = states.count { !it.isBusted }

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
                title = "Today",
                subtitle = "Set the limit. Honor the commitment.",
                action = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
        if (states.isNotEmpty()) {
            item {
                AnteCard(emphasized = true) {
                    Text("Available across monitored apps", style = MaterialTheme.typography.labelLarge)
                    Text(formatRemainingTime(totalRemaining), style = MaterialTheme.typography.displaySmall)
                    Text(
                        "$activeCount of ${states.size} commitments still available",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            item { Text("Commitment ledger", style = MaterialTheme.typography.titleLarge) }
            items(states, key = { it.packageName }) { state -> CommitmentCard(state) }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(onClick = onNavigateToApps, modifier = Modifier.weight(1f)) {
                        Text("Manage apps")
                    }
                    Button(onClick = onNavigateToWager, modifier = Modifier.weight(1f)) {
                        Text("Time wagers")
                    }
                }
            }
        } else {
            item {
                AnteEmptyState(
                    title = "No commitments yet",
                    body = "Choose the apps that need a deliberate daily boundary."
                )
            }
            item {
                Button(onClick = onNavigateToApps, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose apps")
                }
            }
        }
    }
}

@Composable
private fun CommitmentCard(state: EconomyState) {
    AnteCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(state.appName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${state.usedMinutes} of ${state.dailyLimitMinutes} min used",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnteStatusPill(
                label = if (state.isBusted) "Limit reached" else formatRemainingTime(state.remainingSeconds),
                positive = !state.isBusted
            )
        }
        LinearProgressIndicator(
            progress = { state.usedFraction },
            modifier = Modifier.fillMaxWidth(),
            color = if (state.isBusted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        if (state.wonMinutes != 0 || state.lostMinutes != 0) {
            Text(
                "Wagers: +${state.wonMinutes} / −${state.lostMinutes} min",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
