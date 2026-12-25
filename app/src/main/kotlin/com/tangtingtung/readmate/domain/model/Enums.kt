package com.tangtingtung.readmate.domain.model

/**
 * The type of a linked file, derived from its MIME type or extension.
 *
 * Requirements: 10.2, 10.7
 */
enum class FileType {
    PDF,
    WORD,
    EXCEL,
    POWERPOINT,
    EPUB,
    TEXT,
    VIDEO,
    AUDIO,
}

/**
 * The read-progress state of a File Entry, set manually by the user.
 *
 * Default is [UNREAD].
 *
 * Requirements: 15.1
 */
enum class ReadStatus {
    UNREAD,
    READING,
    FINISHED,
}

/**
 * The file-type filter available on the Collection screen.
 *
 * [ALL] yields every entry regardless of type.
 * [DOCUMENTS] covers Word, Excel, PowerPoint, EPUB, and text files.
 *
 * Requirements: 14.5
 */
enum class TypeFilter {
    ALL,
    PDF,
    DOCUMENTS,
    VIDEO,
    AUDIO,
}

/**
 * The sort order available on the Collection screen.
 *
 * Pinned entries always appear first within any order.
 *
 * Requirements: 14.7, 14.8
 */
enum class SortOrder {
    NAME_ASC,
    RECENTLY_ADDED,
    LAST_OPENED,
    MOST_OPENED,
}
