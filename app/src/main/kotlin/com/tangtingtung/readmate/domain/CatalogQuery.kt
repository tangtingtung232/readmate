package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.domain.model.SortOrder
import com.tangtingtung.readmate.domain.model.TypeFilter

/**
 * Pure query operations over a list of [FileEntry] values.
 *
 * All functions are stateless and have no Android dependencies.
 * They are designed to be composed: search → filter → sort.
 *
 * Requirements: 14.3, 14.4, 14.5, 14.6, 14.7, 14.8
 */
object CatalogQuery {

    /**
     * Returns entries whose [FileEntry.title] or [FileEntry.note] contains
     * [query] as a case-insensitive substring.
     *
     * An empty query returns all entries unchanged.
     *
     * Requirement: 14.4
     */
    fun search(entries: List<FileEntry>, query: String): List<FileEntry> {
        if (query.isEmpty()) return entries
        val lower = query.lowercase()
        return entries.filter { entry ->
            entry.title.lowercase().contains(lower) ||
                entry.note.lowercase().contains(lower)
        }
    }

    /**
     * Filters entries by file type according to [filter]:
     * - [TypeFilter.ALL]       → all entries
     * - [TypeFilter.PDF]       → PDF only
     * - [TypeFilter.DOCUMENTS] → Word, Excel, PowerPoint, EPUB, text
     * - [TypeFilter.VIDEO]     → video only
     * - [TypeFilter.AUDIO]     → audio only
     *
     * Requirement: 14.5
     */
    fun applyTypeFilter(entries: List<FileEntry>, filter: TypeFilter): List<FileEntry> =
        when (filter) {
            TypeFilter.ALL -> entries
            TypeFilter.PDF -> entries.filter { it.fileType == FileType.PDF }
            TypeFilter.DOCUMENTS -> entries.filter {
                it.fileType in DOCUMENT_TYPES
            }
            TypeFilter.VIDEO -> entries.filter { it.fileType == FileType.VIDEO }
            TypeFilter.AUDIO -> entries.filter { it.fileType == FileType.AUDIO }
        }

    /**
     * Filters entries by read status.
     *
     * A null [status] means "All" and returns every entry unchanged.
     * A non-null [status] returns only entries whose [FileEntry.readStatus] matches.
     *
     * Requirement: 14.6
     */
    fun applyStatusFilter(entries: List<FileEntry>, status: ReadStatus?): List<FileEntry> {
        if (status == null) return entries
        return entries.filter { it.readStatus == status }
    }

    /**
     * Returns all entries whose [FileEntry.categoryId] equals [categoryId].
     *
     * This provides the category-filtered view used by the Collection screen
     * when opened from a category card.
     *
     * Requirement: 14.3
     */
    fun filterByCategory(entries: List<FileEntry>, categoryId: Long): List<FileEntry> =
        entries.filter { it.categoryId == categoryId }

    /**
     * Returns a stable sort of [entries] by [order], with pinned entries always
     * preceding non-pinned entries, and within each group ordered by the chosen key:
     *
     * - [SortOrder.NAME_ASC]       → title ascending, case-insensitive
     * - [SortOrder.RECENTLY_ADDED] → [FileEntry.dateAdded] descending
     * - [SortOrder.LAST_OPENED]    → [FileEntry.lastOpened] descending; null goes last
     * - [SortOrder.MOST_OPENED]    → [FileEntry.openCount] descending
     *
     * Requirements: 14.7, 14.8
     */
    fun sorted(entries: List<FileEntry>, order: SortOrder): List<FileEntry> {
        val comparator = compareByDescending<FileEntry> { it.isPinned }
            .then(keyComparator(order))
        return entries.sortedWith(comparator)
    }

    // ── private helpers ──────────────────────────────────────────────────────

    private val DOCUMENT_TYPES = setOf(
        FileType.WORD,
        FileType.EXCEL,
        FileType.POWERPOINT,
        FileType.EPUB,
        FileType.TEXT,
    )

    private fun keyComparator(order: SortOrder): Comparator<FileEntry> =
        when (order) {
            SortOrder.NAME_ASC ->
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortOrder.RECENTLY_ADDED ->
                compareByDescending { it.dateAdded }
            SortOrder.LAST_OPENED ->
                // Entries with a lastOpened value come first (most recent first);
                // null lastOpened sorts to the end.
                Comparator { a, b ->
                    when {
                        a.lastOpened == null && b.lastOpened == null -> 0
                        a.lastOpened == null -> 1
                        b.lastOpened == null -> -1
                        else -> b.lastOpened.compareTo(a.lastOpened)
                    }
                }
            SortOrder.MOST_OPENED ->
                compareByDescending { it.openCount }
        }
}
