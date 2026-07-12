package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.data.db.entity.MonitoredApp
import com.ayaan.gamblingmytime.di.AppContainer

private const val MIN_LIMIT_MINUTES = 5
private const val MAX_LIMIT_MINUTES = 240
private const val LIMIT_STEP_MINUTES = 5

@Composable
fun AppPickerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val application = context.applicationContext as android.app.Application
    val viewModel: AppPickerViewModel = viewModel(
        factory = AppPickerViewModel.Factory(application, AppContainer.economyRepository())
    )

    val monitoredApps by viewModel.monitoredApps.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    var appPendingAdd by remember { mutableStateOf<LaunchableAppInfo?>(null) }
    var appPendingEdit by remember { mutableStateOf<MonitoredApp?>(null) }

    val monitoredPackages = monitoredApps.map { it.packageName }.toSet()
    val filteredLaunchable = viewModel.launchableApps.filter {
        it.packageName !in monitoredPackages &&
            (searchQuery.isBlank() || it.appName.contains(searchQuery, ignoreCase = true))
    }

    Scaffold(modifier = modifier) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Text(
                text = "Monitored Apps",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            if (monitoredApps.isEmpty()) {
                Text(
                    text = "No apps monitored yet. Add one below to start wagering its screen time.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(monitoredApps, key = { it.packageName }) { app ->
                        ListItem(
                            headlineContent = { Text(app.appName) },
                            supportingContent = { Text("${app.dailyLimitMinutes} min/day") },
                            trailingContent = {
                                Row {
                                    TextButton(onClick = { appPendingEdit = app }) { Text("Edit") }
                                    IconButton(onClick = { viewModel.removeApp(app.packageName) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove ${app.appName}")
                                    }
                                }
                            }
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::setSearchQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text("Search installed apps") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true
            )

            LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                items(filteredLaunchable, key = { it.packageName }) { app ->
                    ListItem(
                        headlineContent = { Text(app.appName) },
                        supportingContent = { Text(app.packageName) },
                        trailingContent = {
                            IconButton(onClick = { appPendingAdd = app }) {
                                Icon(Icons.Filled.Add, contentDescription = "Add ${app.appName}")
                            }
                        }
                    )
                }
            }
        }
    }

    appPendingAdd?.let { app ->
        DailyLimitDialog(
            title = "Add ${app.appName}",
            initialMinutes = 30,
            onConfirm = { minutes ->
                viewModel.addApp(app.packageName, app.appName, minutes)
                appPendingAdd = null
            },
            onDismiss = { appPendingAdd = null }
        )
    }

    appPendingEdit?.let { app ->
        DailyLimitDialog(
            title = "Edit ${app.appName}",
            initialMinutes = app.dailyLimitMinutes,
            onConfirm = { minutes ->
                viewModel.updateLimit(app, minutes)
                appPendingEdit = null
            },
            onDismiss = { appPendingEdit = null }
        )
    }
}

@Composable
private fun DailyLimitDialog(
    title: String,
    initialMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val steps = (MAX_LIMIT_MINUTES - MIN_LIMIT_MINUTES) / LIMIT_STEP_MINUTES
    var sliderValue by rememberSaveable {
        mutableFloatStateOf(initialMinutes.coerceIn(MIN_LIMIT_MINUTES, MAX_LIMIT_MINUTES).toFloat())
    }
    val minutes = (Math.round(sliderValue / LIMIT_STEP_MINUTES) * LIMIT_STEP_MINUTES)
        .coerceIn(MIN_LIMIT_MINUTES, MAX_LIMIT_MINUTES)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text("Daily limit: $minutes minutes", style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    valueRange = MIN_LIMIT_MINUTES.toFloat()..MAX_LIMIT_MINUTES.toFloat(),
                    steps = steps - 1
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(minutes) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
