package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PurplePrimary,
    onPrimary = Color.White,
    primaryContainer = LavenderContainer,
    onPrimaryContainer = OnLavenderContainer,
    secondary = PlumSecondary,
    onSecondary = Color.White,
    secondaryContainer = SoftLilacContainer,
    onSecondaryContainer = OnSoftLilacContainer,
    tertiary = EmblemMagenta,
    onTertiary = Color.White,
    tertiaryContainer = EmblemMagentaContainer,
    onTertiaryContainer = OnEmblemMagentaContainer,
    background = LavenderBackground,
    onBackground = DeepPlumInk,
    surface = CloudSurface,
    onSurface = DeepPlumInk,
    surfaceVariant = SoftPurpleSurfaceVariant,
    onSurfaceVariant = MutedVioletInk,
    outline = OutlinePurple,
    outlineVariant = OutlinePurpleSubtle,
    error = StatusDanger,
    onError = Color.White,
    errorContainer = StatusDangerContainer,
    onErrorContainer = StatusDanger,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SafaMarwaTheme(
    content: @Composable () -> Unit,
) {
    // Keep a crisp white display with Safa Marwa purple branding regardless of system dark mode.
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
