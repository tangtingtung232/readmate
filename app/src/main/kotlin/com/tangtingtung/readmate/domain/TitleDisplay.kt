package com.tangtingtung.readmate.domain

/**
 * Display-only title transformations for file-entry cards.
 *
 * Storage values are never touched; transformations are applied only at render time.
 *
 * Requirements: 33.1, 33.2, 33.3, 33.4, 33.5, 33.6
 */
object TitleDisplay {

    /**
     * Inserts U+200B (zero-width space) after every U+002D (plain hyphen) so
     * Compose can break the line after the hyphen without breaking mid-word.
     * The stored title is never modified.
     *
     * Example: "1-e-book-fundamental-excel"
     *   → "1-\u200Be-\u200Bbook-\u200Bfundamental-\u200Bexcel"
     *
     * // Known phone-test item: a single word segment longer than the card width
     * // may still appear unbroken on some devices.
     */
    fun titleForCard(title: String): String = title.replace("-", "-\u200B")
}
