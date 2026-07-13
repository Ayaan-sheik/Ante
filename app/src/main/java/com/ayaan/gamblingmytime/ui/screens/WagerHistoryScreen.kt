package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.data.repository.WagerHistoryEntry
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.ui.components.AnteCard
import com.ayaan.gamblingmytime.ui.components.AnteEmptyState
import com.ayaan.gamblingmytime.ui.components.AntePageHeader
import com.ayaan.gamblingmytime.ui.components.AnteScreenPadding
import com.ayaan.gamblingmytime.ui.components.AnteSectionSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WagerHistoryScreen(onInsights: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: WagerHistoryViewModel = viewModel(
        factory = WagerHistoryViewModel.Factory(AppContainer.economyRepository())
    )
    val history by viewModel.history.collectAsState()
    val totals by viewModel.todayTotals.collectAsState()
    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }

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
                title = "History",
                subtitle = "A durable record of every settled time wager."
            )
        }
        item {
            AnteCard(emphasized = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Metric("Won today", "+${totals.wonMinutes} min")
                    Metric("Lost today", "−${totals.lostMinutes} min")
                }
                Button(onClick = onInsights, modifier = Modifier.fillMaxWidth()) { Text("View insights") }
            }
        }
        if (history.isEmpty()) {
            item { AnteEmptyState("No settled wagers", "Confirmed outcomes will appear here.") }
        } else {
            items(history, key = { it.id }) { entry -> HistoryRow(entry, timeFormat) }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun HistoryRow(entry: WagerHistoryEntry, timeFormat: SimpleDateFormat) {
    AnteCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${entry.game} · ${entry.appName}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${entry.wagerMinutes} min at risk · ${timeFormat.format(Date(entry.timestamp))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.disclosedOdds.isNotBlank()) {
                    Text(
                        "Rules v${entry.rulesVersion} · ${entry.disclosedOdds}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val sign = if (entry.outcomeMinutes > 0) "+" else if (entry.outcomeMinutes < 0) "−" else ""
            Text(
                "$sign${kotlin.math.abs(entry.outcomeMinutes)} min",
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    entry.outcomeMinutes > 0 -> MaterialTheme.colorScheme.primary
                    entry.outcomeMinutes < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
