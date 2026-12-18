package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ClipForgeDarkColorScheme = darkColorScheme(
    primary = ElectricPurple,
    onPrimary = TextPrimary,
    primaryContainer = ElectricPurpleContainer,
    onPrimaryContainer = ElectricPurpleBright,
    secondary = ElectricBlue,
    onSecondary = StudioBackground,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = ElectricBlue,
    tertiary = ScoreEmerald,
    onTertiary = StudioBackground,
    tertiaryContainer = ScoreEmeraldContainer,
    onTertiaryContainer = ScoreEmerald,
    background = StudioBackground,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioBackground,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioOutlineBright,
    outline = StudioOutline,
    outlineVariant = StudioOutlineBright,
    error = AlertRose,
    onError = TextPrimary,
    errorContainer = AlertRoseContainer,
    onErrorContainer = AlertRose
)

val ClipForgeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClipForgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ClipForgeDarkColorScheme,
        typography = Typography,
        shapes = ClipForgeShapes,
        content = content
    )
}
