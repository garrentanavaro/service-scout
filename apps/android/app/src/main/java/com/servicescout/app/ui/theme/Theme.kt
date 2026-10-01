package com.servicescout.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SsLightColorScheme = lightColorScheme(
    primary = SsColors.Primary,
    onPrimary = SsColors.OnPrimary,
    primaryContainer = SsColors.PrimarySoft,
    onPrimaryContainer = SsColors.Primary,
    secondary = SsColors.HeroInk,
    onSecondary = SsColors.OnHeroInk,
    secondaryContainer = SsColors.SurfaceSunken,
    onSecondaryContainer = SsColors.InkPrimary,
    tertiary = SsColors.Accent,
    onTertiary = SsColors.InkPrimary,
    tertiaryContainer = SsColors.AccentSoft,
    onTertiaryContainer = SsColors.AccentInk,
    background = SsColors.Canvas,
    onBackground = SsColors.InkPrimary,
    surface = SsColors.Surface,
    onSurface = SsColors.InkPrimary,
    surfaceVariant = SsColors.SurfaceSunken,
    onSurfaceVariant = SsColors.InkSecondary,
    surfaceTint = Color.Transparent, // no M3 tonal elevation tint
    outline = SsColors.SurfaceTrack,
    outlineVariant = SsColors.Hairline,
    error = SsColors.Ember[0],
    onError = SsColors.OnPrimary,
    errorContainer = SsColors.Ember[3],
    onErrorContainer = SsColors.Ember[0],
    scrim = SsColors.InkPrimary,
)

/** Light mode only (see CLAUDE_CODE_UI_HANDOFF.md §0). Edge-to-edge is enabled in MainActivity. */
@Composable
fun ServiceScoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SsLightColorScheme,
        typography = Typography,
        shapes = SsMaterialShapes,
        content = content,
    )
}
