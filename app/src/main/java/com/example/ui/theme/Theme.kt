package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = ObsidianAbyss,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyan,
    secondary = ElectricCobalt,
    onSecondary = ObsidianAbyss,
    secondaryContainer = ElevatedHudPanel,
    onSecondaryContainer = HudTextPrimary,
    tertiary = TacticalAmber,
    onTertiary = ObsidianAbyss,
    tertiaryContainer = TacticalAmberContainer,
    onTertiaryContainer = TacticalAmber,
    background = ObsidianAbyss,
    onBackground = HudTextPrimary,
    surface = DeepHudSurface,
    onSurface = HudTextPrimary,
    surfaceVariant = ElevatedHudPanel,
    onSurfaceVariant = HudTextSecondary,
    outline = HudOutlineSubtle,
    outlineVariant = HudOutlineBright,
    error = AlertCrimson,
    onError = HudTextPrimary,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson
)

private val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisHubTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
