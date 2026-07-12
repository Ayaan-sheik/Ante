package com.ayaan.gamblingmytime.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Full-screen "you went bust" interstitial shown by every game screen the moment a wager result
 * zeroes out an app's bankroll. No way to keep playing — the only action is back to Dashboard,
 * mirroring the hard-block enforcement overlay's tone.
 */
@Composable
fun BustInterstitial(appName: String, onBackToDashboard: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "🎰 YOU WENT BUST",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            text = "on $appName",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "The house always wins. See you tomorrow.",
            style = MaterialTheme.typography.bodyLarge
        )
        Button(onClick = onBackToDashboard) {
            Text("Back to Dashboard")
        }
    }
}
