package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkOnEmerald,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkOnEmeraldContainer,
    secondary = DarkGoldSecondary,
    onSecondary = DarkOnGold,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = DarkOnGoldContainer,
    tertiary = DarkCinnabarTertiary,
    onTertiary = DarkOnCinnabar,
    tertiaryContainer = DarkCinnabarContainer,
    onTertiaryContainer = DarkOnCinnabarContainer,
    background = NightBackground,
    onBackground = ParchmentOnNight,
    surface = NightSurface,
    onSurface = ParchmentOnNight,
    surfaceVariant = NightSurfaceContainer,
    onSurfaceVariant = MutedOnNight,
    surfaceContainerLowest = NightBackground,
    surfaceContainerLow = NightSurfaceLow,
    surfaceContainer = NightSurfaceContainer,
    surfaceContainerHigh = NightSurfaceHigh,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldInk,
    onPrimary = OnEmeraldInk,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = AntiqueGold,
    onSecondary = OnAntiqueGold,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = CinnabarRubric,
    onTertiary = OnCinnabarRubric,
    tertiaryContainer = CinnabarContainer,
    onTertiaryContainer = OnCinnabarContainer,
    background = VellumBackground,
    onBackground = InkOnVellum,
    surface = VellumSurface,
    onSurface = InkOnVellum,
    surfaceVariant = VellumSurfaceContainer,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = VellumSurface,
    surfaceContainerLow = VellumSurfaceLow,
    surfaceContainer = VellumSurfaceContainer,
    surfaceContainerHigh = VellumSurfaceHigh,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineVariant
)

@Composable
fun AlFulukTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
