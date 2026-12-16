package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = BrandCyanLight,
    onPrimary = BrandObsidian,
    primaryContainer = Color(0xFF0A3A4A),
    onPrimaryContainer = Color(0xFFB6F0FF),
    secondary = BrandSilver,
    onSecondary = BrandObsidian,
    secondaryContainer = BrandSurfaceElevatedDark,
    onSecondaryContainer = BrandSilver,
    tertiary = StatusReadyGreen,
    onTertiary = BrandObsidian,
    background = BrandObsidian,
    onBackground = Color(0xFFF1F5F9),
    surface = BrandSurfaceDark,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = BrandSurfaceElevatedDark,
    onSurfaceVariant = BrandMutedTextDark,
    outline = Color(0xFF2D3A4F),
    error = StatusRentedRose,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = BrandCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F4FA),
    onPrimaryContainer = Color(0xFF003642),
    secondary = Color(0xFF1E293B),
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightOnSurface,
    tertiary = StatusReadyGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = StatusRentedRose,
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SewaIphoneEasyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
