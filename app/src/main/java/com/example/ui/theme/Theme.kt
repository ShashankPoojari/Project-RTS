package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorOutlineSubtle = androidx.compose.ui.graphics.Color(0xFF233244)

private val PrivateCommandColorScheme = darkColorScheme(
    primary = CommandAmber,
    onPrimary = CommandVoid,
    primaryContainer = CommandAmberDark,
    onPrimaryContainer = CommandAmber,
    secondary = RadarCyan,
    onSecondary = CommandVoid,
    secondaryContainer = RadarCyanDark,
    onSecondaryContainer = RadarCyan,
    tertiary = TacticalTeal,
    onTertiary = CommandVoid,
    background = CommandVoid,
    onBackground = TextPrimary,
    surface = CommandDeck,
    onSurface = TextPrimary,
    surfaceVariant = ArmoredSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = ArmoredSurface,
    surfaceContainerHigh = ArmoredSurfaceElevated,
    outline = TacticalBorder,
    outlineVariant = ColorOutlineSubtle,
    error = StatusCritical,
    onError = TextPrimary
)

val TacticalShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun PrivateCommandTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PrivateCommandColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content
    )
}
