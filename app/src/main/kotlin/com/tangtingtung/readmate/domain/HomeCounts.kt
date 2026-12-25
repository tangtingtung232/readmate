package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.ReadStatus

/**
 * Summary counts derived from the full catalog for the Home screen.
 *
 * [total]    — total number of File Entries in the catalog.
 * [reading]  — entries with [ReadStatus.READING].
 * [finished] — entries with [ReadStatus.FINISHED].
 * [frequent] — entries with openCount >= 1, without a cap (Req 25.4).
 *
 * Requirements: 22.1, 22.2, 22.3, 25.4
 */
data class HomeCounts(
    val total: Int,
    val reading: Int,
    val finished: Int,
    val frequent: Int,
) {
    companion object {
        /**
         * Derives [HomeCounts] from the full list of catalog entries.
         *
         * [frequent] is uncapped: every entry with openCount >= 1 is counted.
         * This differs from the previous UI code that called `.take(5)` on the
         * frequently-opened list.
         *
         * Design Property 27 — Validates: Requirements 25.4, 23.7
         */
        fun of(entries: List<FileEntry>): HomeCounts = HomeCounts(
            total    = entries.size,
            reading  = entries.count { it.readStatus == ReadStatus.READING },
            finished = entries.count { it.readStatus == ReadStatus.FINISHED },
            frequent = entries.count { it.openCount >= 1 },
        )
    }
}
