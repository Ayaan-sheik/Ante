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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.domain.stats.GameStats
import com.ayaan.gamblingmytime.domain.stats.StatsSummary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.Factory(AppContainer.economyRepository())
    )
    val lifetime by viewModel.lifetimeStats.collectAsState()
    val last7Days by viewModel.last7DaysStats.collectAsState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Insights") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding: PaddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { SummaryCard(title = "Last 7 days", summary = last7Days) }
            item { SummaryCard(title = "All time", summary = lifetime) }
            if (lifetime.perGame.isNotEmpty()) {
                item {
                    Text(text = "Win rate by game (all time)", style = MaterialTheme.typography.titleMedium)
                }
                items(lifetime.perGame.entries.toList(), key = { it.key }) { (game, stats) ->
                    GameStatsRow(game, stats)
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, summary: StatsSummary, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StatRow("Wagered", "${summary.totalWageredMinutes} min")
            StatRow("Won", "+${summary.totalWonMinutes} min", MaterialTheme.colorScheme.primary)
            StatRow("Lost", "-${summary.totalLostMinutes} min", MaterialTheme.colorScheme.error)
            StatRow(
                "Net",
                "${if (summary.netMinutes >= 0) "+" else ""}${summary.netMinutes} min",
                if (summary.netMinutes >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            StatRow("Biggest win", "+${summary.biggestWinMinutes} min")
            StatRow("Biggest loss", "-${summary.biggestLossMinutes} min")
            StatRow("Limits reached after wagers", "${summary.bustsCount}")
            StatRow("Observed loss rate", "${(summary.houseEdgePercent * 10.0).roundToInt() / 10.0}%")
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun GameStatsRow(game: String, stats: GameStats, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = game, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "${stats.wins}W-${stats.losses}L-${stats.pushes}P · ${(stats.winRate * 100).roundToInt()}% win rate",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
