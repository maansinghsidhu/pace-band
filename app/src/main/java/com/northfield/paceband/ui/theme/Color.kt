package com.northfield.paceband.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

object PaceBandPalette {
    val LightSurface = Color(0xFFF7F5F0)
    val LightSurfaceLow = Color(0xFFF0EDE5)
    val LightSurfaceContainer = Color(0xFFE8E4DA)
    val LightSurfaceHigh = Color(0xFFDFDBD0)
    val LightOnSurface = Color(0xFF11161C)
    val LightOnSurfaceVariant = Color(0xFF444E59)
    val LightOutline = Color(0xFF6B7480)
    val LightOutlineVariant = Color(0xFFC9C4B8)

    val LightPrimary = Color(0xFFB84400) // >= 5.3:1 on #FFFFFF and #F7F5F0
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightPrimaryContainer = Color(0xFFFFE2D1)
    val LightOnPrimaryContainer = Color(0xFF3B1300)

    val LightSecondary = Color(0xFF1B4965) // >= 9.8:1 on #FFFFFF
    val LightOnSecondary = Color(0xFFFFFFFF)
    val LightSecondaryContainer = Color(0xFFD6E7F2)
    val LightOnSecondaryContainer = Color(0xFF0C2536)

    val LightTertiary = Color(0xFF14532D) // >= 9.1:1 on #FFFFFF
    val LightOnTertiary = Color(0xFFFFFFFF)
    val LightTertiaryContainer = Color(0xFFD3F0DC)
    val LightOnTertiaryContainer = Color(0xFF082B16)

    val DarkSurface = Color(0xFF0E1217)
    val DarkSurfaceLow = Color(0xFF151B22)
    val DarkSurfaceContainer = Color(0xFF1C232C)
    val DarkSurfaceHigh = Color(0xFF242D38)
    val DarkOnSurface = Color(0xFFF1F3F5)
    val DarkOnSurfaceVariant = Color(0xFFA8B2BD)
    val DarkOutline = Color(0xFF83909E)
    val DarkOutlineVariant = Color(0xFF2E3845)

    val DarkPrimary = Color(0xFFFF8133) // >= 7.2:1 on #0E1217
    val DarkOnPrimary = Color(0xFF0E1217)
    val DarkPrimaryContainer = Color(0xFF5C2200)
    val DarkOnPrimaryContainer = Color(0xFFFFE2D1)

    val DarkSecondary = Color(0xFF7FB3D5) // >= 8.4:1 on #0E1217
    val DarkOnSecondary = Color(0xFF0E1217)
    val DarkSecondaryContainer = Color(0xFF133449)
    val DarkOnSecondaryContainer = Color(0xFFD6E7F2)

    val DarkTertiary = Color(0xFF52B788) // >= 8.1:1 on #0E1217
    val DarkOnTertiary = Color(0xFF0E1217)
    val DarkTertiaryContainer = Color(0xFF123C27)
    val DarkOnTertiaryContainer = Color(0xFFD3F0DC)

    val BrandRibbonOrange = Color(0xFFE85D04)
    val BrandSlate = Color(0xFF1B4965)
    val LightError = Color(0xFFB3261E)
    val DarkError = Color(0xFFFF897D)
}

val PaceBandLightColorScheme = lightColorScheme(
    primary = PaceBandPalette.LightPrimary,
    onPrimary = PaceBandPalette.LightOnPrimary,
    primaryContainer = PaceBandPalette.LightPrimaryContainer,
    onPrimaryContainer = PaceBandPalette.LightOnPrimaryContainer,
    secondary = PaceBandPalette.LightSecondary,
    onSecondary = PaceBandPalette.LightOnSecondary,
    secondaryContainer = PaceBandPalette.LightSecondaryContainer,
    onSecondaryContainer = PaceBandPalette.LightOnSecondaryContainer,
    tertiary = PaceBandPalette.LightTertiary,
    onTertiary = PaceBandPalette.LightOnTertiary,
    tertiaryContainer = PaceBandPalette.LightTertiaryContainer,
    onTertiaryContainer = PaceBandPalette.LightOnTertiaryContainer,
    background = PaceBandPalette.LightSurface,
    onBackground = PaceBandPalette.LightOnSurface,
    surface = PaceBandPalette.LightSurface,
    onSurface = PaceBandPalette.LightOnSurface,
    surfaceVariant = PaceBandPalette.LightSurfaceContainer,
    onSurfaceVariant = PaceBandPalette.LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaceBandPalette.LightSurfaceLow,
    surfaceContainer = PaceBandPalette.LightSurfaceContainer,
    surfaceContainerHigh = PaceBandPalette.LightSurfaceHigh,
    outline = PaceBandPalette.LightOutline,
    outlineVariant = PaceBandPalette.LightOutlineVariant,
    error = PaceBandPalette.LightError,
    onError = Color.White,
)

val PaceBandDarkColorScheme = darkColorScheme(
    primary = PaceBandPalette.DarkPrimary,
    onPrimary = PaceBandPalette.DarkOnPrimary,
    primaryContainer = PaceBandPalette.DarkPrimaryContainer,
    onPrimaryContainer = PaceBandPalette.DarkOnPrimaryContainer,
    secondary = PaceBandPalette.DarkSecondary,
    onSecondary = PaceBandPalette.DarkOnSecondary,
    secondaryContainer = PaceBandPalette.DarkSecondaryContainer,
    onSecondaryContainer = PaceBandPalette.DarkOnSecondaryContainer,
    tertiary = PaceBandPalette.DarkTertiary,
    onTertiary = PaceBandPalette.DarkOnTertiary,
    tertiaryContainer = PaceBandPalette.DarkTertiaryContainer,
    onTertiaryContainer = PaceBandPalette.DarkOnTertiaryContainer,
    background = PaceBandPalette.DarkSurface,
    onBackground = PaceBandPalette.DarkOnSurface,
    surface = PaceBandPalette.DarkSurface,
    onSurface = PaceBandPalette.DarkOnSurface,
    surfaceVariant = PaceBandPalette.DarkSurfaceContainer,
    onSurfaceVariant = PaceBandPalette.DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF090C10),
    surfaceContainerLow = PaceBandPalette.DarkSurfaceLow,
    surfaceContainer = PaceBandPalette.DarkSurfaceContainer,
    surfaceContainerHigh = PaceBandPalette.DarkSurfaceHigh,
    outline = PaceBandPalette.DarkOutline,
    outlineVariant = PaceBandPalette.DarkOutlineVariant,
    error = PaceBandPalette.DarkError,
    onError = PaceBandPalette.DarkSurface,
)
