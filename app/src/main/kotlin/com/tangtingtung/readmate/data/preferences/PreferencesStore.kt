package com.tangtingtung.readmate.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.AppTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Persistent preference storage backed by DataStore Preferences.
 *
 * Covers:
 * - Language Preference (R5.2): stored as the enum name, applied on OK.
 * - Theme Preference (R6.2): stored as the enum name, applied on OK.
 * - Grid/List view toggle (R14.1): stored as a boolean, true = grid.
 *
 * The pending-selection + OK/Cancel confirm logic is NOT implemented here;
 * that belongs to the ViewModel layer (task 10.1). This class only reads
 * and writes the committed preferences.
 *
 * Unknown stored values (e.g. from a future migration) fall back to the
 * respective defaults rather than crashing.
 *
 * Requirements: 5.2, 6.2, 14.1
 */
class PreferencesStore(private val context: Context) {

    // DataStore is created lazily via a Context extension property delegate.
    // Using the delegate ensures a single DataStore instance per process for
    // this file name, as recommended by the DataStore docs.
    private val dataStore: DataStore<Preferences> = context.appDataStore

    // -------------------------------------------------------------------------
    // Language Preference — R5.2
    // -------------------------------------------------------------------------

    /**
     * Emits the currently stored [AppLanguage], defaulting to [AppLanguage.ENGLISH]
     * when no value has been saved yet or the stored value is unrecognizable.
     * [IOException] during read is caught and swapped for [emptyPreferences] so
     * the flow never terminates on a corrupt store.
     */
    val language: Flow<AppLanguage> = dataStore.data
        .catch { cause ->
            if (cause is IOException) emit(emptyPreferences())
            else throw cause
        }
        .map { prefs ->
            prefs[Keys.LANGUAGE]
                ?.let { name -> AppLanguage.entries.firstOrNull { it.name == name } }
                ?: DEFAULT_LANGUAGE
        }

    /** Persists [language] immediately (call only after the user confirms OK). */
    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { prefs -> prefs[Keys.LANGUAGE] = language.name }
    }

    // -------------------------------------------------------------------------
    // Theme Preference — R6.2
    // -------------------------------------------------------------------------

    /**
     * Emits the currently stored [AppTheme], defaulting to [AppTheme.FOLLOW_SYSTEM]
     * when no value has been saved yet or the stored value is unrecognizable.
     */
    val theme: Flow<AppTheme> = dataStore.data
        .catch { cause ->
            if (cause is IOException) emit(emptyPreferences())
            else throw cause
        }
        .map { prefs ->
            prefs[Keys.THEME]
                ?.let { name -> AppTheme.entries.firstOrNull { it.name == name } }
                ?: DEFAULT_THEME
        }

    /** Persists [theme] immediately (call only after the user confirms OK). */
    suspend fun setTheme(theme: AppTheme) {
        dataStore.edit { prefs -> prefs[Keys.THEME] = theme.name }
    }

    // -------------------------------------------------------------------------
    // Grid/List view toggle — R14.1
    // -------------------------------------------------------------------------

    /**
     * Emits `true` when the Collection screen should display as a grid,
     * `false` for a list. Defaults to [DEFAULT_GRID_VIEW] (grid).
     */
    val isGridView: Flow<Boolean> = dataStore.data
        .catch { cause ->
            if (cause is IOException) emit(emptyPreferences())
            else throw cause
        }
        .map { prefs -> prefs[Keys.GRID_VIEW] ?: DEFAULT_GRID_VIEW }

    /** Persists the grid/list toggle immediately. */
    suspend fun setGridView(isGrid: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.GRID_VIEW] = isGrid }
    }

    // -------------------------------------------------------------------------
    // Home Grid/List view toggle — R35.2, R35.3
    // -------------------------------------------------------------------------

    /**
     * Emits `true` when the Home screen file sections (Continue, Recent) should
     * display as a grid, `false` for a list. Stored under a separate key from the
     * Collection toggle per R35.3. Defaults to [DEFAULT_HOME_GRID_VIEW] (grid).
     */
    val homeViewIsGrid: Flow<Boolean> = dataStore.data
        .catch { cause ->
            if (cause is IOException) emit(emptyPreferences())
            else throw cause
        }
        .map { prefs -> prefs[Keys.HOME_VIEW_IS_GRID] ?: DEFAULT_HOME_GRID_VIEW }

    /** Persists the Home grid/list toggle immediately. */
    suspend fun setHomeGridView(isGrid: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.HOME_VIEW_IS_GRID] = isGrid }
    }

    // -------------------------------------------------------------------------
    // Keys and defaults
    // -------------------------------------------------------------------------

    object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val GRID_VIEW = booleanPreferencesKey("grid_view")
        val HOME_VIEW_IS_GRID = booleanPreferencesKey("home_view_is_grid")
    }

    companion object {
        val DEFAULT_LANGUAGE: AppLanguage = AppLanguage.ENGLISH
        val DEFAULT_THEME: AppTheme = AppTheme.FOLLOW_SYSTEM
        const val DEFAULT_GRID_VIEW: Boolean = true
        const val DEFAULT_HOME_GRID_VIEW: Boolean = true
    }
}

/**
 * Per-process singleton DataStore instance, created once per [Context] file name.
 *
 * Declared as a top-level extension so the delegate machinery guarantees a single
 * instance for "user_prefs" across the process lifetime, which is the pattern
 * required by `preferencesDataStore`.
 */
private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_prefs",
)
