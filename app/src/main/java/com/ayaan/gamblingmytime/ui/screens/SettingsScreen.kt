package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer

private val CAP_MULTIPLIER_OPTIONS = listOf(2.0, 3.0, 5.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToQuitter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(AppContainer.settingsStore())
    )
    val soundHapticsEnabled by viewModel.soundHapticsEnabled.collectAsState()
    val capMultiplier by viewModel.winningsCapMultiplier.collectAsState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "Sound & haptics", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Buzzes and tones on wins, losses, and busts.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = soundHapticsEnabled, onCheckedChange = viewModel::setSoundHapticsEnabled)
                }
            }

            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "Table limit (winnings cap)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Max multiple of your daily limit you can accumulate via winnings.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CAP_MULTIPLIER_OPTIONS.forEach { multiplier ->
                            FilterChip(
                                selected = capMultiplier == multiplier,
                                onClick = { viewModel.setWinningsCapMultiplier(multiplier) },
                                label = { Text("${multiplier.toInt()}x") }
                            )
                        }
                    }
                }
            }

            Button(onClick = onNavigateToStats, modifier = Modifier.fillMaxWidth()) {
                Text("View Stats")
            }

            OutlinedButton(onClick = onNavigateToQuitter, modifier = Modifier.fillMaxWidth()) {
                Text("Thinking about uninstalling?")
            }
        }
    }
}
