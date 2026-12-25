package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry

/**
 * Applies a Relink operation to a Broken Link File Entry.
 *
 * A Relink replaces the stale URI with a user-chosen replacement while
 * preserving all organizing fields the user has accumulated: title,
 * categoryId, isFavorite, readStatus, and note.
 *
 * The framework facade is responsible for calling [takePersistableUriPermission]
 * on the replacement URI after the domain relink; that concern is intentionally
 * kept out of this pure function.
 *
 * Requirements: 4.3, 4.4
 */
object EntryRelink {

    /**
     * Returns a copy of [entry] with [FileEntry.uri] set to [replacementUri] and
     * [FileEntry.broken] cleared to false.
     *
     * Preserved fields: [FileEntry.title], [FileEntry.categoryId],
     * [FileEntry.isFavorite], [FileEntry.readStatus], [FileEntry.note].
     *
     * @param entry          The broken File Entry to relink.
     * @param replacementUri The URI of the replacement file chosen by the user.
     */
    fun relink(entry: FileEntry, replacementUri: String): FileEntry =
        entry.copy(
            uri = replacementUri,
            broken = false,
        )
}
