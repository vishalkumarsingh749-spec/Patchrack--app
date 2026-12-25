package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = ObsidianBg,
    primaryContainer = AmberDim,
    onPrimaryContainer = AmberGlow,
    secondary = TealEffect,
    onSecondary = ObsidianBg,
    secondaryContainer = TealDim,
    onSecondaryContainer = TealEffect,
    tertiary = VioletThirdParty,
    onTertiary = ObsidianBg,
    tertiaryContainer = VioletDim,
    onTertiaryContainer = VioletThirdParty,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = RackSurface,
    onSurface = TextPrimary,
    surfaceVariant = RackSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ModuleWell,
    surfaceContainerLow = RackSurface,
    surfaceContainer = RackSurfaceHigh,
    surfaceContainerHigh = Color(0xFF242D3D),
    surfaceContainerHighest = Color(0xFF2E384B),
    outline = ConsoleBorder,
    outlineVariant = ConsoleBorderBright,
    error = CrimsonPeak,
    onError = TextPrimary,
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PatchRackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content,
    )
}
