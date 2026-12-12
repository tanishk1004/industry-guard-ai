package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val IndustrialColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = IndustrialNavy,
    primaryContainer = ElectricCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = IndustrialBlue,
    onSecondary = TextPrimary,
    secondaryContainer = IndustrialBlueDim,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusPurple,
    onTertiary = TextPrimary,
    background = IndustrialNavy,
    onBackground = TextPrimary,
    surface = IndustrialGraphite,
    onSurface = TextPrimary,
    surfaceVariant = IndustrialCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = IndustrialNavy,
    surfaceContainerLow = IndustrialGraphite,
    surfaceContainer = IndustrialCard,
    surfaceContainerHigh = IndustrialCardElevated,
    outline = IndustrialBorder,
    outlineVariant = IndustrialBorder.copy(alpha = 0.55f),
    error = StatusRed,
    onError = TextPrimary
)

private val IndustrialShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun IndustrialGuardTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = IndustrialColorScheme,
        typography = IndustrialTypography,
        shapes = IndustrialShapes,
        content = content
    )
}
