package com.emutoolbox.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The one Game Boy scheme. It ignores the wallpaper and the system dark mode, and sets every slot
 * so no Material default leaks in.
 */
private val GameBoyColorScheme = lightColorScheme(
    primary = GameBoy.ButtonRed,
    onPrimary = GameBoy.White,
    primaryContainer = GameBoy.ButtonRed,
    onPrimaryContainer = GameBoy.White,
    inversePrimary = GameBoy.ScreenGreen,
    secondary = GameBoy.StartSelectGrey,
    onSecondary = GameBoy.White,
    secondaryContainer = GameBoy.StartSelectGrey,
    onSecondaryContainer = GameBoy.White,
    tertiary = GameBoy.ScreenDarkGreen,
    onTertiary = GameBoy.White,
    tertiaryContainer = GameBoy.ScreenGreen,
    onTertiaryContainer = GameBoy.ScreenDarkestGreen,
    background = GameBoy.Body,
    onBackground = GameBoy.Ink,
    surface = GameBoy.Body,
    onSurface = GameBoy.Ink,
    surfaceVariant = GameBoy.Frame,
    onSurfaceVariant = GameBoy.InkMuted,
    // Same as the surface, so tonal elevation never tints a surface.
    surfaceTint = GameBoy.Body,
    inverseSurface = GameBoy.Ink,
    inverseOnSurface = GameBoy.Body,
    error = GameBoy.Error,
    onError = GameBoy.White,
    errorContainer = GameBoy.Body,
    onErrorContainer = GameBoy.Error,
    outline = GameBoy.StartSelectGrey,
    outlineVariant = GameBoy.Frame,
    scrim = Color.Black,
    surfaceBright = GameBoy.Body,
    surfaceContainer = GameBoy.Body,
    surfaceContainerHigh = GameBoy.Body,
    surfaceContainerHighest = GameBoy.Body,
    surfaceContainerLow = GameBoy.Body,
    surfaceContainerLowest = GameBoy.Body,
    surfaceDim = GameBoy.Frame,
    primaryFixed = GameBoy.ButtonRed,
    primaryFixedDim = GameBoy.ButtonRed,
    onPrimaryFixed = GameBoy.White,
    onPrimaryFixedVariant = GameBoy.White,
    secondaryFixed = GameBoy.StartSelectGrey,
    secondaryFixedDim = GameBoy.StartSelectGrey,
    onSecondaryFixed = GameBoy.White,
    onSecondaryFixedVariant = GameBoy.White,
    tertiaryFixed = GameBoy.ScreenGreen,
    tertiaryFixedDim = GameBoy.ScreenGreen,
    onTertiaryFixed = GameBoy.ScreenDarkestGreen,
    onTertiaryFixedVariant = GameBoy.ScreenDarkestGreen,
)

/** Small radii for a hard-plastic look. */
private val GameBoyShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(8.dp),
)

@Composable
fun EmuToolBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GameBoyColorScheme, shapes = GameBoyShapes, content = content)
}
