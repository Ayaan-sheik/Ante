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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.feedback.GameFeedback
import kotlinx.coroutines.flow.first

/**
 * Full-screen "you went bust" interstitial shown by every game screen the moment a wager result
 * zeroes out an app's bankroll. No way to keep playing — the only action is back to Dashboard,
 * mirroring the hard-block enforcement overlay's tone. Also the single place that fires the bust
 * haptic/tone feedback, since every game routes through here on bust.
 */
@Composable
fun BustInterstitial(
    appName: String,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier,
    packageName: String = appName
) {
    val context = LocalContext.current
    LaunchedEffect(packageName) {
        val enabled = AppContainer.settingsStore().soundHapticsEnabled.first()
        GameFeedback.bust(context, enabled)
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Limit reached",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            text = appName,
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "A wager used the remaining allowance. There is no instant reset; access returns in the next allowance period.",
            style = MaterialTheme.typography.bodyLarge
        )
        Button(onClick = onBackToDashboard) {
            Text("Return to Today")
        }
    }
}
