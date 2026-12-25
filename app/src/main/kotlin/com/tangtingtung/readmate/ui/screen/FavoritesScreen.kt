package com.tangtingtung.readmate.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.ui.viewmodel.CatalogViewModel
import com.tangtingtung.readmate.ui.viewmodel.CategoryViewModel

/**
 * Favorites tab: the Collection layout (grid/list toggle, filters, sort, cards,
 * per-file menu) restricted to entries whose favorite flag is set.
 *
 * Requirements: 12.1, 14.2, 15.5
 */
@Composable
fun FavoritesScreen(
    catalogViewModel: CatalogViewModel,
    categoryViewModel: CategoryViewModel,
    onAddFile: () -> Unit,
    onEntryClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    CollectionScreen(
        catalogViewModel  = catalogViewModel,
        categoryViewModel = categoryViewModel,
        onAddFile         = onAddFile,
        onEntryClick      = onEntryClick,
        favoritesOnly     = true,
        screenTitle       = stringResource(R.string.tab_favorites),
        modifier          = modifier,
    )
}
