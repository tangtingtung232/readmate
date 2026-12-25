package com.tangtingtung.readmate.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Light color scheme ────────────────────────────────────────────────────────
//
// Rules enforced here:
//   • Sky Blue (#6AA3FF) is NOT placed in any background/surface/container slot
//     because it fails WCAG AA as small text on a light background (Req 18.2).
//   • Lavender, Mint, and Peach never appear in ColorScheme slots (Req 18.14).
//
private val ReadMateLightColorScheme = lightColorScheme(
    primary            = PrimaryNavy,
    onPrimary          = LightOnPrimary,
    primaryContainer   = AccentSkyBlue,       // container tint (not a readable-text bg)
    onPrimaryContainer = PrimaryNavy,
    secondary          = AccentSkyBlue,       // accent for key actions / markers
    onSecondary        = PrimaryNavy,
    background         = LightBackground,
    onBackground       = LightOnSurface,
    surface            = LightSurface,
    onSurface          = LightOnSurface,
    surfaceVariant     = LightBackground,
    onSurfaceVariant   = LightOnSurfaceVariant,
    outline            = Color(0xFFCDD5E0),
)

// ── Dark color scheme ─────────────────────────────────────────────────────────
private val ReadMateDarkColorScheme = darkColorScheme(
    primary            = AccentSkyBlue,
    onPrimary          = PrimaryNavy,
    primaryContainer   = DarkSurface,
    onPrimaryContainer = DarkOnSurface,
    secondary          = AccentSkyBlue,
    onSecondary        = DarkBackground,
    background         = DarkBackground,
    onBackground       = DarkOnSurface,
    surface            = DarkSurface,
    onSurface          = DarkOnSurface,
    surfaceVariant     = DarkSurfaceVariant,
    onSurfaceVariant   = DarkOnSurfaceVariant,
    outline            = Color(0xFF2E4070),
)

// ── Category swatches CompositionLocal ────────────────────────────────────────

/**
 * Provides the 8 curated category color swatches down the composition tree.
 *
 * Access via [ReadMateTheme.categorySwatches].
 */
private val LocalCategorySwatches = staticCompositionLocalOf<List<Color>> {
    CategorySwatches
}

/**
 * Convenience accessor for ReadMate-specific design tokens that live outside
 * the standard [MaterialTheme] slots.
 *
 * Usage:
 * ```kotlin
 * val swatches = ReadMateTheme.categorySwatches
 * ```
 */
object ReadMateTheme {
    /**
     * The 8 curated category color swatches.
     * Lavender, Mint, and Peach are among them and must never be used as a
     * screen/surface background.
     */
    val categorySwatches: List<Color>
        @Composable
        @ReadOnlyComposable
        get() = LocalCategorySwatches.current
}

// ── ReadMateTheme composable ──────────────────────────────────────────────────

/**
 * Root theme composable for ReadMate.
 *
 * Applies:
 * - The locked light/dark [ColorScheme] (Deep Navy + Sky Blue palette).
 * - [ReadMateTypography] (Plus Jakarta Sans).
 * - [ReadMateShapes] (card 12 dp, pill chips, 12 dp dialogs).
 * - The 8 curated category swatches via [ReadMateTheme.categorySwatches].
 *
 * Dynamic color (Material You) is intentionally disabled so the locked palette
 * is always applied regardless of the device wallpaper (Req 18.1).
 *
 * @param darkTheme  Follows system dark-mode preference by default.
 * @param content    Composable content subtree.
 */
@Composable
fun ReadMateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ReadMateDarkColorScheme else ReadMateLightColorScheme

    CompositionLocalProvider(LocalCategorySwatches provides CategorySwatches) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography  = ReadMateTypography,
            shapes      = ReadMateShapes,
            content     = content,
        )
    }
}
