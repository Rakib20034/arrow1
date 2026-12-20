package com.example.arrowescape.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.arrowescape.game.models.AppThemeMode

val LocalArrowPalette = staticCompositionLocalOf { ClassicNavyPalette }

private val ArrowEscapeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ArrowEscapeTheme(
    themeMode: AppThemeMode = AppThemeMode.CLASSIC_NAVY,
    content: @Composable () -> Unit
) {
    val palette = paletteForMode(themeMode)
    val colorScheme = darkColorScheme(
        primary = palette.accentBlue,
        onPrimary = palette.primaryText,
        primaryContainer = palette.controlBackground,
        onPrimaryContainer = palette.primaryText,
        secondary = palette.primaryLavender,
        onSecondary = palette.background,
        secondaryContainer = palette.secondaryBackground,
        onSecondaryContainer = palette.secondaryLavender,
        background = palette.background,
        onBackground = palette.primaryText,
        surface = palette.secondaryBackground,
        onSurface = palette.primaryText,
        surfaceVariant = palette.controlBackground,
        onSurfaceVariant = palette.secondaryText,
        error = palette.heartRed,
        onError = palette.primaryText,
        outline = palette.divider
    )

    CompositionLocalProvider(LocalArrowPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ArrowEscapeTypography,
            shapes = ArrowEscapeShapes,
            content = content
        )
    }
}
