package com.tangtingtung.readmate.domain.model

/**
 * Domain model for a File Entry in the catalog.
 *
 * This is a pure Kotlin data class with no Android or Room dependencies.
 * The app stores only a URI and metadata — file content is never copied.
 *
 * [uri] is the SAF document URI for which a Persistable URI Permission is held.
 * [thumbnailPath] is null until a background thumbnail generation succeeds, or
 * when the file type (Word, Excel, PowerPoint, EPUB, text, audio) has no thumbnail.
 * [broken] is true when the URI is no longer readable.
 *
 * Requirements: 1.1, 10.7, 15.1
 */
data class FileEntry(
    val id: Long = 0L,
    val title: String,
    val originalFileName: String,
    val uri: String,
    val mimeType: String,
    val fileType: FileType,
    val sizeBytes: Long? = null,
    val categoryId: Long,
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val readStatus: ReadStatus = ReadStatus.UNREAD,
    val note: String = "",
    val dateAdded: Long,
    val lastOpened: Long? = null,
    val openCount: Int = 0,
    val thumbnailPath: String? = null,
    val broken: Boolean = false,
)
