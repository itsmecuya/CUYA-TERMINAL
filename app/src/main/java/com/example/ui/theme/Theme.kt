package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CuyaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CuyaTerminalTheme(
    accentPreset: AccentPreset = AccentPreset.PURPLE,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentPreset.primary,
        onPrimary = AmoledVoid,
        primaryContainer = SurfacePurpleTint,
        onPrimaryContainer = accentPreset.glow,
        secondary = accentPreset.deep,
        onSecondary = TextPrimary,
        secondaryContainer = SurfaceElevated2,
        onSecondaryContainer = accentPreset.glow,
        tertiary = accentPreset.glow,
        onTertiary = AmoledVoid,
        background = AmoledVoid,
        onBackground = TextPrimary,
        surface = AmoledBase,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceElevated1,
        onSurfaceVariant = TextSecondary,
        surfaceContainerLowest = AmoledVoid,
        surfaceContainerLow = AmoledBase,
        surfaceContainer = SurfaceElevated1,
        surfaceContainerHigh = SurfaceElevated2,
        surfaceContainerHighest = SurfacePurpleTint,
        outline = OutlineStrong,
        outlineVariant = OutlineSubtle,
        error = StatusCrashed,
        onError = AmoledVoid,
        errorContainer = StatusCrashedBg,
        onErrorContainer = StatusCrashed
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CuyaTypography,
        shapes = CuyaShapes,
        content = content
    )
}
