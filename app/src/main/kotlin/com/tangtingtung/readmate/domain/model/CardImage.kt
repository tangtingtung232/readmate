package com.tangtingtung.readmate.domain.model

/**
 * The image to display on a File Entry card, resolved by ImageResolver using
 * the Custom → Original → Backup precedence rule.
 *
 * Requirements: 11.2, 11.5, 11.6, 9.2
 */
sealed interface CardImage {

    /** A user-chosen category cover stored at [path] in internal storage. */
    data class Custom(val path: String) : CardImage

    /** A thumbnail generated from the file's content, stored at [path] in internal storage. */
    data class Original(val path: String) : CardImage

    /**
     * A bundled fallback image for the given [type].
     *
     * [type] == null means "other" or "empty category".
     *
     * Requirements: 11.4
     */
    data class Backup(val type: FileType?) : CardImage
}
