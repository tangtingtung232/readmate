package com.tangtingtung.readmate.ui.menu

import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import net.jqwik.api.Example
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Unit tests for the per-file menu composition rules.
 *
 * Validates: Requirements 3.1, 4.2, 15.5, 16.4
 */
class FileMenuTest {

    private fun entry(broken: Boolean = false, favorite: Boolean = false, pinned: Boolean = false) =
        FileEntry(
            id = 1L,
            title = "Doc",
            originalFileName = "Doc.pdf",
            uri = "content://doc/1",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            categoryId = 1L,
            dateAdded = 0L,
            isFavorite = favorite,
            isPinned = pinned,
            broken = broken,
        )

    @Example
    fun healthyEntryHasEveryActionExceptRelink() {
        val items = FileMenu.items(entry(broken = false), includeViewDetail = true)
        assertEquals(FileMenuAction.entries.toSet() - FileMenuAction.RELINK, items.toSet())
        assertEquals(items.size, items.toSet().size)
    }

    @Example
    fun brokenEntryOffersRelink() {
        val items = FileMenu.items(entry(broken = true), includeViewDetail = true)
        assertEquals(FileMenuAction.entries.toSet(), items.toSet())
        assertEquals(FileMenuAction.REMOVE, items.last())
    }

    @Example
    fun detailScreenMenuOmitsViewDetail() {
        val items = FileMenu.items(entry(), includeViewDetail = false)
        assertFalse(FileMenuAction.VIEW_DETAIL in items)
        assertTrue(FileMenuAction.OPEN_WITH in items)
    }

    @Example
    fun favoriteAndPinLabelsFollowTheirOwnFlag() {
        val favOnly = entry(favorite = true, pinned = false)
        assertEquals(R.string.action_unfavorite, menuLabelRes(FileMenuAction.TOGGLE_FAVORITE, favOnly))
        assertEquals(R.string.action_pin, menuLabelRes(FileMenuAction.TOGGLE_PIN, favOnly))
        val pinOnly = entry(favorite = false, pinned = true)
        assertEquals(R.string.action_favorite, menuLabelRes(FileMenuAction.TOGGLE_FAVORITE, pinOnly))
        assertEquals(R.string.action_unpin, menuLabelRes(FileMenuAction.TOGGLE_PIN, pinOnly))
    }

    @Example
    fun blankTitleIsRejectedAndValidTitleTrimmed() {
        assertNull(FileMenu.acceptedTitle(""))
        assertNull(FileMenu.acceptedTitle("   "))
        assertEquals("My book", FileMenu.acceptedTitle("  My book "))
    }
}
