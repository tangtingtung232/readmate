package com.tangtingtung.readmate.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tangtingtung.readmate.data.preferences.PreferencesStore
import com.tangtingtung.readmate.domain.PreferenceConfirm
import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the Settings screen.
 *
 * Implements the pending-selection + OK/Cancel confirm pattern for both
 * Language Preference and Theme Preference:
 *
 * 1. The user opens a setting dialog — the current committed value is shown.
 * 2. The user selects a new value — `selectLanguage`/`selectTheme` stores it
 *    as a *pending* selection but does NOT persist it yet.
 * 3. The user presses:
 *    - **OK**  → `confirmLanguage`/`confirmTheme` persists the pending value
 *                via [PreferencesStore] and clears the pending state.
 *    - **Cancel** → `cancelLanguage`/`cancelTheme` discards the pending value
 *                   with no side effects.
 *
 * A language change NEVER touches category names or File Entry titles
 * (this ViewModel does not interact with the catalog database).
 *
 * Also exposes the grid/list toggle so the Settings screen and [CatalogViewModel]
 * share the same persisted value.
 *
 * Requirements: 5.1, 5.2, 5.3, 5.6, 6.1, 6.2, 6.3, 14.1
 */
class SettingsViewModel(
    private val preferencesStore: PreferencesStore,
) : ViewModel() {

    // -------------------------------------------------------------------------
    // Committed preferences — mirrored from DataStore
    // -------------------------------------------------------------------------

    /**
     * The currently persisted [AppLanguage]. Reflects the last OK-confirmed value.
     * Defaults to [AppLanguage.ENGLISH] until the first emission from DataStore.
     */
    val currentLanguage: StateFlow<AppLanguage> = preferencesStore.language
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PreferencesStore.DEFAULT_LANGUAGE,
        )

    /**
     * The currently persisted [AppTheme]. Reflects the last OK-confirmed value.
     * Defaults to [AppTheme.FOLLOW_SYSTEM] until the first emission from DataStore.
     */
    val currentTheme: StateFlow<AppTheme> = preferencesStore.theme
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PreferencesStore.DEFAULT_THEME,
        )

    // -------------------------------------------------------------------------
    // Pending (uncommitted) selections
    // -------------------------------------------------------------------------

    private val _pendingLanguage = MutableStateFlow<AppLanguage?>(null)

    /**
     * The language the user has selected in the dialog but not yet confirmed.
     * `null` means no pending selection (dialog is closed or user hasn't touched
     * the control).
     */
    val pendingLanguage: StateFlow<AppLanguage?> = _pendingLanguage.asStateFlow()

    private val _pendingTheme = MutableStateFlow<AppTheme?>(null)

    /**
     * The theme the user has selected in the dialog but not yet confirmed.
     * `null` means no pending selection.
     */
    val pendingTheme: StateFlow<AppTheme?> = _pendingTheme.asStateFlow()

    // -------------------------------------------------------------------------
    // Language actions
    // -------------------------------------------------------------------------

    /**
     * Stores [lang] as the pending language selection without persisting it.
     * Call this when the user taps a language option in the dialog.
     */
    fun selectLanguage(lang: AppLanguage) {
        _pendingLanguage.value = lang
    }

    /**
     * Applies the pending language (OK pressed): persists it via [PreferencesStore]
     * and clears the pending state. If there is no pending selection, does nothing.
     *
     * Language changes NEVER alter user category names or File Entry titles.
     */
    fun confirmLanguage() {
        val candidate = _pendingLanguage.value ?: return
        viewModelScope.launch {
            val committed = PreferenceConfirm.apply(
                previous = currentLanguage.value,
                candidate = candidate,
                confirmed = true,
            )
            preferencesStore.setLanguage(committed)
            _pendingLanguage.value = null
        }
    }

    /**
     * Discards the pending language selection (Cancel pressed) without persisting.
     * The committed value in [currentLanguage] is left unchanged.
     */
    fun cancelLanguage() {
        _pendingLanguage.value = null
    }

    // -------------------------------------------------------------------------
    // Theme actions
    // -------------------------------------------------------------------------

    /**
     * Stores [theme] as the pending theme selection without persisting it.
     * Call this when the user taps a theme option in the dialog.
     */
    fun selectTheme(theme: AppTheme) {
        _pendingTheme.value = theme
    }

    /**
     * Applies the pending theme (OK pressed): persists it via [PreferencesStore]
     * and clears the pending state. If there is no pending selection, does nothing.
     */
    fun confirmTheme() {
        val candidate = _pendingTheme.value ?: return
        viewModelScope.launch {
            val committed = PreferenceConfirm.apply(
                previous = currentTheme.value,
                candidate = candidate,
                confirmed = true,
            )
            preferencesStore.setTheme(committed)
            _pendingTheme.value = null
        }
    }

    /**
     * Discards the pending theme selection (Cancel pressed) without persisting.
     * The committed value in [currentTheme] is left unchanged.
     */
    fun cancelTheme() {
        _pendingTheme.value = null
    }

    // -------------------------------------------------------------------------
    // Grid/list toggle — R14.1
    // -------------------------------------------------------------------------

    /**
     * Whether the Collection screen is in grid mode (true) or list mode (false).
     * Persisted in DataStore; defaults to [PreferencesStore.DEFAULT_GRID_VIEW].
     */
    val isGridView: StateFlow<Boolean> = preferencesStore.isGridView
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PreferencesStore.DEFAULT_GRID_VIEW,
        )

    /**
     * Persists the grid/list view toggle.
     *
     * Requirements: 14.1
     */
    fun setGridListToggle(isGrid: Boolean) {
        viewModelScope.launch {
            preferencesStore.setGridView(isGrid)
        }
    }

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    /**
     * [ViewModelProvider.Factory] that constructs [SettingsViewModel] with an
     * explicit [PreferencesStore] dependency. Use this until a DI framework is
     * wired up.
     */
    class Factory(private val preferencesStore: PreferencesStore) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass == SettingsViewModel::class.java)
            return SettingsViewModel(preferencesStore) as T
        }
    }
}
