package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ayaan.gamblingmytime.tracking.PermissionChecker
import com.ayaan.gamblingmytime.tracking.TrackingServiceState
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.ui.components.AnteCard
import com.ayaan.gamblingmytime.ui.components.AntePageHeader
import kotlinx.coroutines.delay

@Composable
fun ProtectionScreen(onRepair: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val trackerRunning by TrackingServiceState.running.collectAsState()
    val policy by AppContainer.database().policyDao().observeGlobalPolicy().collectAsState(initial = null)
    var snapshot by remember { mutableStateOf(PermissionChecker.snapshot(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, trackerRunning) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) snapshot = PermissionChecker.snapshot(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(trackerRunning) {
        while (true) {
            snapshot = PermissionChecker.snapshot(context).copy(trackerRunning = trackerRunning)
            delay(1_000L)
        }
    }
    val currentSnapshot = snapshot.copy(trackerRunning = trackerRunning)

    Scaffold(modifier = modifier) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AntePageHeader(
                    "Protection",
                    "Live status for every Android permission and service Ante depends on."
                )
            }
            item {
                val ready = currentSnapshot.mandatoryReady && policy?.clockTrusted != false
                AnteCard(emphasized = ready) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (ready) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (ready) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (ready) "Protection active" else "Protection needs repair",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (ready) "Required services and permissions are available."
                                else if (policy?.clockTrusted == false) "Device time evidence needs verification."
                                else "Missing: ${currentSnapshot.missingMandatory.joinToString()}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            item {
                ProtectionRow("Usage Access", currentSnapshot.usageAccess)
                ProtectionRow("Accessibility experiment", currentSnapshot.accessibility)
                ProtectionRow("Display over other apps", currentSnapshot.overlay)
                ProtectionRow("Notifications", currentSnapshot.notifications)
                ProtectionRow("Tracking service", currentSnapshot.trackerRunning)
                ProtectionRow("Time integrity", policy?.clockTrusted != false)
                ProtectionRow("Battery resilience", currentSnapshot.batteryExempt, required = false)
            }
            if (!currentSnapshot.mandatoryReady) {
                item { Button(onClick = onRepair, modifier = Modifier.fillMaxWidth()) { Text("Repair protection") } }
            }
            if (policy?.clockTrusted == false) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Cached limits remain in effect. Enable automatic date and time. Policy changes and time wagers stay unavailable until Ante observes 24 coherent elapsed hours; changing the clock again restarts verification.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(
                            onClick = { context.startActivity(Intent(Settings.ACTION_DATE_SETTINGS)) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Open date and time settings") }
                    }
                }
            }
            item {
                Text("Limits of protection", style = MaterialTheme.typography.titleMedium)
                Text(
                    "On an unmanaged device, force-stop, clearing app data, uninstalling, safe mode, root access, recovery, or a factory reset can bypass Ante.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun ProtectionRow(label: String, granted: Boolean, required: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (!required) Text("Recommended", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            if (granted) "Ready" else if (required) "Required" else "Not enabled",
            color = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
