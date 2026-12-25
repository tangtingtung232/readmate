package com.tangtingtung.readmate.ui.component

import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.model.Category
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Example tests verifying the [CategoryChipStyle] constants and [CategoryChipStyle.shouldShowChip]
 * visibility logic.
 *
 * These are plain JVM tests with no Android framework dependency — every constant assertion
 * reads directly from the production source values, so a constant change fails immediately.
 *
 * **Validates: Requirements 36.3, 36.4, 36.5, 36.7, 37.2**
 */
class CategoryChipTest {

    // ── Helpers ───────────────────────────────────────────────────────────────

    private val uncategorizedId = 1L   // mirrors AppDatabase.UNCATEGORIZED_ID

    /** Minimal user-created category for visibility tests. */
    private fun userCategory(id: Long = 10L, name: String = "Novel"): Category = Category(
        id         = id,
        name       = name,
        colorSwatch = 0,
        iconKey    = CategoryIconKeys.NOVEL,
    )

    /** The reserved Uncategorized category row. */
    private fun uncategorizedCategory(): Category = Category(
        id          = uncategorizedId,
        name        = "Uncategorized",
        colorSwatch = 0,
        iconKey     = CategoryIconKeys.UNCATEGORIZED,
    )

    // ── Icon size constant (Requirement 36.2) ─────────────────────────────────

    /**
     * The icon inside each chip must be exactly 20dp (Req 36.2 — "approximately 20dp").
     */
    @Test
    fun `ICON_SIZE_DP is exactly 20`() {
        assertEquals(
            20,
            CategoryChipStyle.ICON_SIZE_DP,
            "ICON_SIZE_DP must be 20 dp (Req 36.2)",
        )
    }

    // ── Touch target height (Requirement 36.4) ────────────────────────────────

    /**
     * The minimum touch target height constant must be at least 48dp (Req 36.4).
     */
    @Test
    fun `MIN_TOUCH_HEIGHT_DP is at least 48`() {
        assertTrue(
            CategoryChipStyle.MIN_TOUCH_HEIGHT_DP >= 48,
            "MIN_TOUCH_HEIGHT_DP (${CategoryChipStyle.MIN_TOUCH_HEIGHT_DP}) must be >= 48 dp (Req 36.4)",
        )
    }

    // ── Label maxLines constant (Requirement 36.3) ────────────────────────────

    /**
     * The chip label must be constrained to exactly 1 line (Req 36.3).
     */
    @Test
    fun `LABEL_MAX_LINES is 1`() {
        assertEquals(
            1,
            CategoryChipStyle.LABEL_MAX_LINES,
            "LABEL_MAX_LINES must be 1 (Req 36.3)",
        )
    }

    // ── widthIn max constraint (Requirement 36.3) ─────────────────────────────

    /**
     * The maximum label width cap must be at most 200dp so no chip stretches the row
     * unreasonably (Req 36.3 — "constrain each chip to a sensible maximum width").
     */
    @Test
    fun `MAX_LABEL_WIDTH_DP is at most 200`() {
        assertTrue(
            CategoryChipStyle.MAX_LABEL_WIDTH_DP <= 200,
            "MAX_LABEL_WIDTH_DP (${CategoryChipStyle.MAX_LABEL_WIDTH_DP}) must be at most 200 dp (Req 36.3)",
        )
    }

    /**
     * The max label width must also be a positive value (sanity bound).
     */
    @Test
    fun `MAX_LABEL_WIDTH_DP is positive`() {
        assertTrue(
            CategoryChipStyle.MAX_LABEL_WIDTH_DP > 0,
            "MAX_LABEL_WIDTH_DP must be > 0 (Req 36.3)",
        )
    }

    // ── Uncategorized chip visibility (Requirement 36.7) ─────────────────────

    /**
     * Uncategorized chip is hidden when its file count is 0 (Req 36.7).
     */
    @Test
    fun `Uncategorized chip is hidden when count is 0`() {
        val shown = CategoryChipStyle.shouldShowChip(
            category       = uncategorizedCategory(),
            fileCount      = 0,
            uncategorizedId = uncategorizedId,
        )
        assertFalse(
            shown,
            "Uncategorized chip must be hidden when fileCount == 0 (Req 36.7)",
        )
    }

    /**
     * Uncategorized chip is shown when its file count is exactly 1 (Req 36.7).
     */
    @Test
    fun `Uncategorized chip is shown when count is 1`() {
        val shown = CategoryChipStyle.shouldShowChip(
            category       = uncategorizedCategory(),
            fileCount      = 1,
            uncategorizedId = uncategorizedId,
        )
        assertTrue(
            shown,
            "Uncategorized chip must be shown when fileCount == 1 (Req 36.7)",
        )
    }

    /**
     * Uncategorized chip is shown when its file count is greater than 1 (Req 36.7).
     */
    @Test
    fun `Uncategorized chip is shown when count is greater than 1`() {
        val shown = CategoryChipStyle.shouldShowChip(
            category       = uncategorizedCategory(),
            fileCount      = 5,
            uncategorizedId = uncategorizedId,
        )
        assertTrue(
            shown,
            "Uncategorized chip must be shown when fileCount > 0 (Req 36.7)",
        )
    }

    // ── User-created category chip visibility (Requirement 36.1) ─────────────

    /**
     * A user-created category chip is shown even when its file count is 0 (Req 36.1).
     */
    @Test
    fun `User category chip is shown when count is 0`() {
        val shown = CategoryChipStyle.shouldShowChip(
            category       = userCategory(),
            fileCount      = 0,
            uncategorizedId = uncategorizedId,
        )
        assertTrue(
            shown,
            "User-created category chip must be shown even when fileCount == 0 (Req 36.1)",
        )
    }

    /**
     * A user-created category chip is shown when its file count is positive (Req 36.1).
     */
    @Test
    fun `User category chip is shown when count is positive`() {
        val shown = CategoryChipStyle.shouldShowChip(
            category       = userCategory(),
            fileCount      = 3,
            uncategorizedId = uncategorizedId,
        )
        assertTrue(
            shown,
            "User-created category chip must be shown when fileCount > 0 (Req 36.1)",
        )
    }

    /**
     * Multiple user-created categories with file count 0 are all visible (Req 36.1).
     * Simulates a chip list that would appear in [HomeScreen] before any files are added.
     */
    @Test
    fun `Multiple user categories with count 0 are all shown`() {
        val categories = listOf(
            userCategory(id = 10L, name = "Novel"),
            userCategory(id = 11L, name = "Teknologi"),
            userCategory(id = 12L, name = "Sains"),
        )
        val shownList = categories.map { cat ->
            CategoryChipStyle.shouldShowChip(cat, fileCount = 0, uncategorizedId = uncategorizedId)
        }
        assertTrue(
            shownList.all { it },
            "All user-created category chips must be shown even at count=0 (Req 36.1)",
        )
    }

    // ── Boundary: Uncategorized transitions at count 1 ───────────────────────

    /**
     * The boundary at count 1 is sharp: 0 → hidden, 1 → shown (Req 36.7).
     */
    @Test
    fun `Uncategorized chip visibility changes exactly at count 1`() {
        val hiddenAt0 = CategoryChipStyle.shouldShowChip(
            category       = uncategorizedCategory(),
            fileCount      = 0,
            uncategorizedId = uncategorizedId,
        )
        val shownAt1 = CategoryChipStyle.shouldShowChip(
            category       = uncategorizedCategory(),
            fileCount      = 1,
            uncategorizedId = uncategorizedId,
        )

        assertFalse(hiddenAt0, "Uncategorized must be hidden at count=0 (Req 36.7)")
        assertTrue(shownAt1,  "Uncategorized must be shown at count=1 (Req 36.7)")
    }
}
