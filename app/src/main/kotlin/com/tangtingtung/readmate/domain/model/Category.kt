package com.tangtingtung.readmate.domain.model

/**
 * Domain model for a user-created Category.
 *
 * This is a pure Kotlin data class with no Android or Room dependencies.
 * The reserved Uncategorized category is seeded in the data layer (task 4.2).
 *
 * [colorSwatch] is an index (0–7) into the 8 curated swatches defined in the
 * theme layer. [iconKey] is one of the 18 built-in keys from [CategoryIconKeys].
 * [customCoverPath] is null when the category uses its Automatic Cover.
 *
 * Requirements: 7.1, 7.2, 7.3, 9.3, 9.4
 */
data class Category(
    val id: Long = 0L,
    val name: String,
    val colorSwatch: Int,
    val iconKey: String,
    val customCoverPath: String? = null,
    /**
     * Stable Default Category key from [com.tangtingtung.readmate.domain.DefaultCategories]
     * for a seeded default row; null for user-created rows and Uncategorized.
     */
    val defaultKey: String? = null,
    /**
     * True after the user renamed a Default Category to a different name; the
     * stored name then displays unchanged in every language.
     */
    val nameUserOwned: Boolean = false,
) {
    companion object {
        /**
         * The fixed primary key of the reserved Uncategorized category row
         * (mirrors the data-layer constant; kept here so domain naming logic
         * stays free of data-layer dependencies).
         */
        const val UNCATEGORIZED_ID = 1L
    }
}
