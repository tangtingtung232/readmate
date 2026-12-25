package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry

/**
 * Independent toggle functions for the [FileEntry.isPinned] and [FileEntry.isFavorite]
 * flags. Each toggle flips its own flag and leaves the other unchanged.
 *
 * Requirements: 15.5
 */
object EntryToggles {

    /**
     * Flips [FileEntry.isPinned] without affecting [FileEntry.isFavorite] or any
     * other field.
     */
    fun togglePin(entry: FileEntry): FileEntry = entry.copy(isPinned = !entry.isPinned)

    /**
     * Flips [FileEntry.isFavorite] without affecting [FileEntry.isPinned] or any
     * other field.
     */
    fun toggleFavorite(entry: FileEntry): FileEntry = entry.copy(isFavorite = !entry.isFavorite)
}
