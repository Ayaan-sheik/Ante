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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.ayaan.gamblingmytime.domain.policy.PolicyCommitResult
import com.ayaan.gamblingmytime.domain.policy.PolicyEligibility
import com.ayaan.gamblingmytime.tracking.PermissionChecker
import java.text.DateFormat
import java.util.Date

private const val MIN_LIMIT_MINUTES = 5
private const val MAX_LIMIT_MINUTES = 240
private const val LIMIT_STEP_MINUTES = 5

@Composable
fun AppPickerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val application = context.applicationContext as android.app.Application
    val viewModel: AppPickerViewModel = viewModel(
        factory = AppPickerViewModel.Factory(
            application,
            AppContainer.economyRepository(),
            AppContainer.policyRepository()
        )
    )
    val committed by viewModel.monitoredApps.collectAsState()
    val draft by viewModel.draftApps.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val eligibility by viewModel.eligibility.collectAsState()
    val result by viewModel.commitResult.collectAsState()
    val reviewImports by viewModel.reviewImportedSeconds.collectAsState()
    val policy by AppContainer.database().policyDao().observeGlobalPolicy().collectAsState(initial = null)
    var pendingAdd by remember { mutableStateOf<LaunchableAppInfo?>(null) }
    var pendingEdit by remember { mutableStateOf<MonitoredApp?>(null) }
    var confirming by remember { mutableStateOf(false) }

    val protectionReady = PermissionChecker.hasAllEnforcementPermissions(context)
    LaunchedEffect(protectionReady, result) { viewModel.refreshEligibility(protectionReady) }
    val draftPackages = draft.map { it.packageName }.toSet()
    val available = viewModel.launchableApps.filter {
        it.packageName !in draftPackages && (query.isBlank() || it.appName.contains(query, true))
    }
    val changed = draft.map { it.packageName to it.dailyLimitMinutes } !=
        committed.map { it.packageName to it.dailyLimitMinutes }

    Scaffold(modifier = modifier) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text("Monitored apps", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Prepare all changes, then commit them together. The policy locks globally for 24 hours and after any tracked use.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            item { PolicyEligibilityCard(eligibility) }
            if (draft.isEmpty()) {
                item { Text("No apps in this policy draft.", modifier = Modifier.padding(20.dp)) }
            } else {
                items(draft, key = { it.packageName }) { app ->
                    ListItem(
                        headlineContent = { Text(app.appName) },
                        supportingContent = { Text("${app.dailyLimitMinutes} minutes per enforcement day") },
                        trailingContent = {
                            Row {
                                TextButton(onClick = { pendingEdit = app }) { Text("Edit") }
                                IconButton(onClick = { viewModel.removeApp(app.packageName) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove ${app.appName} from draft")
                                }
                            }
                        }
                    )
                }
            }
            if (changed) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(onClick = viewModel::discardChanges, modifier = Modifier.weight(1f)) {
                            Text("Discard")
                        }
                        Button(
                            onClick = { viewModel.prepareReview(); confirming = true },
                            enabled = eligibility == PolicyEligibility.Eligible,
                            modifier = Modifier.weight(1f)
                        ) { Text("Review changes") }
                    }
                }
            }
            result?.let { commitResult ->
                item {
                    Text(
                        when (commitResult) {
                            is PolicyCommitResult.Applied -> "Policy revision ${commitResult.revision} committed."
                            is PolicyCommitResult.Rejected -> "Policy was not changed: ${eligibilityText(commitResult.reason)}"
                        },
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = if (commitResult is PolicyCommitResult.Applied) {
                            MaterialTheme.colorScheme.secondary
                        } else MaterialTheme.colorScheme.error
                    )
                }
            }
            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::setSearchQuery,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    placeholder = { Text("Search installed apps") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true
                )
            }
            items(available, key = { it.packageName }) { app ->
                ListItem(
                    headlineContent = { Text(app.appName) },
                    supportingContent = { Text(app.packageName) },
                    trailingContent = {
                        IconButton(onClick = { pendingAdd = app }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add ${app.appName} to draft")
                        }
                    }
                )
            }
        }
    }

    pendingAdd?.let { app ->
        DailyLimitDialog("Add ${app.appName}", 30, { minutes ->
            viewModel.addApp(app.packageName, app.appName, minutes); pendingAdd = null
        }, { pendingAdd = null })
    }
    pendingEdit?.let { app ->
        DailyLimitDialog("Change ${app.appName}", app.dailyLimitMinutes, { minutes ->
            viewModel.updateLimit(app, minutes); pendingEdit = null
        }, { pendingEdit = null })
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Commit this policy?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This commits ${draft.size} monitored app${if (draft.size == 1) "" else "s"} in ${policy?.zoneId ?: java.time.ZoneId.systemDefault().id}.")
                    if (reviewImports.isNotEmpty()) {
                        Text(
                            "Usage currently available for import: " + reviewImports.entries.joinToString { (pkg, seconds) ->
                                val name = draft.firstOrNull { it.packageName == pkg }?.appName ?: pkg
                                "$name ${(seconds + 59) / 60} min"
                            }
                        )
                    }
                    Text("Android usage is checked again at commit. You cannot change, add, or remove apps again for 24 hours. Once any monitored usage begins, the policy is locked for the enforcement day.")
                }
            },
            confirmButton = {
                Button(onClick = { confirming = false; viewModel.commit(protectionReady) }) {
                    Text("Commit policy")
                }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Keep reviewing") } }
        )
    }
}

@Composable
private fun PolicyEligibilityCard(eligibility: PolicyEligibility?) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (eligibility == PolicyEligibility.Eligible) "Policy changes available" else "Policy locked",
                style = MaterialTheme.typography.titleMedium
            )
            Text(eligibility?.let(::eligibilityText) ?: "Checking policy…", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun eligibilityText(value: PolicyEligibility): String = when (value) {
    PolicyEligibility.Eligible -> "No monitored usage has been recorded and the global cooldown is clear."
    is PolicyEligibility.Cooldown -> "Next eligible after ${DateFormat.getDateTimeInstance().format(Date(value.eligibleAtMillis))}, if no usage has started."
    PolicyEligibility.UsageAlreadyRecorded -> "Tracked usage has started. This policy is locked for the enforcement day."
    PolicyEligibility.ClockUntrusted -> "Device time evidence is inconsistent. Cached restrictions remain active."
    PolicyEligibility.ProtectionIncomplete -> "Restore every mandatory protection before changing policy."
}

@Composable
private fun DailyLimitDialog(
    title: String,
    initialMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val steps = (MAX_LIMIT_MINUTES - MIN_LIMIT_MINUTES) / LIMIT_STEP_MINUTES
    var sliderValue by rememberSaveable { mutableFloatStateOf(initialMinutes.toFloat()) }
    val minutes = (Math.round(sliderValue / LIMIT_STEP_MINUTES) * LIMIT_STEP_MINUTES)
        .coerceIn(MIN_LIMIT_MINUTES, MAX_LIMIT_MINUTES)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text("Base daily limit: $minutes minutes", style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    valueRange = MIN_LIMIT_MINUTES.toFloat()..MAX_LIMIT_MINUTES.toFloat(),
                    steps = steps - 1
                )
            }
        },
        confirmButton = { Button(onClick = { onConfirm(minutes) }) { Text("Add to draft") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
