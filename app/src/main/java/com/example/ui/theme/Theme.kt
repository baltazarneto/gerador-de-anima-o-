package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KinoDarkColorScheme = darkColorScheme(
    primary = KinoCoral,
    onPrimary = KinoBg,
    primaryContainer = KinoCoralContainer,
    onPrimaryContainer = KinoCoralSoft,
    secondary = KinoCyan,
    onSecondary = KinoBg,
    secondaryContainer = KinoCyanContainer,
    onSecondaryContainer = KinoCyan,
    tertiary = KinoGold,
    onTertiary = KinoBg,
    tertiaryContainer = KinoGoldContainer,
    onTertiaryContainer = KinoGold,
    background = KinoBg,
    onBackground = KinoTextPrimary,
    surface = KinoSurface,
    onSurface = KinoTextPrimary,
    surfaceVariant = KinoSurfaceElevated,
    onSurfaceVariant = KinoTextSecondary,
    surfaceContainerLowest = KinoBg,
    surfaceContainerLow = KinoSurface,
    surfaceContainer = KinoSurfaceElevated,
    surfaceContainerHigh = KinoSurfaceHighest,
    surfaceContainerHighest = KinoOutline,
    outline = KinoOutline,
    outlineVariant = KinoOutlineSubtle,
    error = KinoError,
    onError = KinoBg,
    errorContainer = KinoErrorContainer,
    onErrorContainer = KinoError,
)

val KinoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KinoFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KinoDarkColorScheme,
        typography = KinoTypography,
        shapes = KinoShapes,
        content = content
    )
}
