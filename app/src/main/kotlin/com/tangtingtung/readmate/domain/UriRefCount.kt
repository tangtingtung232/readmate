package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry

/**
 * Reference-count logic for SAF Persistable URI Permissions.
 *
 * A persistable URI permission must be released with
 * [android.content.ContentResolver.releasePersistableUriPermission] only when the
 * last File Entry referencing that URI is removed. If any other entry still uses
 * the same URI the permission must be retained.
 *
 * This pure function takes the **remaining** catalog entries (after the removal
 * is applied) so the caller does not need to pass the removed entry separately.
 *
 * Requirements: 3.3, 3.4
 */
object UriRefCount {

    /**
     * Returns true when no entry in [remainingEntries] still uses [uri], meaning
     * the Persistable URI Permission for [uri] should be released.
     *
     * Returns false when at least one remaining entry still references [uri],
     * meaning the permission must be retained.
     *
     * @param uri              The SAF document URI of the removed File Entry.
     * @param remainingEntries The catalog entries that survive after the removal.
     */
    fun shouldRelease(uri: String, remainingEntries: List<FileEntry>): Boolean =
        remainingEntries.none { it.uri == uri }
}
