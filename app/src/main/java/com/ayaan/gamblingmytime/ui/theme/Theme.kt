package com.ayaan.gamblingmytime.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Dark-only "casino felt" color scheme. No light theme is offered by design.
private val CasinoDarkColorScheme = darkColorScheme(
    primary = CasinoGold,
    onPrimary = FeltGreenDark,
    secondary = CasinoRed,
    onSecondary = OffWhite,
    tertiary = CasinoGoldMuted,
    background = FeltGreenDark,
    onBackground = OffWhite,
    surface = FeltGreenSurface,
    onSurface = OffWhite,
    surfaceVariant = FeltGreenElevated,
    onSurfaceVariant = MutedGrey,
    error = CasinoRedBright,
    onError = OffWhite,
    outline = CasinoGoldMuted
)

@Composable
fun GamblingMyTimeTheme(
    // Dark theme only, regardless of system setting.
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CasinoDarkColorScheme,
        typography = CasinoTypography,
        content = content
    )
}
