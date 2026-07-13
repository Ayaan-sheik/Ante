package com.ayaan.gamblingmytime.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.gamblingmytime.di.AppContainer
import com.ayaan.gamblingmytime.games.CoinFlipState
import com.ayaan.gamblingmytime.games.CoinSide
import com.ayaan.gamblingmytime.ui.components.BustInterstitial
import com.ayaan.gamblingmytime.ui.components.WagerSelector
import com.ayaan.gamblingmytime.ui.components.WagerConfirmationDialog

@Composable
fun CoinFlipScreen(
    packageName: String,
    onBackToDashboard: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: CoinFlipViewModel = viewModel(
        factory = CoinFlipViewModel.Factory(AppContainer.economyRepository(), packageName)
    )
    val economyState by viewModel.economyState.collectAsState()
    val reducedMotion by AppContainer.settingsStore().reducedMotion.collectAsState(initial = false)
    val flip = viewModel.flipState
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingRisk by remember { mutableStateOf(0) }

    pendingAction?.let { action ->
        WagerConfirmationDialog(
            appName = economyState?.appName ?: packageName,
            minutesAtRisk = pendingRisk,
            availableMinutes = economyState?.wagerableMinutes ?: 0,
            possibleGain = "the live pot doubles after a correct pick",
            odds = "Each flip is a 50/50 outcome.",
            onConfirm = { pendingAction = null; action() },
            onDismiss = { pendingAction = null }
        )
    }

    if (viewModel.bustedOut) {
        BustInterstitial(
            appName = economyState?.appName ?: packageName,
            onBackToDashboard = onBackToDashboard,
            modifier = modifier,
            packageName = packageName
        )
        return
    }

    val rotation by animateFloatAsState(
        targetValue = (flip?.flips ?: 0) * 360f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 500),
        label = "coin-flip-rotation"
    )

    Scaffold(modifier = modifier) { padding: PaddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = "Coin flip", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${economyState?.appName ?: packageName} · ${economyState?.remainingMinutes ?: 0} min available",
                style = MaterialTheme.typography.bodyMedium
            )

            Box(
                modifier = Modifier
                    .size(96.dp)
                    .align(Alignment.CenterHorizontally)
                    .rotate(rotation % 360f)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = flip?.lastResult?.let { if (it == CoinSide.HEADS) "H" else "T" } ?: "?",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }

            if (flip == null) {
                WagerSelector(
                    wagerMinutes = viewModel.wagerMinutes,
                    maxMinutes = economyState?.wagerableMinutes ?: 1,
                    onWagerChange = viewModel::setWager
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        pendingRisk = viewModel.wagerMinutes
                        pendingAction = { viewModel.startFlip(CoinSide.HEADS) }
                    }, modifier = Modifier.weight(1f)) {
                        Text("Heads")
                    }
                    Button(onClick = {
                        pendingRisk = viewModel.wagerMinutes
                        pendingAction = { viewModel.startFlip(CoinSide.TAILS) }
                    }, modifier = Modifier.weight(1f)) {
                        Text("Tails")
                    }
                }
            } else if (flip.active) {
                Text(
                    text = "Pot: ${flip.potMinutes} min (flip #${flip.flips})",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(text = "Let it ride, or cash out now.", style = MaterialTheme.typography.bodyMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        pendingRisk = flip.initialWagerMinutes
                        pendingAction = { viewModel.ride(CoinSide.HEADS) }
                    }, modifier = Modifier.weight(1f)) {
                        Text("Ride: Heads")
                    }
                    Button(onClick = {
                        pendingRisk = flip.initialWagerMinutes
                        pendingAction = { viewModel.ride(CoinSide.TAILS) }
                    }, modifier = Modifier.weight(1f)) {
                        Text("Ride: Tails")
                    }
                }
                OutlinedButton(onClick = viewModel::cashOut, modifier = Modifier.fillMaxWidth()) {
                    Text("Cash Out (+${flip.potMinutes - flip.initialWagerMinutes} min)")
                }
            } else {
                ResultBanner(flip)
                viewModel.tableLimitMessage?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                Button(onClick = viewModel::newRound, modifier = Modifier.fillMaxWidth()) {
                    Text("Play Again")
                }
            }

            OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                Text("Leave Table")
            }
        }
    }
}

@Composable
private fun ResultBanner(flip: CoinFlipState, modifier: Modifier = Modifier) {
    val outcome = flip.outcomeMinutes ?: 0
    val (label, color) = when {
        flip.busted -> "Lost the pot. $outcome min" to MaterialTheme.colorScheme.error
        flip.cashedOut && outcome >= 0 -> "Cashed out +$outcome min" to MaterialTheme.colorScheme.primary
        else -> "Cashed out $outcome min" to MaterialTheme.colorScheme.error
    }
    Text(text = label, style = MaterialTheme.typography.titleLarge, color = color, modifier = modifier)
}
