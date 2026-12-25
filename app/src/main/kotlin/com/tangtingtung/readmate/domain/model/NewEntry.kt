package com.tangtingtung.readmate.domain.model

/**
 * Data transfer object for a planned file-entry insert produced by [AddFiles.plan].
 *
 * Carries all fields of [FileEntry] except [FileEntry.id] (which is assigned by Room
 * on insert) plus [categoryId]. All mutable defaults mirror [FileEntry] defaults so
 * that every new entry starts with the correct initial state.
 *
 * Requirements: 10.3, 10.7, 15.1
 */
data class NewEntry(
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val fileType: FileType,
    val title: String,
    val originalFileName: String,
    val sizeBytes: Long? = null,
    val categoryId: Long,
    val readStatus: ReadStatus = ReadStatus.UNREAD,
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val note: String = "",
    val dateAdded: Long,
    val lastOpened: Long? = null,
    val openCount: Int = 0,
    val thumbnailPath: String? = null,
    val broken: Boolean = false,
)
