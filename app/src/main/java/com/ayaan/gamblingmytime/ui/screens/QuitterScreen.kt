package com.ayaan.gamblingmytime.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import kotlinx.coroutines.delay

private const val HOLD_TO_CONFIRM_MS = 10_000L
private const val TICK_MS = 50L

/**
 * The "Quitter?" uninstall-friction screen — one last guilt trip before letting the user leave.
 * Shows lifetime stats (reusing [StatsAggregator] via [StatsViewModel]) as a "here's what you'd
 * be walking away from" pitch, then requires a continuous 10-second hold on the confirm button
 * before it fires a plain `ACTION_DELETE` intent at the system uninstall dialog. No device-admin
 * tricks — the system dialog can always be backed out of, this is friction, not a lock.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuitterScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val statsViewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.Factory(AppContainer.economyRepository())
    )
    val lifetime by statsViewModel.lifetimeStats.collectAsState()

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var holdProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            val startedAt = System.currentTimeMillis()
            while (isPressed && holdProgress < 1f) {
                delay(TICK_MS)
                val elapsed = System.currentTimeMillis() - startedAt
                holdProgress = (elapsed.toFloat() / HOLD_TO_CONFIRM_MS).coerceIn(0f, 1f)
            }
            if (holdProgress >= 1f) {
                val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${context.packageName}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        } else {
            holdProgress = 0f
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Quitter?") },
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
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "Uninstalling is the coward's cash-out.",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = "Every real gambler knows the house always wins eventually — walking away " +
                    "early just means you never found out how much you had. Here's what you've " +
                    "played so far:",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(text = "Total minutes wagered: ${lifetime.totalWageredMinutes}", style = MaterialTheme.typography.bodyLarge)
            Text(text = "Net minutes won: ${lifetime.netMinutes}", style = MaterialTheme.typography.bodyLarge)
            Text(text = "Times you went bust: ${lifetime.bustsCount}", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "That's ${lifetime.totalWageredMinutes} minutes you spent gambling instead of " +
                    "doomscrolling. Uninstalling now just means you go back to doomscrolling for free.",
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = "If you're sure, hold the button below for 10 seconds.",
                style = MaterialTheme.typography.bodyMedium
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {},
                    interactionSource = interactionSource,
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Text(if (holdProgress > 0f) "Keep holding…" else "Hold to uninstall")
                }
            }
            LinearProgressIndicator(
                progress = { holdProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
            )
        }
    }
}
