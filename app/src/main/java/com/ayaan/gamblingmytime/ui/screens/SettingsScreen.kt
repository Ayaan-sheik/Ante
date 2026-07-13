package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.ayaan.gamblingmytime.ui.components.AnteCard
import com.ayaan.gamblingmytime.ui.theme.AnteThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(AppContainer.settingsStore())
    )
    val sound by viewModel.soundHapticsEnabled.collectAsState()
    val theme by viewModel.themeMode.collectAsState()
    val reducedMotion by viewModel.reducedMotion.collectAsState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                AnteCard {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "One calm system in three contrast modes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnteThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = theme == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.displayName()) }
                            )
                        }
                    }
                }
            }
            item {
                AnteCard {
                    PreferenceSwitch(
                        "Sound and haptics",
                        "Subtle feedback for wager actions and outcomes.",
                        sound,
                        viewModel::setSoundHapticsEnabled
                    )
                    PreferenceSwitch(
                        "Reduced motion",
                        "Use immediate state changes instead of decorative transitions.",
                        reducedMotion,
                        viewModel::setReducedMotion
                    )
                }
            }
            item {
                Button(onClick = onNavigateToStats, modifier = Modifier.fillMaxWidth()) {
                    Text("View insights")
                }
            }
            item {
                AnteCard {
                    Text("About Ante", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Set the limit. Honor the commitment.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "V1 stores policy and usage locally. It has no account, backend, remote control, or hidden activity collection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferenceSwitch(
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun AnteThemeMode.displayName(): String = when (this) {
    AnteThemeMode.CAPPUCCINO -> "Cappuccino"
    AnteThemeMode.MOCHA -> "Mocha"
    AnteThemeMode.OLED -> "OLED"
}
