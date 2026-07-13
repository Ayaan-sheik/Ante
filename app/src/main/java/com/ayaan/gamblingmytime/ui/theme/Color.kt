package com.ayaan.gamblingmytime.ui.theme

import androidx.compose.ui.graphics.Color

/** Product theme selected by the user. Dynamic colour is intentionally not part of V1. */
enum class AnteThemeMode { CAPPUCCINO, MOCHA, OLED }

data class AnteExtendedColors(
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color
)

internal object AntePalettes {
    val CappuccinoExtended = AnteExtendedColors(
        surfaceLowest = Color(0xFFFFFFFF),
        surfaceLow = Color(0xFFFAF0E6),
        surfaceHigh = Color(0xFFEADACB),
        surfaceHighest = Color(0xFFDFCBBB),
        warning = Color(0xFF805600),
        warningContainer = Color(0xFFFFE2A8),
        onWarningContainer = Color(0xFF291900),
        success = Color(0xFF4F6351),
        successContainer = Color(0xFFD1E8D2),
        onSuccessContainer = Color(0xFF102110)
    )

    val MochaExtended = AnteExtendedColors(
        surfaceLowest = Color(0xFF100B09),
        surfaceLow = Color(0xFF211814),
        surfaceHigh = Color(0xFF362923),
        surfaceHighest = Color(0xFF44352D),
        warning = Color(0xFFE7C06F),
        warningContainer = Color(0xFF584500),
        onWarningContainer = Color(0xFFFFE08B),
        success = Color(0xFFA8C7A8),
        successContainer = Color(0xFF2E4E34),
        onSuccessContainer = Color(0xFFC4EBC3)
    )

    val OledExtended = AnteExtendedColors(
        surfaceLowest = Color.Black,
        surfaceLow = Color(0xFF0A0705),
        surfaceHigh = Color(0xFF1C1410),
        surfaceHighest = Color(0xFF281D17),
        warning = Color(0xFFF0C978),
        warningContainer = Color(0xFF4C3A00),
        onWarningContainer = Color(0xFFFFE08B),
        success = Color(0xFFB3D1B2),
        successContainer = Color(0xFF263F2B),
        onSuccessContainer = Color(0xFFC4EBC3)
    )
}
