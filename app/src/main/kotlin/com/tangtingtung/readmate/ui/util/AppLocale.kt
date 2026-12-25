package com.tangtingtung.readmate.ui.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.CategoryNaming
import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.domain.model.ReadStatus
import java.util.Locale

/**
 * Applies the stored Language Preference to everything composed in [content].
 *
 * Provides a [LocalConfiguration] carrying the chosen locale and a [LocalContext]
 * whose resources resolve against it, so `stringResource`, `pluralStringResource`,
 * dialogs, and `context.getString` (Toasts, chooser titles) all use the selected
 * language. The wrapper delegates everything else to the activity, so
 * `startActivity` keeps working without `FLAG_ACTIVITY_NEW_TASK`.
 *
 * Requirements: 5.2, 5.4
 */
@Composable
fun ProvideAppLocale(language: AppLanguage, content: @Composable () -> Unit) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val locale = LocaleFormat.localeFor(language)

    val localizedConfig = remember(baseConfig, locale) {
        Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }
    val localizedContext = remember(baseContext, localizedConfig) {
        LocalizedContext(baseContext, baseContext.createConfigurationContext(localizedConfig).resources)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        content = content,
    )
}

/** Context wrapper that swaps in locale-specific [Resources] only. */
private class LocalizedContext(
    base: Context,
    private val localizedResources: Resources,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

/** Locale currently applied to the composition (follows the Language Preference). */
@Composable
@ReadOnlyComposable
fun currentAppLocale(): Locale = LocalConfiguration.current.locales[0]

/** Language Preference currently applied to the composition (Requirement 21.9). */
@Composable
@ReadOnlyComposable
fun currentAppLanguage(): AppLanguage = LocaleFormat.languageFor(currentAppLocale())

/** Localized file size, or the "Unknown" placeholder when the size is unavailable (Req 5.5). */
@Composable
fun formatFileSizeLocalized(bytes: Long?): String =
    LocaleFormat.formatFileSize(bytes, currentAppLocale()) ?: stringResource(R.string.detail_unknown)

/** Localized medium date + short time (Req 5.5). */
@Composable
fun formatDateTimeLocalized(epochMillis: Long): String =
    LocaleFormat.formatDateTime(epochMillis, currentAppLocale())

/**
 * The single Displayed-Name helper for the whole UI (task 25.8).
 *
 * Delegates to [CategoryNaming.displayName] with the Language Preference applied
 * to the composition and the localized reserved Uncategorized name:
 *  - the reserved Uncategorized row displays its localized name,
 *  - a Default Category whose name is not User-owned displays the localized
 *    default name,
 *  - every other row (user categories and renamed defaults) displays its stored
 *    name unchanged in every language.
 *
 * Requirements: 5.6, 21.9, 21.11, 21.16
 */
@Composable
fun categoryDisplayName(category: Category?): String {
    if (category == null) return ""
    return CategoryNaming.displayName(
        category = category,
        language = currentAppLanguage(),
        uncategorizedName = stringResource(R.string.category_uncategorized),
    )
}

/** String resource for a Read Status name (Req 5.4). */
@StringRes
fun readStatusLabelRes(status: ReadStatus): Int = when (status) {
    ReadStatus.UNREAD   -> R.string.status_unread
    ReadStatus.READING  -> R.string.status_reading
    ReadStatus.FINISHED -> R.string.status_finished
}
