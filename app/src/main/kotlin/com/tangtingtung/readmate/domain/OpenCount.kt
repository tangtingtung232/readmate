package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry

/**
 * Updates open-count and last-opened timestamp on dispatch of an open action.
 *
 * Requirements: 2.3, 2.4, 15.3
 */
object OpenCount {

    /**
     * Returns a copy of [entry] updated according to [success]:
     *
     * - success = true  → [FileEntry.openCount] incremented by 1,
     *                     [FileEntry.lastOpened] set to [now].
     *                     [FileEntry.readStatus] is NOT changed.
     * - success = false → [entry] is returned unchanged.
     *
     * @param entry   The File Entry whose open action was dispatched.
     * @param success Whether the ACTION_VIEW intent was successfully dispatched.
     * @param now     The current epoch-millis timestamp to record on success.
     */
    fun onDispatch(entry: FileEntry, success: Boolean, now: Long): FileEntry {
        if (!success) return entry
        return entry.copy(
            openCount = entry.openCount + 1,
            lastOpened = now,
        )
    }
}
