package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeOption(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewBg: Color,
    val storyRingColors: List<Color>,
) {
    AURORA(
        displayName = "Aurora Glow",
        subtitle = "Soft pearl, violet & coral",
        isDark = false,
        previewPrimary = AuroraPrimary,
        previewSecondary = AuroraSecondary,
        previewBg = AuroraBg,
        storyRingColors = listOf(AuroraPrimary, AuroraTertiary, AuroraSecondary, Color(0xFFFFB27E)),
    ),
    MIDNIGHT(
        displayName = "Insta Dark",
        subtitle = "True OLED black & rose",
        isDark = true,
        previewPrimary = IgPink,
        previewSecondary = IgOrange,
        previewBg = ObsidianBg,
        storyRingColors = listOf(IgYellow, IgOrange, IgPink, IgPurple),
    ),
    LIGHT(
        displayName = "Insta Light",
        subtitle = "Crisp pure white feed",
        isDark = false,
        previewPrimary = IgPink,
        previewSecondary = IgPurple,
        previewBg = IvoryBg,
        storyRingColors = listOf(IgYellow, IgOrange, IgPink, IgPurple),
    ),
    WINTER(
        displayName = "Winter Ice",
        subtitle = "Frosted glacier & snowfall",
        isDark = true,
        previewPrimary = IcePrimary,
        previewSecondary = IceSecondary,
        previewBg = IceBg,
        storyRingColors = listOf(IceSecondary, IcePrimary, IceTertiary, Color(0xFF818CF8)),
    ),
    SUNSET(
        displayName = "Sunset Glow",
        subtitle = "Plum & rose gradient",
        isDark = true,
        previewPrimary = IgOrange,
        previewSecondary = IgPink,
        previewBg = SunsetBg,
        storyRingColors = listOf(IgYellow, IgOrange, IgPink, Color(0xFFD946EF)),
    ),
    MINT(
        displayName = "Neon Mint",
        subtitle = "Dark slate & emerald",
        isDark = true,
        previewPrimary = MintAccent,
        previewSecondary = MintAccentSecondary,
        previewBg = MintBg,
        storyRingColors = listOf(Color(0xFF34D399), MintAccent, Color(0xFF38BDF8)),
    ),
    OCEAN(
        displayName = "Ocean Blue",
        subtitle = "Deep navy & sky",
        isDark = true,
        previewPrimary = OceanAccent,
        previewSecondary = OceanAccentSecondary,
        previewBg = OceanBg,
        storyRingColors = listOf(Color(0xFF38BDF8), OceanAccentSecondary, Color(0xFFC084FC)),
    );

    companion object {
        fun fromKey(raw: String?): AppThemeOption =
            entries.firstOrNull { it.name == raw } ?: MIDNIGHT
    }
}

val LocalStoryRingColors = staticCompositionLocalOf<List<Color>> {
    listOf(IgYellow, IgOrange, IgPink, IgPurple)
}

@Composable
fun storyRingBrush(): Brush {
    val colors = LocalStoryRingColors.current
    return Brush.linearGradient(colors)
}

private val MidnightColorScheme = darkColorScheme(
    primary = IgPink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF361224),
    onPrimaryContainer = Color(0xFFFFB2CE),
    secondary = IgOrange,
    onSecondary = Color(0xFF210B00),
    secondaryContainer = Color(0xFF381E12),
    onSecondaryContainer = Color(0xFFFFC8A8),
    tertiary = IgPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF2F1442),
    onTertiaryContainer = Color(0xFFE6C2FF),
    background = ObsidianBg,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianOnSurfaceMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurfaceLow,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = IgRed,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = IgPink,
    onPrimary = Color.White,
    primaryContainer = CampusCoralContainerLight,
    onPrimaryContainer = Color(0xFF5A0B2B),
    secondary = IgOrange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDE3),
    onSecondaryContainer = Color(0xFF4F1C00),
    tertiary = IgPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = Color(0xFF3B0764),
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
    outlineVariant = Color(0xFFE7E7EE),
    error = CampusErrorLight,
    onError = Color.White,
)

private val SunsetColorScheme = darkColorScheme(
    primary = IgOrange,
    onPrimary = Color(0xFF210900),
    primaryContainer = Color(0xFF471F14),
    onPrimaryContainer = Color(0xFFFFC6A8),
    secondary = IgPink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF4A1530),
    onSecondaryContainer = Color(0xFFFFB2D0),
    tertiary = Color(0xFFD946EF),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF3E184A),
    onTertiaryContainer = Color(0xFFF3C4FF),
    background = SunsetBg,
    onBackground = SunsetOnSurface,
    surface = SunsetSurface,
    onSurface = SunsetOnSurface,
    surfaceVariant = SunsetSurfaceHigh,
    onSurfaceVariant = SunsetOnSurfaceMuted,
    surfaceContainerLowest = SunsetBg,
    surfaceContainerLow = SunsetSurface,
    surfaceContainer = SunsetSurfaceLow,
    surfaceContainerHigh = SunsetSurfaceHigh,
    surfaceContainerHighest = SunsetSurfaceHighest,
    outline = SunsetOutline,
    outlineVariant = Color(0xFF31203B),
    error = CampusErrorDark,
    onError = Color.White,
)

private val MintColorScheme = darkColorScheme(
    primary = MintAccent,
    onPrimary = Color(0xFF04241F),
    primaryContainer = Color(0xFF0E3832),
    onPrimaryContainer = Color(0xFF9DF6EA),
    secondary = MintAccentSecondary,
    onSecondary = Color(0xFF042417),
    secondaryContainer = Color(0xFF103628),
    onSecondaryContainer = Color(0xFF9AF7CB),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF032133),
    tertiaryContainer = Color(0xFF0C3045),
    onTertiaryContainer = Color(0xFFB3E5FC),
    background = MintBg,
    onBackground = MintOnSurface,
    surface = MintSurface,
    onSurface = MintOnSurface,
    surfaceVariant = MintSurfaceHigh,
    onSurfaceVariant = MintOnSurfaceMuted,
    surfaceContainerLowest = MintBg,
    surfaceContainerLow = MintSurface,
    surfaceContainer = MintSurfaceLow,
    surfaceContainerHigh = MintSurfaceHigh,
    surfaceContainerHighest = MintSurfaceHighest,
    outline = MintOutline,
    outlineVariant = Color(0xFF1D302B),
    error = CampusErrorDark,
    onError = Color.White,
)

private val OceanColorScheme = darkColorScheme(
    primary = OceanAccent,
    onPrimary = Color(0xFF032033),
    primaryContainer = Color(0xFF0D334F),
    onPrimaryContainer = Color(0xFFB5E8FF),
    secondary = OceanAccentSecondary,
    onSecondary = Color(0xFF0F143D),
    secondaryContainer = Color(0xFF1F2654),
    onSecondaryContainer = Color(0xFFD0D5FF),
    tertiary = CampusMint,
    onTertiary = Color(0xFF042117),
    tertiaryContainer = CampusMintContainerDark,
    onTertiaryContainer = Color(0xFF7CF0C4),
    background = OceanBg,
    onBackground = OceanOnSurface,
    surface = OceanSurface,
    onSurface = OceanOnSurface,
    surfaceVariant = OceanSurfaceHigh,
    onSurfaceVariant = OceanOnSurfaceMuted,
    surfaceContainerLowest = OceanBg,
    surfaceContainerLow = OceanSurface,
    surfaceContainer = OceanSurfaceLow,
    surfaceContainerHigh = OceanSurfaceHigh,
    surfaceContainerHighest = OceanSurfaceHighest,
    outline = OceanOutline,
    outlineVariant = Color(0xFF1A2A47),
    error = CampusErrorDark,
    onError = Color.White,
)

private val WinterColorScheme = darkColorScheme(
    primary = IcePrimary,
    onPrimary = Color(0xFF032033),
    primaryContainer = Color(0xFF103A59),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = IceSecondary,
    onSecondary = Color(0xFF062135),
    secondaryContainer = Color(0xFF163D5A),
    onSecondaryContainer = Color(0xFFF0F9FF),
    tertiary = IceTertiary,
    onTertiary = Color(0xFF021E30),
    tertiaryContainer = Color(0xFF0F3554),
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = IceBg,
    onBackground = IceOnSurface,
    surface = IceSurface,
    onSurface = IceOnSurface,
    surfaceVariant = IceSurfaceHigh,
    onSurfaceVariant = IceOnSurfaceMuted,
    surfaceContainerLowest = IceBg,
    surfaceContainerLow = IceSurfaceLow,
    surfaceContainer = IceSurfaceLow,
    surfaceContainerHigh = IceSurfaceHigh,
    surfaceContainerHighest = IceSurfaceHighest,
    outline = IceOutline,
    outlineVariant = IceOutlineSubtle,
    error = CampusErrorDark,
    onError = Color.White,
)

private val AuroraColorScheme = lightColorScheme(
    primary = AuroraPrimary,
    onPrimary = Color.White,
    primaryContainer = AuroraPrimaryContainer,
    onPrimaryContainer = Color(0xFF2B1B8C),
    secondary = AuroraSecondary,
    onSecondary = Color.White,
    secondaryContainer = AuroraSecondaryContainer,
    onSecondaryContainer = Color(0xFF6E143A),
    tertiary = AuroraTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AuroraTertiaryContainer,
    onTertiaryContainer = Color(0xFF33207C),
    background = AuroraBg,
    onBackground = AuroraOnSurface,
    surface = AuroraSurface,
    onSurface = AuroraOnSurface,
    surfaceVariant = AuroraSurfaceHigh,
    onSurfaceVariant = AuroraOnSurfaceMuted,
    surfaceContainerLowest = AuroraSurface,
    surfaceContainerLow = AuroraSurfaceLow,
    surfaceContainer = AuroraSurface,
    surfaceContainerHigh = AuroraSurfaceHigh,
    surfaceContainerHighest = AuroraSurfaceHighest,
    outline = AuroraOutline,
    outlineVariant = AuroraOutlineSubtle,
    error = CampusErrorLight,
    onError = Color.White,
)

private fun AppThemeOption.toColorScheme(): ColorScheme = when (this) {
    AppThemeOption.AURORA -> AuroraColorScheme
    AppThemeOption.MIDNIGHT -> MidnightColorScheme
    AppThemeOption.LIGHT -> LightColorScheme
    AppThemeOption.WINTER -> WinterColorScheme
    AppThemeOption.SUNSET -> SunsetColorScheme
    AppThemeOption.MINT -> MintColorScheme
    AppThemeOption.OCEAN -> OceanColorScheme
}

val CampusShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CampusCircleTheme(
    themeOption: AppThemeOption = AppThemeOption.MIDNIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = themeOption.toColorScheme()
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !themeOption.isDark
                    isAppearanceLightNavigationBars = !themeOption.isDark
                }
            }
        }
    }
    CompositionLocalProvider(LocalStoryRingColors provides themeOption.storyRingColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CampusTypography,
            shapes = CampusShapes,
            content = content,
        )
    }
}
