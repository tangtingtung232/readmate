package com.tangtingtung.readmate.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.EmptyState
import com.tangtingtung.readmate.domain.backupDrawableForEmptyCategory
import com.tangtingtung.readmate.ui.theme.CardCornerRadius

/**
 * Designed empty state for list screens (Req 18.9).
 *
 * - [EmptyState.Catalog]: names the cause and offers "Add first file".
 * - [EmptyState.Category]: explains how to fill the category and offers "Add files"
 *   (the add flow preselects the open category as destination).
 * - [EmptyState.NoResults]: names the query (user content, never translated) and
 *   offers "Clear filters".
 * - [EmptyState.NoFilterMatch]: explains the filters hide everything; offers "Clear filters".
 * - [EmptyState.Favorites]: explains how to mark a favorite.
 *
 * Solid surfaces only, no gradients or glow; every action is ≥ 48 dp tall (Req 18.11).
 *
 * Requirements: 18.9, 18.11
 */
@Composable
internal fun EmptyStateContent(
    state:          EmptyState,
    onAddFile:      () -> Unit,
    onClearFilters: () -> Unit,
    modifier:       Modifier = Modifier,
    categoryName:   String? = null,
) {
    when (state) {
        EmptyState.Catalog -> EmptyStateLayout(
            illustration = { EmptyStateIcon(Icons.AutoMirrored.Filled.List) },
            title        = stringResource(R.string.empty_catalog_title),
            message      = stringResource(R.string.empty_catalog_message),
            action       = {
                EmptyStatePrimaryButton(
                    text    = stringResource(R.string.action_add_first_file),
                    onClick = onAddFile,
                )
            },
            modifier     = modifier,
        )
        EmptyState.Category -> EmptyStateLayout(
            illustration = { EmptyCategoryIllustration() },
            title        = if (categoryName != null) {
                stringResource(R.string.empty_category_named, categoryName)
            } else {
                stringResource(R.string.empty_category)
            },
            message      = stringResource(R.string.empty_category_hint),
            action       = {
                EmptyStatePrimaryButton(
                    text    = stringResource(R.string.action_add_files),
                    onClick = onAddFile,
                )
            },
            modifier     = modifier,
        )
        EmptyState.Favorites -> EmptyStateLayout(
            illustration = { EmptyStateIcon(Icons.Filled.Favorite) },
            title        = stringResource(R.string.favorites_empty_title),
            message      = stringResource(R.string.favorites_empty_message),
            action       = null,
            modifier     = modifier,
        )
        is EmptyState.NoResults -> EmptyStateLayout(
            illustration = { EmptyStateIcon(Icons.Filled.Search) },
            title        = stringResource(R.string.empty_no_results, state.query),
            message      = stringResource(R.string.empty_no_results_hint),
            action       = { ClearFiltersButton(onClick = onClearFilters) },
            modifier     = modifier,
        )
        EmptyState.NoFilterMatch -> EmptyStateLayout(
            illustration = { EmptyStateIcon(Icons.Filled.Search) },
            title        = stringResource(R.string.empty_no_filter_match),
            message      = stringResource(R.string.empty_no_filter_match_hint),
            action       = { ClearFiltersButton(onClick = onClearFilters) },
            modifier     = modifier,
        )
    }
}

@Composable
private fun EmptyStateLayout(
    illustration: @Composable () -> Unit,
    title:        String,
    message:      String,
    action:       (@Composable () -> Unit)?,
    modifier:     Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        modifier = modifier.padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        illustration()
        Text(
            text      = title,
            style     = MaterialTheme.typography.titleMedium,
            color     = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier  = Modifier.widthIn(max = 360.dp),
        )
        Text(
            text      = message,
            style     = MaterialTheme.typography.bodyMedium,
            color     = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier  = Modifier.widthIn(max = 360.dp),
        )
        if (action != null) {
            Spacer(Modifier.size(4.dp))
            action()
        }
    }
}

/** Icon on a solid tonal circle-ish tile (no gradient, no glow). */
@Composable
private fun EmptyStateIcon(icon: ImageVector) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(CardCornerRadius),
        modifier = Modifier.size(96.dp),
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = null,
            tint               = MaterialTheme.colorScheme.primary,
            modifier           = Modifier.padding(24.dp),
        )
    }
}

/** The built-in empty-category backup thumbnail (`cadangan-kategori`). */
@Composable
private fun EmptyCategoryIllustration() {
    Image(
        painter            = painterResource(backupDrawableForEmptyCategory()),
        contentDescription = null,
        modifier           = Modifier
            .size(112.dp)
            .clip(RoundedCornerShape(CardCornerRadius)),
    )
}

@Composable
private fun EmptyStatePrimaryButton(text: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick  = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Icon(
            imageVector        = Icons.Filled.Add,
            contentDescription = null,
            modifier           = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ClearFiltersButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick  = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Icon(
            imageVector        = Icons.Filled.Clear,
            contentDescription = null,
            modifier           = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = stringResource(R.string.action_clear_filters), style = MaterialTheme.typography.labelLarge)
    }
}
