package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry

/**
 * Validation rules for Category names and color swatches, plus the pure
 * in-memory file-count helper that mirrors the DAO's COUNT(*) query.
 *
 * All functions are pure — no Android or database dependencies.
 *
 * Requirements: 7.3, 7.4, 7.5, 18.5
 */
object CategoryRules {

    /** Valid swatch indices are 0–7, mapping to the 8 curated swatches. */
    private const val SWATCH_MIN = 0
    private const val SWATCH_MAX = 7

    /**
     * Returns true when [name] is an acceptable Category name given the list of
     * [others] (the names of all currently existing categories, excluding the one
     * being edited, if any).
     *
     * Acceptance conditions:
     * 1. [name] trimmed of whitespace is non-blank.
     * 2. No entry in [others] equals the trimmed [name] case-insensitively.
     *
     * Requirements: 7.4, 7.5
     */
    fun isAcceptable(name: String, others: List<String>): Boolean {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return false
        val lowerTrimmed = trimmed.lowercase()
        return others.none { it.trim().lowercase() == lowerTrimmed }
    }

    /**
     * Returns true when [colorIndex] is one of the 8 curated swatch indices (0–7).
     *
     * Users are allowed to pick a category color only from the curated swatches,
     * never from a free color picker.
     *
     * Requirement: 18.5
     */
    fun isValidSwatch(colorIndex: Int): Boolean =
        colorIndex in SWATCH_MIN..SWATCH_MAX

    /**
     * Counts the number of File Entries in [entries] whose [FileEntry.categoryId]
     * equals [categoryId].
     *
     * This is the pure in-memory equivalent of the DAO's
     * `SELECT COUNT(*) FROM file_entries WHERE categoryId = :categoryId` query.
     * It is used in property tests and can be used by any layer that already
     * holds an in-memory list of entries.
     *
     * Requirement: 7.3
     */
    fun countForCategory(entries: List<FileEntry>, categoryId: Long): Int =
        entries.count { it.categoryId == categoryId }
}
