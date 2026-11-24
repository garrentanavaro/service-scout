package com.servicescout.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Material roles for the few M3 widgets we use (pickers, sheets, text fields). */
private fun colorSchemeFor(p: AppPalette): ColorScheme =
    (if (p.isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = p.primary,
        onPrimary = p.onPrimary,
        primaryContainer = p.primarySoft,
        onPrimaryContainer = p.primary,
        secondary = p.heroInk,
        onSecondary = p.onHeroInk,
        secondaryContainer = p.surfaceSunken,
        onSecondaryContainer = p.inkPrimary,
        tertiary = p.accent,
        onTertiary = p.inkPrimary,
        tertiaryContainer = p.accentSoft,
        onTertiaryContainer = p.accentInk,
        background = p.canvas,
        onBackground = p.inkPrimary,
        surface = p.surface,
        onSurface = p.inkPrimary,
        surfaceVariant = p.surfaceSunken,
        onSurfaceVariant = p.inkSecondary,
        surfaceTint = Color.Transparent, // no M3 tonal elevation tint
        outline = p.surfaceTrack,
        outlineVariant = p.hairline,
        error = p.ember[0],
        onError = p.onPrimary,
        errorContainer = p.ember[3],
        onErrorContainer = p.ember[0],
        scrim = p.scrim,
    )

/**
 * Every text in the app is drawn at this share of its size. The Figma sizes read too large on real
 * phones (lines wrapping or cut off), so all text is scaled down from one place. The phone's own
 * font-size setting still applies on top.
 */
const val APP_TEXT_SCALE = 0.88f

/**
 * [darkTheme] picks the dark palette (Profile → Appearance: Light, Dark or System default).
 * Previews stay light. Edge-to-edge and system bar icons are set in MainActivity.
 */
@Composable
fun ServiceScoutTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    // Set before any screen reads a token, so the whole tree draws with one palette
    if (AppColors.palette !== palette) AppColors.palette = palette
    val colorScheme = remember(palette) { colorSchemeFor(palette) }
    val density = LocalDensity.current
    val scaled = remember(density) { Density(density.density, density.fontScale * APP_TEXT_SCALE) }
    CompositionLocalProvider(LocalDensity provides scaled) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppMaterialShapes,
            content = content,
        )
    }
}
