package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileType

/**
 * Maps a [FileType] to the localization-key string for the primary open action.
 *
 * Callers that need translated text should look up the returned key in the
 * appropriate string resources. This pure mapping object has no Android
 * dependencies and is independently testable.
 *
 * Label rules (Requirement 2.5):
 * - "Read"   → PDF, EPUB, WORD, EXCEL, POWERPOINT, TEXT (all document types)
 * - "Watch"  → VIDEO
 * - "Listen" → AUDIO
 * - "Open"   → anything else (future-proofing)
 *
 * Requirements: 2.5
 */
object ActionLabel {

    // Stable key constants — the UI layer maps these to localized strings.
    const val LABEL_READ   = "Read"
    const val LABEL_WATCH  = "Watch"
    const val LABEL_LISTEN = "Listen"
    const val LABEL_OPEN   = "Open"

    /**
     * Returns the primary-action label string for [type].
     *
     * The function is total: every [FileType] value maps to exactly one label.
     */
    fun forFileType(type: FileType): String = when (type) {
        FileType.PDF,
        FileType.EPUB,
        FileType.WORD,
        FileType.EXCEL,
        FileType.POWERPOINT,
        FileType.TEXT -> LABEL_READ

        FileType.VIDEO -> LABEL_WATCH

        FileType.AUDIO -> LABEL_LISTEN
    }
}
