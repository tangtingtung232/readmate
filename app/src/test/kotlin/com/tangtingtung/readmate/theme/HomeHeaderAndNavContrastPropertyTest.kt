package com.tangtingtung.readmate.theme

import com.tangtingtung.readmate.ui.theme.BottomBarLabelColors
import com.tangtingtung.readmate.ui.theme.DarkBackground
import com.tangtingtung.readmate.ui.theme.HeaderColors
import com.tangtingtung.readmate.ui.theme.LightBackground
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertTrue
import kotlin.math.roundToInt

/**
 * Property test: Home Header and bottom-bar labels meet WCAG AA (Design Property 29)
 *
 * **Validates: Requirements 23.10, 28.7**
 *
 * For every defined text-on-background pair in both themes:
 *   - Home Header: wordmark/numbers and label text against the header background
 *   - Bottom bar: selected (`onSurface`) and unselected (`onSurfaceVariant`)
 *     label colors against the bottom-bar surface (light background / dark background)
 *
 * Each pair must achieve a contrast ratio ≥ 4.5:1 (WCAG AA for normal text).
 *
 * Uses an integer-indexed arbitrary so jqwik runs in RANDOMIZED mode and
 * completes the full 100 iterations, following the same pattern as
 * [PaletteContrastPropertyTest] and [CategoryTintContrastPropertyTest].
 */
class HomeHeaderAndNavContrastPropertyTest {

    /**
     * A single text-on-background pair with a human-readable label for
     * failure messages.
     */
    data class ContrastPair(
        val textRgb: Int,
        val bgRgb: Int,
        val label: String,
    )

    /**
     * All 8 defined pairs (4 Home Header + 4 bottom-bar), one per
     * theme × text-role combination.
     *
     * Home Header (Req 23.1, 23.2, 23.7, 23.10):
     *   Light — text #FFFFFF on #0F1B3D, label #C7D3EE on #0F1B3D
     *   Dark  — text #EAF0FF on #0B1226, label #B0C4DE on #0B1226
     *
     * Bottom bar (Req 28.4–28.7): the frosted-glass bar composites over the
     * screen background; the worst-case contrast surface is the plain theme
     * background — light #F7F9FC, dark #0B1226.
     *   Light — selected #14213D on #F7F9FC, unselected #4A5568 on #F7F9FC
     *   Dark  — selected #EAF0FF on #0B1226, unselected #B0C4DE on #0B1226
     */
    private val pairs: List<ContrastPair> = buildList {
        for (isDark in listOf(false, true)) {
            val theme = if (isDark) "dark" else "light"

            // ── Home Header ───────────────────────────────────────────────
            val headerBg = colorToRgbInt(HeaderColors.background(isDark))
            val headerText = colorToRgbInt(HeaderColors.text(isDark))
            val headerLabel = colorToRgbInt(HeaderColors.label(isDark))

            add(ContrastPair(headerText, headerBg, "HomeHeader $theme: wordmark/numbers text on header bg"))
            add(ContrastPair(headerLabel, headerBg, "HomeHeader $theme: label text on header bg"))

            // ── Bottom bar ────────────────────────────────────────────────
            // Bottom-bar surface = screen background (worst case for frosted glass).
            val navBg = colorToRgbInt(if (isDark) DarkBackground else LightBackground)
            val selectedLabel = colorToRgbInt(BottomBarLabelColors.selected(isDark))
            val unselectedLabel = colorToRgbInt(BottomBarLabelColors.unselected(isDark))

            add(ContrastPair(selectedLabel, navBg, "BottomBar $theme: selected label on bar surface"))
            add(ContrastPair(unselectedLabel, navBg, "BottomBar $theme: unselected label on bar surface"))
        }
    }.distinct()

    // ── WCAG helpers ─────────────────────────────────────────────────────────

    private fun colorToRgbInt(color: androidx.compose.ui.graphics.Color): Int =
        ((color.red * 255).roundToInt() shl 16) or
            ((color.green * 255).roundToInt() shl 8) or
            (color.blue * 255).roundToInt()

    private fun relativeLuminance(rgb: Int): Double {
        fun linearize(byte: Int): Double {
            val c = byte / 255.0
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        val r = linearize((rgb shr 16) and 0xFF)
        val g = linearize((rgb shr 8) and 0xFF)
        val b = linearize(rgb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(c1: Int, c2: Int): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    // ── Arbitrary provider ────────────────────────────────────────────────────

    @Provide
    fun contrastPairsArbitrary(): Arbitrary<ContrastPair> =
        Arbitraries.integers().between(0, pairs.lastIndex)
            .map { pairs[it] }

    // ── Property ──────────────────────────────────────────────────────────────

    /**
     * Property 29 — every Home Header and bottom-bar label pair meets WCAG AA.
     *
     * **Validates: Requirements 23.10, 28.7**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun homeHeaderAndNavLabelsMeetWcagAA(@ForAll("contrastPairsArbitrary") pair: ContrastPair) {
        val ratio = contrastRatio(pair.textRgb, pair.bgRgb)
        assertTrue(
            ratio >= 4.5,
            "WCAG AA failed [%s]: text=#%06X on bg=#%06X → ratio=%.2f (need ≥ 4.5)".format(
                pair.label, pair.textRgb, pair.bgRgb, ratio
            )
        )
    }
}
