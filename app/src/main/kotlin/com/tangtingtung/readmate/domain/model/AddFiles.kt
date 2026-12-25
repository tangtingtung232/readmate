package com.tangtingtung.readmate.domain.model

/**
 * Namespace for the add-files planning logic: deduplication, title derivation,
 * MIME/extension acceptance, and new-entry default construction.
 *
 * All functions are pure — no Android dependencies.
 *
 * Requirements: 10.1, 10.2, 10.3, 10.4, 10.5, 10.6, 10.7
 */
object AddFiles {

    /**
     * A file the user has selected through SAF, before deduplication or insertion.
     *
     * [uri] is the SAF document URI.
     * [displayName] is the name reported by the content resolver (used to derive [title]).
     * [mime] is the MIME type reported by the content resolver.
     */
    data class Candidate(
        val uri: String,
        val displayName: String,
        val mime: String,
        /** Size in bytes reported by the document provider, null when unknown. */
        val sizeBytes: Long? = null,
    )

    /**
     * Result of [plan]: the list of [NewEntry] objects to insert plus accounting figures.
     *
     * [addedCount] == [toInsert].size.
     * [skippedCount] == selected.size - [addedCount].
     * [addedCount] + [skippedCount] == selected.size (always).
     */
    data class AddResult(
        val toInsert: List<NewEntry>,
        val addedCount: Int,
        val skippedCount: Int,
    )

    // -------------------------------------------------------------------------
    // MIME type constants
    // -------------------------------------------------------------------------

    private val PDF_MIMES = setOf("application/pdf")
    private val PDF_EXTS = setOf("pdf")

    private val WORD_MIMES = setOf(
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    )
    private val WORD_EXTS = setOf("doc", "docx")

    private val EXCEL_MIMES = setOf(
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    )
    private val EXCEL_EXTS = setOf("xls", "xlsx")

    private val POWERPOINT_MIMES = setOf(
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    )
    private val POWERPOINT_EXTS = setOf("ppt", "pptx")

    private val EPUB_MIMES = setOf("application/epub+zip")
    private val EPUB_EXTS = setOf("epub")

    private val TEXT_MIMES = setOf("text/plain")
    private val TEXT_EXTS = setOf("txt")

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Returns true when the MIME type or file extension represents an accepted file type.
     *
     * Accepted types: PDF, Word, Excel, PowerPoint, EPUB, text, video and audio.
     * [mime] is matched first; [extension] (without leading dot, any case) is used as
     * a fallback for types whose MIME may be reported as application/octet-stream.
     *
     * Requirements: 10.2
     */
    fun accepts(mime: String, extension: String): Boolean {
        val m = mime.trim().lowercase()
        val ext = extension.trim().lowercase().trimStart('.')

        if (m.startsWith("video/")) return true
        if (m.startsWith("audio/")) return true

        if (m in PDF_MIMES || ext in PDF_EXTS) return true
        if (m in WORD_MIMES || ext in WORD_EXTS) return true
        if (m in EXCEL_MIMES || ext in EXCEL_EXTS) return true
        if (m in POWERPOINT_MIMES || ext in POWERPOINT_EXTS) return true
        if (m in EPUB_MIMES || ext in EPUB_EXTS) return true
        if (m in TEXT_MIMES || ext in TEXT_EXTS) return true

        return false
    }

    /**
     * Derives a display title by stripping only the final extension from [name].
     *
     * Rules:
     * - No dot → unchanged.
     * - Leading-dot-only (dotfile, e.g. `.gitignore`) → unchanged.
     * - One or more dots with a non-empty basename → strip everything after the last dot.
     *   Examples: `report.pdf` → `report`, `archive.tar.gz` → `archive.tar`.
     *
     * Requirements: 10.4
     */
    fun titleFromFileName(name: String): String {
        val lastDot = name.lastIndexOf('.')
        // No dot at all → keep as-is.
        if (lastDot == -1) return name
        // Dotfile (dot is the very first character) → keep as-is.
        if (lastDot == 0) return name
        return name.substring(0, lastDot)
    }

    /**
     * Plans the inserts for an add-files operation.
     *
     * Deduplicates [selected] against [existingUris] and within the list itself
     * (first occurrence wins). Every non-duplicate candidate becomes a [NewEntry]
     * with [categoryId] and all required defaults.
     *
     * [now] defaults to [System.currentTimeMillis] so callers can inject a fixed
     * timestamp in tests.
     *
     * Requirements: 10.3, 10.5, 10.6, 10.7
     */
    fun plan(
        selected: List<Candidate>,
        existingUris: Set<String>,
        categoryId: Long,
        now: Long = System.currentTimeMillis(),
    ): AddResult {
        val seen = mutableSetOf<String>()
        val toInsert = mutableListOf<NewEntry>()

        for (candidate in selected) {
            val uri = candidate.uri
            if (uri in existingUris) continue
            if (!seen.add(uri)) continue   // duplicate within the selection

            toInsert += NewEntry(
                uri = uri,
                displayName = candidate.displayName,
                mimeType = candidate.mime,
                fileType = fileTypeFrom(candidate.mime, extensionOf(candidate.displayName)),
                title = titleFromFileName(candidate.displayName),
                originalFileName = candidate.displayName,
                sizeBytes = candidate.sizeBytes?.takeIf { it >= 0 },
                categoryId = categoryId,
                readStatus = ReadStatus.UNREAD,
                isFavorite = false,
                isPinned = false,
                note = "",
                dateAdded = now,
                lastOpened = null,
                openCount = 0,
                thumbnailPath = null,
            )
        }

        val addedCount = toInsert.size
        val skippedCount = selected.size - addedCount
        return AddResult(toInsert = toInsert, addedCount = addedCount, skippedCount = skippedCount)
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /** Returns the extension (without dot, lowercase) of [fileName], or "" if none. */
    private fun extensionOf(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        if (dot == -1 || dot == 0 || dot == fileName.lastIndex) return ""
        return fileName.substring(dot + 1).lowercase()
    }

    /**
     * Derives a [FileType] from [mime] and [extension].
     *
     * Falls back through extension when MIME is generic (e.g. application/octet-stream).
     */
    private fun fileTypeFrom(mime: String, extension: String): FileType {
        val m = mime.trim().lowercase()
        val ext = extension.trim().lowercase()

        if (m.startsWith("video/")) return FileType.VIDEO
        if (m.startsWith("audio/")) return FileType.AUDIO
        if (m in PDF_MIMES || ext in PDF_EXTS) return FileType.PDF
        if (m in WORD_MIMES || ext in WORD_EXTS) return FileType.WORD
        if (m in EXCEL_MIMES || ext in EXCEL_EXTS) return FileType.EXCEL
        if (m in POWERPOINT_MIMES || ext in POWERPOINT_EXTS) return FileType.POWERPOINT
        if (m in EPUB_MIMES || ext in EPUB_EXTS) return FileType.EPUB
        if (m in TEXT_MIMES || ext in TEXT_EXTS) return FileType.TEXT

        // Unknown type — default to PDF as a safe fallback for the domain model.
        // The UI should guard against this via accepts() before calling plan().
        return FileType.PDF
    }
}
