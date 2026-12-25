package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import net.jqwik.api.Example
import org.junit.jupiter.api.Assertions.assertEquals

/**
 * Example tests for [CoverSelector.categoryCover], the cover shown on a Category card.
 *
 * Validates: Requirements 9.1, 9.2, 9.3, 9.4
 */
class CategoryCoverTest {

    private fun entry(id: Long, thumbnail: String?) = FileEntry(
        id = id, title = "Entry $id", originalFileName = "f$id.pdf",
        uri = "content://test/$id", mimeType = "application/pdf", fileType = FileType.PDF,
        categoryId = 1L, dateAdded = id, thumbnailPath = thumbnail,
    )

    /** R9.2: an empty category gets the temporary colored File-type Icon. */
    @Example
    fun emptyCategoryUsesTemporaryIcon() {
        assertEquals(CardImage.Backup(null), CoverSelector.categoryCover(null, emptyList()))
    }

    /** R9.2: entries exist but none has an Original Thumbnail. */
    @Example
    fun noThumbnailsUsesTemporaryIcon() {
        val entries = listOf(entry(1, null), entry(2, null))
        assertEquals(CardImage.Backup(null), CoverSelector.categoryCover(null, entries))
    }

    /** R9.1: the first thumbnail-bearing entry becomes the Automatic Cover. */
    @Example
    fun automaticCoverUsesFirstThumbnail() {
        val entries = listOf(entry(1, null), entry(2, "/t/2.jpg"), entry(3, "/t/3.jpg"))
        assertEquals(CardImage.Original("/t/2.jpg"), CoverSelector.categoryCover(null, entries))
    }

    /** R9.3: a Custom Cover overrides the Automatic Cover and the temporary icon. */
    @Example
    fun customCoverWins() {
        val custom = "/files/covers/1.jpg"
        assertEquals(CardImage.Custom(custom), CoverSelector.categoryCover(custom, listOf(entry(1, "/t/1.jpg"))))
        assertEquals(CardImage.Custom(custom), CoverSelector.categoryCover(custom, emptyList()))
    }

    /** R9.4: clearing the custom path reverts to the Automatic Cover. */
    @Example
    fun resetRevertsToAutomaticCover() {
        val entries = listOf(entry(1, "/t/1.jpg"))
        assertEquals(CardImage.Original("/t/1.jpg"), CoverSelector.categoryCover(null, entries))
    }
}
