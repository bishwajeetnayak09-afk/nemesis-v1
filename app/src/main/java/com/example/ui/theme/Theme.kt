package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NemesisDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = CyberSurfaceElevated,
    onPrimaryContainer = ElectricCyan,
    secondary = NeonCrimson,
    onSecondary = TextPrimary,
    secondaryContainer = NeonCrimsonDim,
    onSecondaryContainer = TextPrimary,
    tertiary = SolarAmber,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = CyberSurface,
    onSurface = TextPrimary,
    surfaceVariant = CyberSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CyberBorder,
    error = NeonCrimson,
    onError = TextPrimary
)

private val NemesisShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun NemesisArenaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NemesisDarkColorScheme,
        typography = NemesisTypography,
        shapes = NemesisShapes,
        content = content
    )
}
