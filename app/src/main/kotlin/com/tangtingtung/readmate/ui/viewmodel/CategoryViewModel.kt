package com.tangtingtung.readmate.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tangtingtung.readmate.data.Repository
import com.tangtingtung.readmate.data.local.AppDatabase
import com.tangtingtung.readmate.domain.CategoryDelete
import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.CategoryNaming
import com.tangtingtung.readmate.domain.CategoryRules
import com.tangtingtung.readmate.domain.CoverSelector
import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.ui.util.LocaleFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for category management (create, rename, delete, cover selection).
 *
 * Exposes:
 * - [categories]: the list of all categories from the repository.
 * - [categoriesWithCounts]: categories paired with their file-entry counts.
 * - [coverImages]: per-category resolved [CardImage] using [CoverSelector].
 *
 * Mutation actions validate via pure [CategoryRules] before hitting the repository.
 *
 * Requirements: 7.1, 9.3, 9.4
 */
class CategoryViewModel(
    private val repository: Repository,
) : ViewModel() {

    // -------------------------------------------------------------------------
    // Language Preference (input of every Displayed-Name computation)
    // -------------------------------------------------------------------------

    /**
     * The stored Language Preference, used to derive Displayed Names for
     * duplicate checks and list ordering. Defaults to English until DataStore
     * emits, matching [com.tangtingtung.readmate.data.preferences.PreferencesStore].
     *
     * Requirement: 21.15, 21.16
     */
    val language: StateFlow<AppLanguage> = repository.language
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppLanguage.ENGLISH,
        )

    /** Localized reserved name of the Uncategorized row for [language]. */
    private fun uncategorizedName(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH    -> AppDatabase.UNCATEGORIZED_NAME_EN
        AppLanguage.INDONESIAN -> AppDatabase.UNCATEGORIZED_NAME_ID
    }

    /** [categories] reordered by Displayed Name in [language] (Requirement 21.16). */
    private fun sortedForLanguage(
        categories: List<Category>,
        language: AppLanguage,
    ): List<Category> = CategoryNaming.sortedByDisplayName(
        categories = categories,
        language = language,
        uncategorizedName = uncategorizedName(language),
        locale = LocaleFormat.localeFor(language),
    )

    // -------------------------------------------------------------------------
    // Category list
    // -------------------------------------------------------------------------

    /**
     * All categories ordered by Displayed Name in the current Language Preference,
     * refreshed whenever the database or the preference changes.
     *
     * Requirement: 21.16
     */
    val categories: StateFlow<List<Category>> = combine(
        repository.getAllCategories(),
        repository.language,
    ) { cats, lang ->
        sortedForLanguage(cats, lang)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    // -------------------------------------------------------------------------
    // Categories with file-entry counts
    // -------------------------------------------------------------------------

    /**
     * Each category paired with the count of file entries it contains, ordered
     * by Displayed Name in the current Language Preference. Derived by combining
     * the category list, the entries, and the stored Language Preference.
     *
     * Requirements: 7.3, 21.16
     */
    val categoriesWithCounts: StateFlow<List<Pair<Category, Int>>> = combine(
        repository.getAllCategories(),
        repository.getAllEntries(),
        repository.language,
    ) { cats, entries, lang ->
        val counts = entries.groupingBy { it.categoryId }.eachCount()
        sortedForLanguage(cats, lang).map { category ->
            category to (counts[category.id] ?: 0)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    // -------------------------------------------------------------------------
    // Resolved cover images per category
    // -------------------------------------------------------------------------

    /**
     * Map from category id to its resolved [CardImage], computed by
     * [CoverSelector.categoryCover]:
     *
     * - If the category has a [Category.customCoverPath], that becomes a [CardImage.Custom].
     * - Otherwise [CoverSelector.automaticCover] picks the first thumbnail from entries
     *   in that category.
     * - If neither is available, falls back to [CardImage.Backup] with null type, the
     *   temporary category-colored File-type Icon.
     *
     * Requirements: 9.1, 9.2, 9.3, 9.4
     */
    val coverImages: StateFlow<Map<Long, CardImage>> = combine(
        repository.getAllCategories(),
        repository.getAllEntries(),
    ) { cats, entries ->
        val entriesByCat: Map<Long, List<FileEntry>> = entries.groupBy { it.categoryId }
        cats.associate { category ->
            val catEntries = entriesByCat[category.id] ?: emptyList()
            category.id to CoverSelector.categoryCover(category.customCoverPath, catEntries)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap(),
    )

    // -------------------------------------------------------------------------
    // Mutation actions
    // -------------------------------------------------------------------------

    /**
     * Creates a new category after validating [name] against the Displayed Names
     * of all existing categories in the current Language Preference.
     *
     * Returns `true` when the category was created; `false` when [name] is blank
     * or duplicates a Displayed Name (case-insensitive), per
     * [CategoryNaming.isAcceptableSubmittedName] over [CategoryRules.isAcceptable].
     *
     * Requirements: 7.1, 7.4, 7.5, 21.15
     */
    fun createCategory(name: String, colorSwatch: Int, iconKey: String): Boolean {
        if (!CategoryNaming.isAcceptableSubmittedName(
                submittedName = name,
                edited = null,
                categories = categories.value,
                language = language.value,
                uncategorizedName = uncategorizedName(language.value),
            )
        ) return false
        if (!CategoryRules.isValidSwatch(colorSwatch) || iconKey !in CategoryIconKeys.ALL) return false
        viewModelScope.launch {
            repository.createCategory(name.trim(), colorSwatch, iconKey)
        }
        return true
    }

    /**
     * Applies an accepted edit (rename plus icon and color changes) of the
     * category identified by [id].
     *
     * The submitted [name] is validated against the Displayed Names of all other
     * categories in the current Language Preference. Persistence goes through
     * [CategoryNaming.applyEdit], which stores the trimmed submitted name with
     * `nameUserOwned = true` only when it differs from the category's Displayed
     * Name, so icon- or color-only edits of a Default Category keep its localized
     * name and ownership state unchanged.
     *
     * Default Categories are ordinary rows here (id ≠ Uncategorized), so they are
     * renamed exactly like user-created categories; only the reserved Uncategorized
     * row is locked.
     *
     * Requirements: 7.1, 7.4, 7.5, 21.10, 21.12, 21.13, 21.15
     */
    fun renameCategory(id: Long, name: String, colorSwatch: Int, iconKey: String): Boolean {
        // The reserved Uncategorized row is never renamed (Req 29.5).
        if (!CategoryDelete.isUserManaged(id, AppDatabase.UNCATEGORIZED_ID)) return false
        if (!CategoryRules.isValidSwatch(colorSwatch) || iconKey !in CategoryIconKeys.ALL) return false
        val edited = categories.value.firstOrNull { it.id == id } ?: return false
        if (!CategoryNaming.isAcceptableSubmittedName(
                submittedName = name,
                edited = edited,
                categories = categories.value,
                language = language.value,
                uncategorizedName = uncategorizedName(language.value),
            )
        ) return false
        val updated = CategoryNaming.applyEdit(
            category = edited,
            submittedName = name,
            colorSwatch = colorSwatch,
            iconKey = iconKey,
            language = language.value,
            uncategorizedName = uncategorizedName(language.value),
        )
        viewModelScope.launch {
            repository.updateCategory(updated)
        }
        return true
    }

    /**
     * Deletes the category identified by [id].
     *
     * Default Categories delete exactly like user-created categories; any entries
     * in the deleted category are relocated to Uncategorized by the repository
     * before the row is removed. Only the reserved Uncategorized row is locked.
     *
     * Requirements: 7.7, 21.13, 21.14, 29.5
     */
    fun deleteCategory(id: Long) {
        // The reserved Uncategorized row is never deleted (R7.1).
        if (!CategoryDelete.isUserManaged(id, AppDatabase.UNCATEGORIZED_ID)) return
        viewModelScope.launch {
            repository.deleteCategory(id)
        }
    }

    /**
     * Sets a custom cover image for [categoryId] from [imageUri] (a content URI
     * pointing at the user-chosen image in the media store / SAF).
     *
     * Requirements: 9.3
     */
    fun setCover(categoryId: Long, imageUri: String) {
        viewModelScope.launch {
            repository.setCategoryCustomCover(categoryId, imageUri)
            // The cover file path is fixed (covers/<id>.jpg), so a replaced image
            // keeps the same path. Bump the revision so the UI reloads it.
            _coverRevisions.update { revs -> revs + (categoryId to (revs[categoryId] ?: 0) + 1) }
        }
    }

    private val _coverRevisions = MutableStateFlow<Map<Long, Int>>(emptyMap())

    /**
     * Per-category counter bumped after each custom cover change. Used by the UI
     * as an image cache key, because the stored cover path does not change when
     * the image is replaced.
     *
     * Requirements: 9.3
     */
    val coverRevisions: StateFlow<Map<Long, Int>> = _coverRevisions.asStateFlow()

    /**
     * Reverts [categoryId] to its automatic cover by clearing the custom cover path.
     *
     * Requirements: 9.4
     */
    fun resetCover(categoryId: Long) {
        viewModelScope.launch {
            repository.resetCategoryToAutoCover(categoryId)
        }
    }

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    class Factory(private val repository: Repository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass == CategoryViewModel::class.java)
            return CategoryViewModel(repository) as T
        }
    }
}
