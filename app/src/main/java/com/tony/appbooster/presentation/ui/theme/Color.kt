package com.tony.appbooster.presentation.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Brand colour scheme used in dark theme. */
internal val DarkColors = darkColorScheme(
    primary = Color(0xFFB9C3FF),
    onPrimary = Color(0xFF14226B),
    primaryContainer = Color(0xFF414664),
    onPrimaryContainer = Color(0xFFE0E3FF),
    secondary = Color(0xFFC3C6DD),
    onSecondary = Color(0xFF2C2F42),
    secondaryContainer = Color(0xFF414664),
    onSecondaryContainer = Color(0xFFE0E3FF),
    tertiary = Color(0xFFFFB68E),
    onTertiary = Color(0xFF4A1D00),
    tertiaryContainer = Color(0xFFFFB68E),
    onTertiaryContainer = Color(0xFF4A1D00),
    background = Color(0xFF11131C),
    onBackground = Color(0xFFE4E3EE),
    surface = Color(0xFF11131C),
    onSurface = Color(0xFFE4E3EE),
    surfaceVariant = Color(0xFF2B2D3A),
    onSurfaceVariant = Color(0xFFC5C6D4),
    surfaceContainerLowest = Color(0xFF0C0E16),
    surfaceContainerLow = Color(0xFF191B25),
    surfaceContainer = Color(0xFF1F212C),
    surfaceContainerHigh = Color(0xFF2B2D3A),
    surfaceContainerHighest = Color(0xFF363845),
    outline = Color(0xFFC5C6D4),
    outlineVariant = Color(0xFF3A3D4F)
)

/** Brand colour scheme used in light theme. */
internal val LightColors = lightColorScheme(
    primary = Color(0xFF3D50B5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBE0FF),
    onPrimaryContainer = Color(0xFF111B4F),
    secondary = Color(0xFF595D72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBE0FF),
    onSecondaryContainer = Color(0xFF111B4F),
    tertiary = Color(0xFF8C3716),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCC7),
    onTertiaryContainer = Color(0xFF4A1D00),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1A1B23),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF1A1B23),
    surfaceVariant = Color(0xFFE2E1EE),
    onSurfaceVariant = Color(0xFF454651),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F2FC),
    surfaceContainer = Color(0xFFEEEDF7),
    surfaceContainerHigh = Color(0xFFE2E1EE),
    surfaceContainerHighest = Color(0xFFDCDBE8),
    outline = Color(0xFF454651),
    outlineVariant = Color(0xFFD3D5E8)
)

/** Fixed illustration colours of the rocket scene; they never follow the theme. */
internal object RocketColors {
    val SkyDark = Color(0xFF2D40A8)
    val SkyLight = Color(0xFF24358F)
    val SkyHot = Color(0xFF8C3716)
    val Planet = Color(0xFF5C74E8)
    val Crater = Color(0xFF4259C9)
    val Hull = Color.White
    val HullShade = Color(0xFFDCE1F5)
    val Nose = Color(0xFFF0622D)
    val Fin = Color(0xFFFFB68E)
    val Flame = Color(0xFFFFD27A)
    val WindowRim = Color(0xFFB9C3FF)
    val Window = Color(0xFF14226B)
    val Droid = Color(0xFF5FD080)
}
