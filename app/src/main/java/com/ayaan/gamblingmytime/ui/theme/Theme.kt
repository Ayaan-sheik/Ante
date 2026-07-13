package com.ayaan.gamblingmytime.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val CappuccinoScheme = lightColorScheme(
    primary = Color(0xFF75482B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3D5BC),
    onPrimaryContainer = Color(0xFF2C1506),
    secondary = Color(0xFF52634F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E7D2),
    onSecondaryContainer = Color(0xFF102110),
    background = Color(0xFFFFF8F0),
    onBackground = Color(0xFF2C211B),
    surface = Color(0xFFF4E8DC),
    onSurface = Color(0xFF2C211B),
    surfaceVariant = Color(0xFFEADACB),
    onSurfaceVariant = Color(0xFF66564A),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF857369),
    outlineVariant = Color(0xFFD7C4B7),
    scrim = Color.Black
)

private val MochaScheme = darkColorScheme(
    primary = Color(0xFFE7B98F),
    onPrimary = Color(0xFF3F210A),
    primaryContainer = Color(0xFF684225),
    onPrimaryContainer = Color(0xFFFFE9D5),
    secondary = Color(0xFFB8C8B3),
    onSecondary = Color(0xFF253225),
    secondaryContainer = Color(0xFF3B4939),
    onSecondaryContainer = Color(0xFFDCE8D8),
    background = Color(0xFF17110E),
    onBackground = Color(0xFFF5EDE6),
    surface = Color(0xFF2B201B),
    onSurface = Color(0xFFF5EDE6),
    surfaceVariant = Color(0xFF362923),
    onSurfaceVariant = Color(0xFFCDBEB2),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF690005),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF9B8A7E),
    outlineVariant = Color(0xFF4F4139),
    scrim = Color.Black
)

private val OledScheme = darkColorScheme(
    primary = Color(0xFFF0BF91),
    onPrimary = Color(0xFF432308),
    primaryContainer = Color(0xFF674024),
    onPrimaryContainer = Color(0xFFFFEAD6),
    secondary = Color(0xFFC1D0BB),
    onSecondary = Color(0xFF243125),
    secondaryContainer = Color(0xFF31402F),
    onSecondaryContainer = Color(0xFFE0EDDC),
    background = Color.Black,
    onBackground = Color(0xFFFFF3E8),
    surface = Color(0xFF120D0A),
    onSurface = Color(0xFFFFF3E8),
    surfaceVariant = Color(0xFF1C1410),
    onSurfaceVariant = Color(0xFFD2C3B8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C0004),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA59488),
    outlineVariant = Color(0xFF40342D),
    scrim = Color.Black
)

private val LocalAnteExtendedColors = staticCompositionLocalOf { AntePalettes.CappuccinoExtended }

object AnteDesignTokens {
    val extendedColors: AnteExtendedColors
        @Composable @ReadOnlyComposable get() = LocalAnteExtendedColors.current
}

@Composable
fun AnteTheme(
    themeMode: AnteThemeMode = AnteThemeMode.CAPPUCCINO,
    content: @Composable () -> Unit
) {
    val (scheme, extended) = when (themeMode) {
        AnteThemeMode.CAPPUCCINO -> CappuccinoScheme to AntePalettes.CappuccinoExtended
        AnteThemeMode.MOCHA -> MochaScheme to AntePalettes.MochaExtended
        AnteThemeMode.OLED -> OledScheme to AntePalettes.OledExtended
    }
    CompositionLocalProvider(LocalAnteExtendedColors provides extended) {
        MaterialTheme(colorScheme = scheme, typography = AnteTypography, content = content)
    }
}
