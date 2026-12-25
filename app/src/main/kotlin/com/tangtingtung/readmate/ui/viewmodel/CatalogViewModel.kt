package com.tangtingtung.readmate.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tangtingtung.readmate.data.Repository
import com.tangtingtung.readmate.domain.CatalogQuery
import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.CategoryRules
import com.tangtingtung.readmate.domain.model.AddFiles
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.domain.model.SortOrder
import com.tangtingtung.readmate.domain.model.TypeFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the catalog screens (Home, Collection, Favorites).
 *
 * Exposes:
 * - The raw list of all entries from the repository.
 * - Independent filter / sort / search state.
 * - A derived [filteredEntries] that applies all active filters via pure domain functions.
 * - Add-files result for the post-add summary dialog.
 *
 * All repository mutations run on [viewModelScope]; the repository dispatches them to
 * [kotlinx.coroutines.Dispatchers.IO] internally.
 *
 * Requirements: 2.3, 3.1, 3.2, 3.3, 4.2, 10.3, 14.1, 15.2, 15.4, 15.5
 */
class CatalogViewModel(
    private val repository: Repository,
) : ViewModel() {

    // -------------------------------------------------------------------------
    // Raw entries from the database
    // -------------------------------------------------------------------------

    /**
     * All file entries from the catalog, refreshed whenever the database changes.
     * Broken-link status is refreshed on app resume via [refreshBrokenLinks].
     */
    val entries: StateFlow<List<FileEntry>> = repository.getAllEntries()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    // -------------------------------------------------------------------------
    // Filter / sort / search state
    // -------------------------------------------------------------------------

    private val _searchQuery = MutableStateFlow("")

    /** Active search query; empty string means no active search. */
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _typeFilter = MutableStateFlow(TypeFilter.ALL)

    /** Active file-type filter. */
    val typeFilter: StateFlow<TypeFilter> = _typeFilter.asStateFlow()

    private val _statusFilter = MutableStateFlow<ReadStatus?>(null)

    /** Active read-status filter; null means All. */
    val statusFilter: StateFlow<ReadStatus?> = _statusFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.RECENTLY_ADDED)

    /** Active sort order. */
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    // -------------------------------------------------------------------------
    // Grid/list toggle (persisted via repository → PreferencesStore)
    // -------------------------------------------------------------------------

    /**
     * Whether the Collection screen is in grid mode (true) or list mode (false).
     * Persisted in DataStore; initial value is the DataStore default (true).
     */
    val isGridView: StateFlow<Boolean> = repository.isGridView
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = true,
        )

    /**
     * Whether the Home screen file sections (Continue, Recent) are in grid mode
     * (true) or list mode (false). Stored under a separate DataStore key from
     * [isGridView] per R35.3. Initial value is the DataStore default (true).
     *
     * Requirements: 35.1, 35.2, 35.3
     */
    val homeViewIsGrid: StateFlow<Boolean> = repository.homeViewIsGrid
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = true,
        )

    // -------------------------------------------------------------------------
    // Derived: filtered + sorted entry list
    // -------------------------------------------------------------------------

    /**
     * The result of applying search, type filter, status filter, and sort order
     * to the raw entry list. Recomputed whenever any of its inputs change.
     *
     * Requirements: 14.3, 14.4, 14.5, 14.6, 14.7, 14.8
     */
    val filteredEntries: StateFlow<List<FileEntry>> = combine(
        entries,
        _searchQuery,
        _typeFilter,
        _statusFilter,
        _sortOrder,
    ) { allEntries, query, typeF, statusF, sort ->
        var result = allEntries
        result = CatalogQuery.search(result, query)
        result = CatalogQuery.applyTypeFilter(result, typeF)
        result = CatalogQuery.applyStatusFilter(result, statusF)
        result = CatalogQuery.sorted(result, sort)
        result
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    // -------------------------------------------------------------------------
    // Add-files result
    // -------------------------------------------------------------------------

    private val _addFilesResult = MutableStateFlow<AddFiles.AddResult?>(null)

    /** Set after a successful add-files operation; cleared by [dismissAddResult]. */
    val addFilesResult: StateFlow<AddFiles.AddResult?> = _addFilesResult.asStateFlow()

    // -------------------------------------------------------------------------
    // Filter / sort / search actions
    // -------------------------------------------------------------------------

    /** Updates the active search query. */
    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    /** Updates the active type filter. */
    fun setTypeFilter(f: TypeFilter) {
        _typeFilter.value = f
    }

    /** Updates the active read-status filter; null = All. */
    fun setStatusFilter(s: ReadStatus?) {
        _statusFilter.value = s
    }

    /**
     * Resets the search query, type filter, and status filter to their defaults.
     * Sort order is kept: it never hides entries. Used by the no-results empty state.
     *
     * Requirements: 18.9
     */
    fun clearFilters() {
        _searchQuery.value = ""
        _typeFilter.value = TypeFilter.ALL
        _statusFilter.value = null
    }

    /** Updates the active sort order. */
    fun setSortOrder(o: SortOrder) {
        _sortOrder.value = o
    }

    /** Toggles the grid/list view and persists the choice. */
    fun toggleGridView() {
        viewModelScope.launch {
            repository.setGridListToggle(!isGridView.value)
        }
    }

    /**
     * Toggles the Home grid/list view and persists the choice.
     *
     * Requirements: 35.1, 35.2
     */
    fun toggleHomeView() {
        viewModelScope.launch {
            repository.setHomeGridView(!homeViewIsGrid.value)
        }
    }

    // -------------------------------------------------------------------------
    // Catalog mutation actions
    // -------------------------------------------------------------------------

    /**
     * Adds files from [candidates] into [categoryId].
     *
     * On completion, [addFilesResult] is updated with the add/skip counts.
     *
     * Requirements: 10.3, 10.5, 10.6
     */
    fun addFiles(candidates: List<AddFiles.Candidate>, categoryId: Long) {
        viewModelScope.launch {
            val result = repository.addEntries(candidates, categoryId)
            _addFilesResult.value = result
        }
    }

    /** Clears [addFilesResult] after the UI has shown the summary dialog. */
    fun dismissAddResult() {
        _addFilesResult.value = null
    }

    // -------------------------------------------------------------------------
    // Add-files flow: SAF pick → destination chooser → add → summary
    // -------------------------------------------------------------------------

    private val _pendingCandidates = MutableStateFlow<List<AddFiles.Candidate>?>(null)

    /**
     * Files picked through SAF that are waiting for a destination category.
     * Non-null while the destination-category chooser is shown. Held in the
     * ViewModel so the chooser survives configuration changes.
     *
     * Requirements: 10.1, 10.3
     */
    val pendingCandidates: StateFlow<List<AddFiles.Candidate>?> = _pendingCandidates.asStateFlow()

    /**
     * Called with the files returned by the SAF picker. An empty selection
     * (picker cancelled or nothing resolvable) leaves the catalog untouched.
     *
     * Requirements: 10.1
     */
    fun onFilesPicked(candidates: List<AddFiles.Candidate>) {
        if (candidates.isEmpty()) return
        _pendingCandidates.value = candidates
    }

    /** Cancels the destination chooser; nothing is added. */
    fun cancelPendingAdd() {
        _pendingCandidates.value = null
    }

    /**
     * Adds all pending files into the existing category [categoryId].
     *
     * Requirements: 10.3, 10.5, 10.6
     */
    fun confirmPendingAdd(categoryId: Long) {
        val candidates = _pendingCandidates.value ?: return
        _pendingCandidates.value = null
        addFiles(candidates, categoryId)
    }

    /**
     * Creates a new category named [name] in place and adds all pending files to it.
     *
     * Returns false (and changes nothing) when [name] is blank or duplicates one of
     * [existingNames] case-insensitively, per [CategoryRules.isAcceptable]. Callers
     * pass the Displayed Names of the existing categories in the current Language
     * Preference, so a collision with a localized Default Category name is rejected
     * exactly like a stored user name (Requirement 21.15).
     *
     * [colorSwatch] and [iconKey] come from the inline color/icon pickers (R7.2);
     * an out-of-range swatch or unknown icon key falls back to the defaults.
     *
     * Requirements: 7.2, 7.4, 7.5, 10.3, 10.5, 10.6, 21.15
     */
    fun confirmPendingAddToNewCategory(
        name: String,
        existingNames: List<String>,
        colorSwatch: Int = DEFAULT_NEW_CATEGORY_SWATCH,
        iconKey: String = DEFAULT_NEW_CATEGORY_ICON,
    ): Boolean {
        val candidates = _pendingCandidates.value ?: return false
        if (!CategoryRules.isAcceptable(name, existingNames)) return false
        _pendingCandidates.value = null
        viewModelScope.launch {
            val categoryId = repository.createCategory(
                name = name.trim(),
                colorSwatch = colorSwatch.takeIf { CategoryRules.isValidSwatch(it) }
                    ?: DEFAULT_NEW_CATEGORY_SWATCH,
                iconKey = iconKey.takeIf { it in CategoryIconKeys.ALL }
                    ?: DEFAULT_NEW_CATEGORY_ICON,
            )
            _addFilesResult.value = repository.addEntries(candidates, categoryId)
        }
        return true
    }

    /**
     * Removes the entry identified by [entryId] from the catalog.
     *
     * Requirements: 3.1, 3.2, 3.3
     */
    fun removeEntry(entryId: Long) {
        viewModelScope.launch {
            repository.removeEntry(entryId)
        }
    }

    /**
     * Relinks a broken entry identified by [entryId] to [newUri].
     *
     * Requirements: 4.2, 4.3, 4.4
     */
    fun relinkEntry(entryId: Long, newUri: String, displayName: String) {
        viewModelScope.launch {
            repository.relinkEntry(entryId, newUri, displayName)
        }
    }

    /** Updates the title of the entry. */
    fun updateTitle(entryId: Long, title: String) {
        viewModelScope.launch {
            repository.updateEntryTitle(entryId, title)
        }
    }

    /** Updates the note of the entry. */
    fun updateNote(entryId: Long, note: String) {
        viewModelScope.launch {
            repository.updateEntryNote(entryId, note)
        }
    }

    /**
     * Updates the read status of the entry.
     *
     * Requirements: 15.2
     */
    fun updateReadStatus(entryId: Long, status: ReadStatus) {
        viewModelScope.launch {
            repository.updateReadStatus(entryId, status)
        }
    }

    /**
     * Toggles the favorite flag of the entry.
     *
     * Requirements: 15.5
     */
    fun toggleFavorite(entryId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(entryId)
        }
    }

    /**
     * Toggles the pin flag of the entry.
     *
     * Requirements: 15.5
     */
    fun togglePin(entryId: Long) {
        viewModelScope.launch {
            repository.togglePin(entryId)
        }
    }

    /**
     * Moves the entry to a different category.
     *
     * Requirements: 15.4
     */
    fun moveCategory(entryId: Long, categoryId: Long) {
        viewModelScope.launch {
            repository.moveCategory(entryId, categoryId)
        }
    }

    /**
     * Records the result of an open action for [entryId].
     *
     * Requirements: 2.3
     */
    fun openEntry(entryId: Long, success: Boolean) {
        viewModelScope.launch {
            repository.recordOpen(entryId, success)
        }
    }

    /**
     * Opens [entry] in another app via `ACTION_VIEW`; the open is recorded only when
     * the Intent was dispatched (R2.3, R2.4). [viewModelScope] runs on
     * `Dispatchers.Main.immediate`, so the Intent is started on the main thread; the
     * repository moves the database write to IO.
     *
     * [activityContext] is used only for this call and is not retained.
     *
     * Requirements: 2.1, 2.2, 2.3, 2.4
     */
    fun openEntryWithApp(activityContext: Context, entry: FileEntry) {
        viewModelScope.launch {
            repository.openEntry(activityContext, entry)
        }
    }

    /**
     * Shares [entry] to another app via `ACTION_SEND` with a read URI grant.
     *
     * Requirements: 16.3
     */
    fun shareEntry(activityContext: Context, entry: FileEntry) {
        repository.shareEntry(activityContext, entry)
    }

    /**
     * Probes all entries for broken links and refreshes the broken flag in the DB.
     * Call this when the app resumes from background.
     *
     * Requirements: 4.1
     */
    fun refreshBrokenLinks() {
        viewModelScope.launch {
            repository.checkBrokenLinks()
        }
    }

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    companion object {
        /** Swatch and icon for a category created inline from the add-files chooser;
         *  the user can change both later in category management. */
        const val DEFAULT_NEW_CATEGORY_SWATCH = 0
        const val DEFAULT_NEW_CATEGORY_ICON = CategoryIconKeys.BELAJAR
    }

    class Factory(private val repository: Repository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass == CatalogViewModel::class.java)
            return CatalogViewModel(repository) as T
        }
    }
}
