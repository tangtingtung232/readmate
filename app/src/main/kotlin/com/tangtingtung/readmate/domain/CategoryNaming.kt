package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.Category
import java.text.Collator
import java.util.Locale

/**
 * Displayed-Name resolution for categories (Requirement 21).
 *
 * The Displayed Name of a category is:
 *  - the localized reserved name for the Uncategorized row,
 *  - the localized default name for a Default Category whose name is not a
 *    User-owned Name,
 *  - the stored name in every other case (user categories and renamed
 *    defaults), identical in both languages.
 *
 * Duplicate checks and list ordering also run on Displayed Names in the current
 * Language Preference (Requirements 21.15, 21.16).
 *
 * All functions are pure; no Android or database dependencies.
 */
object CategoryNaming {

    /**
     * The Displayed Name of [category] in [language], where [uncategorizedName]
     * is the localized reserved name of the Uncategorized category.
     *
     * A row with a known `defaultKey` and `nameUserOwned = false` displays
     * `DefaultCategories.byKey(defaultKey).nameFor(language)`. An unknown or
     * missing `defaultKey` (user rows, or a corrupt default row) falls back to
     * the stored name.
     *
     * Requirements: 21.9, 21.11, 5.6
     */
    fun displayName(
        category: Category,
        language: AppLanguage,
        uncategorizedName: String,
    ): String {
        if (isUncategorized(category)) return uncategorizedName
        val spec = DefaultCategories.byKey(category.defaultKey)
        return if (spec != null && !category.nameUserOwned) {
            spec.nameFor(language)
        } else {
            category.name
        }
    }

    /**
     * Applies an accepted category edit (rename plus icon and color changes).
     *
     * The icon and color always update. The name becomes the trimmed submitted
     * name with `nameUserOwned = true` only when it differs from the category's
     * current Displayed Name; an edit whose trimmed name equals the Displayed
     * Name (an icon or color change, or a cosmetic re-entry of the same name)
     * keeps the stored name and the User-owned Name state unchanged
     * (Requirements 21.10, 21.12).
     */
    fun applyEdit(
        category: Category,
        submittedName: String,
        colorSwatch: Int,
        iconKey: String,
        language: AppLanguage,
        uncategorizedName: String,
    ): Category {
        val trimmed = submittedName.trim()
        val currentDisplayed = displayName(category, language, uncategorizedName)
        val nameDiffers = trimmed != currentDisplayed
        return category.copy(
            name = if (nameDiffers) trimmed else category.name,
            nameUserOwned = if (nameDiffers) true else category.nameUserOwned,
            colorSwatch = colorSwatch,
            iconKey = iconKey,
        )
    }

    /**
     * Returns [categories] reordered by Displayed Name in [language], using a
     * locale-aware primary-strength comparison so accented and case variants
     * sort naturally in both languages.
     *
     * The result is a permutation of the input (Requirement 21.16).
     */
    fun sortedByDisplayName(
        categories: List<Category>,
        language: AppLanguage,
        uncategorizedName: String,
        locale: Locale,
    ): List<Category> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
        return categories.sortedWith(
            compareBy(collator) { displayName(it, language, uncategorizedName) }
        )
    }

    /**
     * Displayed-Name-based acceptance check over [CategoryRules.isAcceptable]
     * (Requirement 21.15).
     *
     * Returns true when [submittedName] is acceptable given the Displayed Names
     * of [categories] in [language], excluding the category being edited
     * ([edited], or null when creating).
     */
    fun isAcceptableSubmittedName(
        submittedName: String,
        edited: Category?,
        categories: List<Category>,
        language: AppLanguage,
        uncategorizedName: String,
    ): Boolean {
        val others = categories
            .filter { it.id != edited?.id }
            .map { displayName(it, language, uncategorizedName) }
        return CategoryRules.isAcceptable(submittedName, others)
    }

    /**
     * True when [category] is the reserved Uncategorized row: its fixed id
     * (`Category.UNCATEGORIZED_ID`) or its reserved neutral icon key.
     */
    private fun isUncategorized(category: Category): Boolean =
        category.id == Category.UNCATEGORIZED_ID ||
            category.iconKey == CategoryIconKeys.UNCATEGORIZED
}
