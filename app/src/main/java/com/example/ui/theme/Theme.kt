package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DynamicIslandColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = TextPrimary,
    secondary = EmeraldGlow,
    onSecondary = OnEmerald,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = AmberWarning,
    tertiaryContainer = AmberContainer,
    error = CoralAlert,
    errorContainer = CoralContainer,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianOutline
)

@Composable
fun DynamicIslandTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DynamicIslandColorScheme,
        typography = Typography,
        content = content
    )
}
