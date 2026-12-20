package com.example.arrowescape.core.theme

import androidx.compose.ui.graphics.Color
import com.example.arrowescape.game.models.AppThemeMode

data class ArrowEscapePalette(
    val background: Color,
    val secondaryBackground: Color,
    val controlBackground: Color,
    val primaryLavender: Color,
    val secondaryLavender: Color,
    val accentBlue: Color,
    val heartRed: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val disabledText: Color,
    val starGold: Color,
    val successGreen: Color,
    val boardCellDot: Color,
    val divider: Color
)

val ClassicNavyPalette = ArrowEscapePalette(
    background = Color(0xFF1E1F2D),
    secondaryBackground = Color(0xFF292C40),
    controlBackground = Color(0xFF414A73),
    primaryLavender = Color(0xFFA9B6F5),
    secondaryLavender = Color(0xFFB9C4FA),
    accentBlue = Color(0xFF596CFF),
    heartRed = Color(0xFFFF4659),
    primaryText = Color(0xFFF2F2FF),
    secondaryText = Color(0xFF939BBE),
    disabledText = Color(0xFF626987),
    starGold = Color(0xFFFFC857),
    successGreen = Color(0xFF4ADE80),
    boardCellDot = Color(0xFF343852),
    divider = Color(0xFF323650)
)

val HighContrastPalette = ArrowEscapePalette(
    background = Color(0xFF11121B),
    secondaryBackground = Color(0xFF1D2033),
    controlBackground = Color(0xFF3E4A80),
    primaryLavender = Color(0xFFD6DEFF),
    secondaryLavender = Color(0xFFFFFFFF),
    accentBlue = Color(0xFF6C7EFF),
    heartRed = Color(0xFFFF4D62),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFFC0C7E6),
    disabledText = Color(0xFF7780A3),
    starGold = Color(0xFFFFD84D),
    successGreen = Color(0xFF5CF292),
    boardCellDot = Color(0xFF42486B),
    divider = Color(0xFF3D4363)
)

val ColorBlindSafePalette = ArrowEscapePalette(
    background = Color(0xFF1E1F2D),
    secondaryBackground = Color(0xFF292C40),
    controlBackground = Color(0xFF414A73),
    primaryLavender = Color(0xFF8CD3FF),
    secondaryLavender = Color(0xFFB8E6FF),
    accentBlue = Color(0xFF3B82F6),
    heartRed = Color(0xFFFF8C42), // High-visibility amber-orange for red-green color-blindness
    primaryText = Color(0xFFF2F2FF),
    secondaryText = Color(0xFF9FB0D6),
    disabledText = Color(0xFF626987),
    starGold = Color(0xFFFFD166),
    successGreen = Color(0xFF38BDF8),
    boardCellDot = Color(0xFF363C59),
    divider = Color(0xFF323650)
)

fun paletteForMode(mode: AppThemeMode): ArrowEscapePalette = when (mode) {
    AppThemeMode.CLASSIC_NAVY -> ClassicNavyPalette
    AppThemeMode.HIGH_CONTRAST -> HighContrastPalette
    AppThemeMode.COLOR_BLIND_SAFE -> ColorBlindSafePalette
}
