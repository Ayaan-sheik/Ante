package com.ayaan.gamblingmytime.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Shared wager amount picker: quick chips (1 / 5 / 10 / ALL-IN, clamped to what's available) plus
 * a slider, both bounded by [maxMinutes] (the app's current remaining minutes — live from a Flow
 * upstream, so this recomposes down if the bankroll shrinks mid-browse).
 */
@Composable
fun WagerSelector(
    wagerMinutes: Int,
    maxMinutes: Int,
    onWagerChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeMax = maxMinutes.coerceAtLeast(1)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Time at risk: $wagerMinutes min",
            style = MaterialTheme.typography.titleMedium
        )
        Slider(
            value = wagerMinutes.coerceIn(1, safeMax).toFloat(),
            onValueChange = { onWagerChange(it.toInt().coerceIn(1, safeMax)) },
            valueRange = 1f..safeMax.toFloat(),
            steps = (safeMax - 1).coerceAtLeast(0).coerceAtMost(200)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(1, 5, 10).forEach { chip ->
                val value = chip.coerceAtMost(safeMax)
                FilterChip(
                    selected = wagerMinutes == value,
                    onClick = { onWagerChange(value) },
                    label = { Text("$chip") },
                    enabled = chip <= safeMax
                )
            }
            FilterChip(
                selected = wagerMinutes == safeMax,
                onClick = { onWagerChange(safeMax) },
                label = { Text("Max") }
            )
        }
    }
}
