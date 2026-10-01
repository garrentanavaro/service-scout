package com.servicescout.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = AppColors.Primary,
    onPrimary = AppColors.OnPrimary,
    primaryContainer = AppColors.PrimarySoft,
    onPrimaryContainer = AppColors.Primary,
    secondary = AppColors.HeroInk,
    onSecondary = AppColors.OnHeroInk,
    secondaryContainer = AppColors.SurfaceSunken,
    onSecondaryContainer = AppColors.InkPrimary,
    tertiary = AppColors.Accent,
    onTertiary = AppColors.InkPrimary,
    tertiaryContainer = AppColors.AccentSoft,
    onTertiaryContainer = AppColors.AccentInk,
    background = AppColors.Canvas,
    onBackground = AppColors.InkPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.InkPrimary,
    surfaceVariant = AppColors.SurfaceSunken,
    onSurfaceVariant = AppColors.InkSecondary,
    surfaceTint = Color.Transparent, // no M3 tonal elevation tint
    outline = AppColors.SurfaceTrack,
    outlineVariant = AppColors.Hairline,
    error = AppColors.Ember[0],
    onError = AppColors.OnPrimary,
    errorContainer = AppColors.Ember[3],
    onErrorContainer = AppColors.Ember[0],
    scrim = AppColors.InkPrimary,
)

/** Light mode only (see CLAUDE_CODE_UI_HANDOFF.md §0). Edge-to-edge is enabled in MainActivity. */
@Composable
fun ServiceScoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        shapes = AppMaterialShapes,
        content = content,
    )
}
