package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry

/**
 * Domain logic for deleting a non-empty Category.
 *
 * When a category is deleted, its File Entries must be relocated to the
 * Uncategorized category. They are never deleted.
 *
 * The [uncategorizedId] is the reserved primary key for the Uncategorized row
 * (defined as [com.tangtingtung.readmate.data.local.AppDatabase.UNCATEGORIZED_ID]).
 * The caller (Repository) supplies it so this pure function has no data-layer
 * dependency.
 *
 * Requirements: 7.7
 */
object CategoryDelete {

    /**
     * Returns copies of [entries] with [FileEntry.categoryId] set to
     * [uncategorizedId].
     *
     * The total entry count is unchanged — no entries are created or removed.
     *
     * @param entries          All File Entries currently assigned to the category
     *                         being deleted.
     * @param uncategorizedId  The reserved id of the Uncategorized category.
     */
    fun relocate(entries: List<FileEntry>, uncategorizedId: Long): List<FileEntry> =
        entries.map { it.copy(categoryId = uncategorizedId) }

    /**
     * Returns true when the user may rename or delete the category [categoryId].
     * The reserved Uncategorized row ([uncategorizedId]) is never user-managed.
     *
     * Requirements: 7.1
     */
    fun isUserManaged(categoryId: Long, uncategorizedId: Long): Boolean =
        categoryId != uncategorizedId

    /**
     * Returns true when deleting a category holding [fileCount] entries must be
     * confirmed first, i.e. when it contains at least one File Entry.
     *
     * Requirements: 7.6
     */
    fun requiresConfirmation(fileCount: Int): Boolean = fileCount > 0
}
