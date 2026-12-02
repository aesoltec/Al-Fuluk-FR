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

private val SepiaZenColorScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = OnSepiaPrimary,
    primaryContainer = SepiaPrimaryContainer,
    onPrimaryContainer = OnSepiaPrimaryContainer,
    secondary = SepiaSecondary,
    onSecondary = OnSepiaSecondary,
    secondaryContainer = SepiaSecondaryContainer,
    onSecondaryContainer = OnSepiaSecondaryContainer,
    tertiary = SepiaTertiary,
    onTertiary = OnSepiaTertiary,
    tertiaryContainer = SepiaTertiaryContainer,
    onTertiaryContainer = OnSepiaTertiaryContainer,
    background = SepiaBackground,
    onBackground = InkOnSepia,
    surface = SepiaSurface,
    onSurface = InkOnSepia,
    surfaceVariant = SepiaSurfaceContainer,
    onSurfaceVariant = MutedInkOnSepia,
    surfaceContainerLowest = SepiaSurface,
    surfaceContainerLow = SepiaSurfaceLow,
    surfaceContainer = SepiaSurfaceContainer,
    surfaceContainerHigh = SepiaSurfaceHigh,
    outline = SepiaOutline,
    outlineVariant = SepiaOutlineVariant
)

@Composable
fun AlFulukTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    zenSepiaMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        zenSepiaMode -> SepiaZenColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
