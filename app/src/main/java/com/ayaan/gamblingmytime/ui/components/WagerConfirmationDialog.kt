package com.ayaan.gamblingmytime.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun WagerConfirmationDialog(
    appName: String,
    minutesAtRisk: Int,
    availableMinutes: Int,
    possibleGain: String,
    odds: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm time wager") },
        text = {
            Text(
                "$minutesAtRisk minute${if (minutesAtRisk == 1) "" else "s"} of $appName time " +
                    "will be at risk from $availableMinutes available whole minutes. Maximum loss: " +
                    "$minutesAtRisk min. Possible gain: $possibleGain. Losses take effect immediately; " +
                    "reaching zero locks the app for the allowance period. $odds"
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Confirm wager") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
