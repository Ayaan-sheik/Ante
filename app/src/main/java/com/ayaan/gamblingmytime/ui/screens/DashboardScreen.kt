package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DashboardScreen(
    onNavigateToApps: () -> Unit,
    onNavigateToCasino: () -> Unit,
    onNavigateToBlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(modifier = modifier) { padding: PaddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "GamblingMyTime", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "Wager your remaining screen time to win more.",
                style = MaterialTheme.typography.bodyLarge
            )
            Button(onClick = onNavigateToApps) { Text("Monitored Apps") }
            Button(onClick = onNavigateToCasino) { Text("Casino Lobby") }
            Button(onClick = onNavigateToBlocked) { Text("Preview Blocked Screen") }
        }
    }
}
