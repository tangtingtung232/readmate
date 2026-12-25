package com.tangtingtung.readmate

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import com.tangtingtung.readmate.ui.theme.ACCENT_BOOK_ALPHA
import com.tangtingtung.readmate.ui.theme.CardCornerRadius
import com.tangtingtung.readmate.ui.theme.ReadMateTextStyles
import com.tangtingtung.readmate.ui.theme.SPINE_ALPHA_DARK
import com.tangtingtung.readmate.ui.theme.SPINE_ALPHA_LIGHT
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Example tests that assert the design-token constants introduced in the
 * v1.1 fix package are set to their specified values.
 *
 * All assertions read directly from the production source constants so the
 * test fails immediately if a constant is changed accidentally.
 *
 * **Validates: Requirements 23.4, 23.6, 26.4, 26.5, 27.1**
 */
class DesignTokenTest {

    // ── Shape tokens (Requirement 27.1) ──────────────────────────────────────

    @Test
    fun `CardCornerRadius is 12dp`() {
        assertEquals(
            12f,
            CardCornerRadius.value,
            "CardCornerRadius must be 12.dp (Req 27.1)",
        )
    }

    // ── Typography tokens (Requirements 26.4, 26.5) ──────────────────────────

    @Test
    fun `FileCardTitle fontSize is 14sp`() {
        assertEquals(
            14f,
            ReadMateTextStyles.FileCardTitle.fontSize.value,
            "FileCardTitle.fontSize must be 14.sp (Req 26.4)",
        )
    }

    @Test
    fun `FileCardTitle fontWeight is Medium`() {
        assertEquals(
            FontWeight.Medium,
            ReadMateTextStyles.FileCardTitle.fontWeight,
            "FileCardTitle.fontWeight must be FontWeight.Medium (Req 26.4)",
        )
    }

    @Test
    fun `FileCardTitle hyphens is None`() {
        assertEquals(
            Hyphens.None,
            ReadMateTextStyles.FileCardTitle.hyphens,
            "FileCardTitle.hyphens must be Hyphens.None (Req 26.5)",
        )
    }

    // ── Silhouette alpha tokens (Requirements 23.4, 23.6) ────────────────────

    @Test
    fun `SPINE_ALPHA_LIGHT is at most 0_20`() {
        assertTrue(
            SPINE_ALPHA_LIGHT <= 0.20f,
            "SPINE_ALPHA_LIGHT ($SPINE_ALPHA_LIGHT) must be ≤ 0.20 (Req 23.4)",
        )
    }

    @Test
    fun `SPINE_ALPHA_DARK is at most 0_20`() {
        assertTrue(
            SPINE_ALPHA_DARK <= 0.20f,
            "SPINE_ALPHA_DARK ($SPINE_ALPHA_DARK) must be ≤ 0.20 (Req 23.4)",
        )
    }

    @Test
    fun `SPINE_ALPHA_DARK is no higher than SPINE_ALPHA_LIGHT`() {
        assertTrue(
            SPINE_ALPHA_DARK <= SPINE_ALPHA_LIGHT,
            "SPINE_ALPHA_DARK ($SPINE_ALPHA_DARK) must be ≤ SPINE_ALPHA_LIGHT ($SPINE_ALPHA_LIGHT) (Req 23.6)",
        )
    }

    // ── Accent book alpha sanity (Requirement 23.5 — accent book stays opaque) ─

    @Test
    fun `ACCENT_BOOK_ALPHA is 0_85`() {
        assertEquals(
            0.85f,
            ACCENT_BOOK_ALPHA,
            "ACCENT_BOOK_ALPHA must be 0.85 (Req 23.5)",
        )
    }
}
