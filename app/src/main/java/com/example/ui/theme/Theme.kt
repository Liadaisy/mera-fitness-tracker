package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CampusFitLightColors = lightColorScheme(
    primary = LavenderPrimary,
    onPrimary = PastelSurface,
    primaryContainer = LavenderWash,
    onPrimaryContainer = DeepPlum,
    secondary = PastelPeach,
    onSecondary = OnPeach,
    secondaryContainer = LavenderWash,
    onSecondaryContainer = DeepPlum,
    tertiary = PastelSkyInk,
    onTertiary = PastelSurface,
    tertiaryContainer = PastelSkyWash,
    onTertiaryContainer = PastelSkyInk,
    background = PastelBackground,
    onBackground = DeepPlum,
    surface = PastelSurface,
    onSurface = DeepPlum,
    surfaceVariant = SoftLavenderSurface,
    onSurfaceVariant = MutedMauve,
    surfaceContainerLowest = PastelSurface,
    surfaceContainerLow = PastelBackground,
    surfaceContainer = SoftLavenderSurface,
    surfaceContainerHigh = SoftLavenderSurface,
    surfaceContainerHighest = HairlineOutline,
    outline = HairlineOutline,
    outlineVariant = SubtleOutline,
    error = DestructiveBerry,
    onError = PastelSurface,
    errorContainer = DestructiveWash,
    onErrorContainer = DestructiveBerry,
)

private val CampusFitDarkColors = darkColorScheme(
    primary = LavenderWash,
    onPrimary = DeepPlum,
    primaryContainer = LavenderPrimary,
    onPrimaryContainer = PastelSurface,
    secondary = PastelPeach,
    onSecondary = OnPeach,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = PastelPeach,
    tertiary = DarkSkyInk,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkSkyWash,
    onTertiaryContainer = DarkSkyInk,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkOutline,
    outline = DarkOutline,
    outlineVariant = DarkSurfaceVariant,
    error = DarkError,
    onError = DarkErrorWash,
    errorContainer = DarkErrorWash,
    onErrorContainer = DarkError,
)

val CampusFitShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CampusFitTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Keep CampusFit's soft pastel blush-cream, lavender, and peach palette
    val colorScheme = if (darkTheme) CampusFitDarkColors else CampusFitLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CampusFitTypography,
        shapes = CampusFitShapes,
        content = content,
    )
}
