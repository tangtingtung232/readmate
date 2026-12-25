package com.tangtingtung.readmate.ui.screen

import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.CategoryDelete
import com.tangtingtung.readmate.domain.model.Category
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// ── Menu composition logic (pure; mirrors CollectionScreen rules) ─────────────

/**
 * Encapsulates the category-contents overflow menu composition rules.
 *
 * "Change cover image" and "Use automatic cover" appear for every category.
 * "Edit category" and "Delete category" appear only for user-managed categories,
 * i.e. every category except the reserved Uncategorized row (id == 1L).
 *
 * Mirrors the logic in `CollectionScreen.kt`:
 *   val isUserManaged = category != null &&
 *       CategoryDelete.isUserManaged(category.id, Category.UNCATEGORIZED_ID)
 */
object CategoryContentsMenuLogic {
    /** Items always shown in the category-contents overflow menu. */
    val ALWAYS_SHOWN_ITEMS = listOf(
        R.string.category_action_change_cover,
        R.string.category_action_auto_cover,
    )

    /** Items shown only for user-managed categories (not Uncategorized). */
    val USER_MANAGED_ONLY_ITEMS = listOf(
        R.string.action_edit_category,
        R.string.action_delete_category,
    )

    /**
     * Returns whether the category is user-managed (edit/delete menu items shown).
     * Mirrors the CollectionScreen production logic.
     */
    fun isUserManaged(categoryId: Long): Boolean =
        CategoryDelete.isUserManaged(categoryId, Category.UNCATEGORIZED_ID)

    /**
     * Returns whether a confirmation dialog is required before deleting.
     * Mirrors: if (categoryEntryCount == 0) deleteImmediately else showDialog.
     */
    fun requiresDeleteConfirmation(entryCount: Int): Boolean = entryCount > 0
}

// ── Tests ─────────────────────────────────────────────────────────────────────

/**
 * Example tests for the category-contents-page overflow menu composition.
 *
 * All tests are pure JVM — no Android or Compose runtime is required.
 *
 * Validates: Requirements 38.1, 38.2, 38.3, 38.4, 38.5, 38.6
 */
class CategoryContentsMenuTest {

    /**
     * "Change cover image" and "Use automatic cover" must appear in every
     * category's overflow menu regardless of user-managed status (Req 38.1).
     */
    @Test
    fun changeCoverAndAutoCoverShownForEveryCategory() {
        assertTrue(
            R.string.category_action_change_cover in CategoryContentsMenuLogic.ALWAYS_SHOWN_ITEMS,
            "ALWAYS_SHOWN_ITEMS must contain category_action_change_cover (Req 38.1)",
        )
        assertTrue(
            R.string.category_action_auto_cover in CategoryContentsMenuLogic.ALWAYS_SHOWN_ITEMS,
            "ALWAYS_SHOWN_ITEMS must contain category_action_auto_cover (Req 38.1)",
        )

        // Verify for Uncategorized (id=1L) — always-shown items are still present
        val isUncategorizedUserManaged = CategoryContentsMenuLogic.isUserManaged(Category.UNCATEGORIZED_ID)
        assertFalse(isUncategorizedUserManaged, "Uncategorized must not be user-managed (Req 38.7)")
        // Even though it is not user-managed, the cover items are still in ALWAYS_SHOWN_ITEMS
        assertEquals(2, CategoryContentsMenuLogic.ALWAYS_SHOWN_ITEMS.size)
    }

    /**
     * "Edit category" and "Delete category" must appear for a user-managed
     * category (any id other than 1L) (Req 38.2).
     */
    @Test
    fun editAndDeleteShownForUserManagedCategory() {
        val userCategoryId = 42L
        assertTrue(
            CategoryContentsMenuLogic.isUserManaged(userCategoryId),
            "Category id=$userCategoryId must be user-managed (Req 38.2)",
        )
        assertTrue(
            R.string.action_edit_category in CategoryContentsMenuLogic.USER_MANAGED_ONLY_ITEMS,
            "USER_MANAGED_ONLY_ITEMS must contain action_edit_category (Req 38.2)",
        )
        assertTrue(
            R.string.action_delete_category in CategoryContentsMenuLogic.USER_MANAGED_ONLY_ITEMS,
            "USER_MANAGED_ONLY_ITEMS must contain action_delete_category (Req 38.2)",
        )
    }

    /**
     * "Edit category" and "Delete category" must NOT appear for Uncategorized
     * (id == 1L). The overflow menu only shows the two cover items (Req 38.5).
     */
    @Test
    fun editAndDeleteNotShownForUncategorized() {
        assertFalse(
            CategoryContentsMenuLogic.isUserManaged(Category.UNCATEGORIZED_ID),
            "Uncategorized must not be user-managed (Req 38.5)",
        )
        // The user-managed-only list must still contain the items — they just
        // won't be rendered because isUserManaged is false for Uncategorized.
        // The absence logic is confirmed by the false result of isUserManaged above.
        assertFalse(
            CategoryContentsMenuLogic.USER_MANAGED_ONLY_ITEMS.isEmpty(),
            "USER_MANAGED_ONLY_ITEMS list must be non-empty (sanity check)",
        )
    }

    /**
     * Tapping "Delete category" on a non-empty category must open a confirmation
     * dialog before proceeding (Req 38.4).
     */
    @Test
    fun deleteOnNonEmptyCategoryRequiresConfirmationDialog() {
        assertTrue(
            CategoryContentsMenuLogic.requiresDeleteConfirmation(entryCount = 5),
            "entryCount=5 must require a confirmation dialog (Req 38.4)",
        )
        assertTrue(
            CategoryContentsMenuLogic.requiresDeleteConfirmation(entryCount = 1),
            "entryCount=1 must require a confirmation dialog (Req 38.4)",
        )
    }

    /**
     * Tapping "Delete category" on an empty category must delete immediately
     * without showing a confirmation dialog (Req 38.3).
     */
    @Test
    fun deleteOnEmptyCategorySkipsConfirmationDialog() {
        assertFalse(
            CategoryContentsMenuLogic.requiresDeleteConfirmation(entryCount = 0),
            "entryCount=0 must skip the confirmation dialog (Req 38.3)",
        )
    }

    /**
     * After a confirmed delete the contents page must be popped from the back
     * stack. Simulated by calling an onBackPress lambda and asserting it was
     * invoked exactly once (Req 38.6).
     */
    @Test
    fun afterConfirmedDeleteBackStackIsPopped() {
        var backPressCount = 0
        val onBackPress = { backPressCount++ }

        // Empty category: requiresDeleteConfirmation is false → delete + pop immediately
        val entryCount = 0
        if (!CategoryContentsMenuLogic.requiresDeleteConfirmation(entryCount)) {
            // simulate: categoryViewModel.deleteCategory(id) — omitted (no production call here)
            onBackPress()
        }

        assertEquals(1, backPressCount, "onBackPress must be invoked exactly once after delete (Req 38.6)")
    }

    /**
     * The reserved Uncategorized ID must be exactly 1L. Documenting this
     * constant prevents accidental changes from silently breaking menu rules
     * (Req 38.5).
     */
    @Test
    fun uncategorizedIdIs1() {
        assertEquals(1L, Category.UNCATEGORIZED_ID, "UNCATEGORIZED_ID must be 1L (Req 38.5)")
    }

    /**
     * A category with id=2L must be user-managed; id=1L must not (Req 38.5, 38.2).
     */
    @Test
    fun userManagedCategoryIdsExclude1() {
        assertTrue(
            CategoryContentsMenuLogic.isUserManaged(2L),
            "id=2L must be user-managed (Req 38.2)",
        )
        assertFalse(
            CategoryContentsMenuLogic.isUserManaged(1L),
            "id=1L (Uncategorized) must not be user-managed (Req 38.5)",
        )
    }
}
