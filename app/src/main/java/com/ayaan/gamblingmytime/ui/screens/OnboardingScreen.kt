package com.ayaan.gamblingmytime.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ayaan.gamblingmytime.tracking.PermissionChecker

private data class PermissionItem(
    val title: String,
    val description: String,
    val granted: Boolean,
    val buttonLabel: String,
    val onRequest: () -> Unit
)

/**
 * First destination whenever any permission the enforcement pipeline needs is missing (see
 * [PermissionChecker.hasAllEnforcementPermissions]). A simple checklist, re-checked every time
 * the activity resumes (i.e. whenever the user comes back from a Settings screen), that
 * auto-navigates to the Dashboard the moment everything is granted.
 */
@Composable
fun OnboardingScreen(onAllGranted: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var usageAccess by remember { mutableStateOf(PermissionChecker.hasUsageAccess(context)) }
    var accessibility by remember { mutableStateOf(PermissionChecker.hasAccessibilityServiceEnabled(context)) }
    var overlay by remember { mutableStateOf(PermissionChecker.hasOverlayPermission(context)) }
    var notifications by remember { mutableStateOf(PermissionChecker.hasNotificationPermission(context)) }
    var batteryExempt by remember { mutableStateOf(PermissionChecker.isIgnoringBatteryOptimizations(context)) }

    fun refresh() {
        usageAccess = PermissionChecker.hasUsageAccess(context)
        accessibility = PermissionChecker.hasAccessibilityServiceEnabled(context)
        overlay = PermissionChecker.hasOverlayPermission(context)
        notifications = PermissionChecker.hasNotificationPermission(context)
        batteryExempt = PermissionChecker.isIgnoringBatteryOptimizations(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { notifications = PermissionChecker.hasNotificationPermission(context) }

    val allGranted = usageAccess && accessibility && overlay && notifications && batteryExempt
    LaunchedEffect(allGranted) { if (allGranted) onAllGranted() }

    val items = listOf(
        PermissionItem(
            title = "Usage Access",
            description = "Lets GamblingMyTime see how long you've spent in each monitored app.",
            granted = usageAccess,
            buttonLabel = "Grant",
            onRequest = { context.startActivity(PermissionChecker.usageAccessSettingsIntent()) }
        ),
        PermissionItem(
            title = "Accessibility Service",
            description = "The primary enforcement path: instantly slams a block screen over a " +
                "monitored app the moment it's out of time or busted.",
            granted = accessibility,
            buttonLabel = "Enable",
            onRequest = { context.startActivity(PermissionChecker.accessibilitySettingsIntent()) }
        ),
        PermissionItem(
            title = "Display over other apps",
            description = "A fallback overlay path in case the accessibility service is ever unavailable.",
            granted = overlay,
            buttonLabel = "Grant",
            onRequest = { context.startActivity(PermissionChecker.overlayPermissionIntent(context)) }
        ),
        PermissionItem(
            title = "Notifications",
            description = "Shows the persistent tracking status and warns you if enforcement gets disabled.",
            granted = notifications,
            buttonLabel = "Allow",
            onRequest = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    notifications = true
                }
            }
        ),
        PermissionItem(
            title = "Battery optimization exemption",
            description = "Keeps the tracking service alive so limits and blocking stay accurate " +
                "even when the phone is idle.",
            granted = batteryExempt,
            buttonLabel = "Exempt",
            onRequest = { context.startActivity(PermissionChecker.batteryOptimizationIntent(context)) }
        )
    )

    Scaffold(modifier = modifier) { padding: PaddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(text = "Set up GamblingMyTime", style = MaterialTheme.typography.headlineMedium)
            }
            item {
                Text(
                    text = "All five need to be on before the casino can actually enforce your limits.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            items(items, key = { it.title }) { item -> PermissionCard(item) }
        }
    }
}

@Composable
private fun PermissionCard(item: PermissionItem, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = if (item.granted) "Granted" else "Missing",
                tint = if (item.granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = item.title, style = MaterialTheme.typography.titleMedium)
                Text(text = item.description, style = MaterialTheme.typography.bodySmall)
            }
            if (!item.granted) {
                Button(onClick = item.onRequest) { Text(item.buttonLabel) }
            }
        }
    }
}
