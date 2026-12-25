package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CampusDarkColorScheme = darkColorScheme(
    primary = CampusCoral,
    onPrimary = Color(0xFF1A0D07),
    primaryContainer = CampusCoralContainerDark,
    onPrimaryContainer = CampusCoralSoft,
    secondary = CampusMint,
    onSecondary = Color(0xFF042117),
    secondaryContainer = CampusMintContainerDark,
    onSecondaryContainer = Color(0xFF7CF0C4),
    tertiary = CampusIndigo,
    onTertiary = Color(0xFF101336),
    tertiaryContainer = CampusIndigoContainerDark,
    onTertiaryContainer = Color(0xFFCED1FF),
    background = ObsidianBg,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianOnSurfaceMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceLow,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = CampusErrorDark,
    onError = Color(0xFF2B0000),
)

private val CampusLightColorScheme = lightColorScheme(
    primary = CampusCoralDeep,
    onPrimary = Color.White,
    primaryContainer = CampusCoralContainerLight,
    onPrimaryContainer = Color(0xFF4D1A06),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = CampusMintContainerLight,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    tertiaryContainer = CampusIndigoContainerLight,
    onTertiaryContainer = Color(0xFF1E1B4B),
    background = IvoryBg,
    onBackground = IvoryOnSurface,
    surface = IvorySurface,
    onSurface = IvoryOnSurface,
    surfaceVariant = IvorySurfaceHigh,
    onSurfaceVariant = IvoryOnSurfaceMuted,
    surfaceContainerLowest = IvorySurface,
    surfaceContainerLow = IvorySurfaceLow,
    surfaceContainer = IvorySurfaceLow,
    surfaceContainerHigh = IvorySurfaceHigh,
    surfaceContainerHighest = IvoryOutline,
    outline = IvoryOutline,
    outlineVariant = Color(0xFFE7E2D9),
    error = CampusErrorLight,
    onError = Color.White,
)

val CampusShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CampusCircleTheme(
    darkTheme: Boolean = true, // Bold warm obsidian default for college night hangout aesthetic
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CampusDarkColorScheme else CampusLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CampusTypography,
        shapes = CampusShapes,
        content = content
    )
}
