package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CyberStrikeColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = TacticalVoid,
    primaryContainer = TacticalSurfaceHigh,
    onPrimaryContainer = CyberCyan,
    secondary = StrikeOrange,
    onSecondary = TacticalVoid,
    secondaryContainer = StrikeOrangeDim,
    onSecondaryContainer = TextPrimary,
    tertiary = ArmorBlue,
    onTertiary = TacticalVoid,
    background = TacticalVoid,
    onBackground = TextPrimary,
    surface = TacticalSlate,
    onSurface = TextPrimary,
    surfaceVariant = TacticalSurface,
    onSurfaceVariant = TextSecondary,
    outline = TacticalBorder,
    outlineVariant = TacticalSurfaceHigh,
    error = HealthCritical,
    onError = TextPrimary,
)

val TacticalShapes = Shapes(
    small = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
    medium = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
    large = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp),
)

@Composable
fun CyberStrikeTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CyberStrikeColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content,
    )
}
