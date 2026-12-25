package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.FileEntry

/**
 * Selects the automatic cover image for a Category.
 *
 * The automatic cover is derived from the first File Entry in the category's
 * ordered entry list that has a generated Original Thumbnail. If no entry has
 * a thumbnail, the result is null and the UI falls back to the category's
 * colored File-type Icon.
 *
 * Requirements: 9.1, 9.4
 */
object CoverSelector {

    /**
     * Returns the [FileEntry.thumbnailPath] of the first entry in [entriesInOrder]
     * that has a non-null thumbnail, or null when no entry has one.
     *
     * @param entriesInOrder Entries belonging to the category in display order.
     * @return The internal thumbnail path of the first thumbnailed entry, or null.
     */
    fun automaticCover(entriesInOrder: List<FileEntry>): String? {
        return entriesInOrder.firstOrNull { it.thumbnailPath != null }?.thumbnailPath
    }

    /**
     * Resolves the cover shown on a Category card.
     *
     * 1. A non-null [customCoverPath] wins → [CardImage.Custom] (R9.3).
     * 2. Otherwise the [automaticCover] of [entriesInOrder] → [CardImage.Original] (R9.1, R9.4).
     * 3. Otherwise the temporary cover → [CardImage.Backup] with a null type, which
     *    the UI renders as the File-type Icon colored by the category (R9.2).
     *
     * Requirements: 9.1, 9.2, 9.3, 9.4
     */
    fun categoryCover(customCoverPath: String?, entriesInOrder: List<FileEntry>): CardImage {
        if (customCoverPath != null) return CardImage.Custom(customCoverPath)
        val automatic = automaticCover(entriesInOrder) ?: return CardImage.Backup(null)
        return CardImage.Original(automatic)
    }
}
