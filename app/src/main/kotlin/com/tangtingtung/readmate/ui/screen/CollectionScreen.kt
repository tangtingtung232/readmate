package com.tangtingtung.readmate.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import com.tangtingtung.readmate.domain.CategoryDelete
import com.tangtingtung.readmate.domain.EmptyState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tangtingtung.readmate.domain.CatalogQuery
import com.tangtingtung.readmate.domain.CoverSelector
import com.tangtingtung.readmate.domain.TitleDisplay
import com.tangtingtung.readmate.domain.backupDrawableFor
import com.tangtingtung.readmate.domain.backupDrawableForEmptyCategory
import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.domain.model.SortOrder
import com.tangtingtung.readmate.domain.model.TypeFilter
import com.tangtingtung.readmate.ui.menu.FileMenuAction
import com.tangtingtung.readmate.ui.menu.FileMenuButton
import com.tangtingtung.readmate.ui.menu.FileMenuHost
import com.tangtingtung.readmate.ui.dialog.CategoryDeleteConfirmDialog
import com.tangtingtung.readmate.ui.dialog.CategoryEditDialog
import com.tangtingtung.readmate.ui.component.SpineRibbon
import com.tangtingtung.readmate.ui.component.spineRibbonColor
import com.tangtingtung.readmate.ui.theme.CardCornerRadius
import com.tangtingtung.readmate.ui.theme.CategoryTint
import com.tangtingtung.readmate.ui.theme.HairlineBorder
import com.tangtingtung.readmate.ui.theme.ReadMateTextStyles
import com.tangtingtung.readmate.ui.theme.ReadMateTheme
import com.tangtingtung.readmate.ui.util.rememberGridColumnCount
import com.tangtingtung.readmate.ui.viewmodel.CatalogViewModel
import com.tangtingtung.readmate.ui.viewmodel.CategoryViewModel
import com.tangtingtung.readmate.ui.util.LocaleFormat
import com.tangtingtung.readmate.ui.util.categoryDisplayName
import com.tangtingtung.readmate.ui.util.currentAppLocale
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.tangtingtung.readmate.R
import java.io.File

/**
 * Collection screen — all File Entries with Grid/List toggle, type/status filters,
 * and sort. Optionally filtered to a single category when [categoryId] is non-null.
 *
 * When [categoryId] is non-null, a [CategoryCoverHeader] is shown at the top of the
 * list, resolved by [CoverSelector.categoryCover] (Req 24.6, 24.7, 9.1–9.4).
 *
 * Requirements: 14.1, 14.2, 14.3, 18.7, 18.13, 24.6, 24.7
 */
@Composable
fun CollectionScreen(
    catalogViewModel: CatalogViewModel,
    categoryViewModel: CategoryViewModel,
    onAddFile: () -> Unit,
    onEntryClick: (Long) -> Unit,
    onBackPress: (() -> Unit)? = null,
    /** When non-null, filters the view to this category only (Req 14.3). */
    categoryId: Long? = null,
    /** When true, shows only favorite entries (Favorites tab, Req 17 / task 19). */
    favoritesOnly: Boolean = false,
    /** Fixed screen title used in place of the search bar (e.g. "Favorites"). */
    screenTitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val allEntries by catalogViewModel.filteredEntries.collectAsStateWithLifecycle()
    val catalogEntries by catalogViewModel.entries.collectAsStateWithLifecycle()
    val searchQuery by catalogViewModel.searchQuery.collectAsStateWithLifecycle()
    val typeFilter by catalogViewModel.typeFilter.collectAsStateWithLifecycle()
    val statusFilter by catalogViewModel.statusFilter.collectAsStateWithLifecycle()
    val sortOrder by catalogViewModel.sortOrder.collectAsStateWithLifecycle()
    val isGridView by catalogViewModel.isGridView.collectAsStateWithLifecycle()
    val categoriesWithCounts by categoryViewModel.categoriesWithCounts.collectAsStateWithLifecycle()
    val coverRevisions by categoryViewModel.coverRevisions.collectAsStateWithLifecycle()
    val swatches = ReadMateTheme.categorySwatches
    val isDark = isSystemInDarkTheme()

    // When categoryId is set, resolve category name and filter entries.
    val category: Category? = if (categoryId != null) {
        categoriesWithCounts.firstOrNull { it.first.id == categoryId }?.first
    } else null

    // Resolve the category cover for the CategoryCoverHeader when in category view.
    // Uses CoverSelector.categoryCover: Custom → Automatic → Backup (Req 9.1–9.4).
    val categoryEntries: List<FileEntry> = if (categoryId != null) {
        allEntries.filter { it.categoryId == categoryId }
    } else emptyList()
    val categoryCover: CardImage? = if (categoryId != null && category != null) {
        CoverSelector.categoryCover(category.customCoverPath, categoryEntries)
    } else null
    val categorySwatch: Color = if (category != null) {
        swatches.getOrElse(category.colorSwatch) { swatches.first() }
    } else swatches.first()

    // Apply category filter on top of the already filtered/sorted list when in category view.
    val categoryFiltered: List<FileEntry> = if (categoryId != null) {
        CatalogQuery.filterByCategory(allEntries, categoryId)
    } else {
        allEntries
    }
    val displayEntries: List<FileEntry> =
        if (favoritesOnly) categoryFiltered.filter { it.isFavorite } else categoryFiltered
    // Unfiltered scope size, so the empty state names the real cause (Req 18.9):
    // an empty category/favorites list is not reported as "no results".
    val scopeCount: Int = catalogEntries.count { entry ->
        (categoryId == null || entry.categoryId == categoryId) &&
            (!favoritesOnly || entry.isFavorite)
    }
    val emptyState: EmptyState? = EmptyState.decide(
        visibleCount    = displayEntries.size,
        catalogCount    = catalogEntries.size,
        scopeCount      = scopeCount,
        isCategoryView  = categoryId != null,
        isFavoritesView = favoritesOnly,
        query           = searchQuery,
    )
    val categoryTitle: String? = category?.let { categoryDisplayName(it) }
    val titleText: String? = screenTitle ?: categoryTitle

    // Category id → swatch color lookup for cards
    val categoryColorMap: Map<Long, Color> = categoriesWithCounts.associate { (cat, _) ->
        cat.id to swatches.getOrElse(cat.colorSwatch) { swatches.first() }
    }

    // Category id → isUncategorized lookup (for SpineRibbon outline color)
    val categoryUncategorizedMap: Map<Long, Boolean> = categoriesWithCounts.associate { (cat, _) ->
        cat.id to (cat.id == Category.UNCATEGORIZED_ID)
    }

    // Category id → name lookup for cards
    // (user names are shown as entered; only the reserved Uncategorized row is localized, Req 5.6)
    val categoryNameMap: Map<Long, String> = categoriesWithCounts.associate { (cat, _) ->
        cat.id to categoryDisplayName(cat)
    }

    // ── Dialog state for category edit/delete (Req 38.1–38.6) ────────────────
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Determine whether the current category is user-managed (not Uncategorized).
    val isUserManaged: Boolean = category != null &&
        CategoryDelete.isUserManaged(category.id, Category.UNCATEGORIZED_ID)

    // Count of entries in the current category (needed for delete-confirmation decision).
    val categoryEntryCount: Int = if (categoryId != null) {
        categoriesWithCounts.firstOrNull { it.first.id == categoryId }?.second ?: 0
    } else 0

    // Show edit dialog
    if (showEditDialog && category != null) {
        val otherNames = categoriesWithCounts
            .map { it.first }
            .filter { it.id != category.id }
            .map { categoryDisplayName(it) }
        // key() resets the dialog's saved state when a different category is viewed (Req 38.2).
        androidx.compose.runtime.key(category.id) {
            CategoryEditDialog(
                titleRes       = R.string.category_edit_title,
                confirmRes     = R.string.action_save,
                // Prefill with the Displayed Name so a Default Category that is not
                // User-owned edits from its localized name (Req 21.9, 21.10).
                initialName    = categoryDisplayName(category),
                initialSwatch  = category.colorSwatch,
                initialIconKey = category.iconKey,
                otherNames     = otherNames,
                onConfirm      = { name, swatch, iconKey ->
                    val accepted = categoryViewModel.renameCategory(category.id, name, swatch, iconKey)
                    if (accepted) showEditDialog = false
                    accepted
                },
                onDismiss      = { showEditDialog = false },
            )
        }
    }

    // Show delete-confirmation dialog (only when non-empty; empty deletes immediately without dialog)
    if (showDeleteDialog && category != null) {
        CategoryDeleteConfirmDialog(
            categoryName = categoryDisplayName(category),
            fileCount    = categoryEntryCount,
            onConfirm    = {
                showDeleteDialog = false
                categoryViewModel.deleteCategory(category.id)
                onBackPress?.invoke()
            },
            onDismiss    = { showDeleteDialog = false },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // ── Top bar: search / title + controls ────────────────────────────────
        CollectionTopBar(
            isCategoryView  = categoryId != null || screenTitle != null,
            categoryName    = titleText,
            searchQuery     = searchQuery,
            onSearchQuery   = { catalogViewModel.setSearchQuery(it) },
            isGridView      = isGridView,
            onToggleGrid    = { catalogViewModel.toggleGridView() },
            sortOrder       = sortOrder,
            onSortOrder     = { catalogViewModel.setSortOrder(it) },
            onBackPress     = onBackPress,
            // Category overflow menu (shown only in category-contents mode, Req 38.1)
            isUserManaged   = isUserManaged,
            onChangeCover   = if (categoryId != null) {
                { uri -> categoryViewModel.setCover(categoryId, uri) }
            } else null,
            onUseCoverAuto  = if (categoryId != null) {
                { categoryViewModel.resetCover(categoryId) }
            } else null,
            onEditCategory  = if (isUserManaged) {
                { showEditDialog = true }
            } else null,
            onDeleteCategory = if (isUserManaged) {
                {
                    if (categoryEntryCount == 0) {
                        // Empty category: delete immediately without confirmation (Req 38.3)
                        categoryViewModel.deleteCategory(category!!.id)
                        onBackPress?.invoke()
                    } else {
                        // Non-empty: show confirmation dialog (Req 38.4)
                        showDeleteDialog = true
                    }
                }
            } else null,
        )

        // ── Filter chips (type + status) ──────────────────────────────────────
        FilterChipRow(
            typeFilter    = typeFilter,
            statusFilter  = statusFilter,
            onTypeFilter  = { catalogViewModel.setTypeFilter(it) },
            onStatusFilter = { catalogViewModel.setStatusFilter(it) },
        )

        // ── Category Cover Header (category contents page only, Req 24.6, 24.7) ──
        if (categoryId != null && category != null && categoryCover != null) {
            CategoryCoverHeader(
                cover       = categoryCover,
                swatchColor = categorySwatch,
                fileType    = null,
                cacheKey    = coverRevisions[categoryId],
                modifier    = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // ── Entry list / grid, with the per-file menu on every card (Req 16.4) ─
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            FileMenuHost(
                catalogViewModel = catalogViewModel,
                categories       = categoriesWithCounts.map { it.first },
                onViewDetail     = onEntryClick,
            ) { onMenuAction ->
                when {
                    emptyState != null -> {
                        EmptyCollectionState(
                            state          = emptyState,
                            categoryName   = categoryTitle,
                            onClearFilters = { catalogViewModel.clearFilters() },
                            onAddFile      = onAddFile,
                            modifier       = Modifier.fillMaxSize(),
                        )
                    }
                    isGridView -> {
                        val columns = rememberGridColumnCount()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 8.dp,
                                bottom = 24.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(displayEntries, key = { it.id }) { entry ->
                                val swatchColor = categoryColorMap[entry.categoryId]
                                    ?: swatches.first()
                                val catName = categoryNameMap[entry.categoryId] ?: ""
                                val isUncategorized = categoryUncategorizedMap[entry.categoryId] == true
                                val cover = resolveEntryCover(entry)
                                GridEntryCard(
                                    entry            = entry,
                                    cover            = cover,
                                    swatchColor      = swatchColor,
                                    categoryName     = catName,
                                    isUncategorized  = isUncategorized,
                                    onClick          = { onEntryClick(entry.id) },
                                    onMenuAction     = onMenuAction,
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 8.dp,
                                bottom = 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(displayEntries, key = { it.id }) { entry ->
                                val swatchColor = categoryColorMap[entry.categoryId]
                                    ?: swatches.first()
                                val catName = categoryNameMap[entry.categoryId] ?: ""
                                val isUncategorized = categoryUncategorizedMap[entry.categoryId] == true
                                val cover = resolveEntryCover(entry)
                                ListEntryCard(
                                    entry            = entry,
                                    cover            = cover,
                                    swatchColor      = swatchColor,
                                    categoryName     = catName,
                                    isUncategorized  = isUncategorized,
                                    onClick          = { onEntryClick(entry.id) },
                                    onMenuAction     = onMenuAction,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Top bar ───────────────────────────────────────────────────────────────────

/**
 * Search bar + Grid/List toggle + Sort button.
 *
 * In category view: shows back button + category name as title.
 * In root view: shows the frosted search bar.
 *
 * When [onChangeCover], [onUseCoverAuto], [onEditCategory], or [onDeleteCategory]
 * are non-null a MoreVert overflow menu is shown (category-contents mode only,
 * Req 38.1).
 *
 * Requirements: 14.1, 18.4, 38.1, 38.2, 38.3, 38.4, 38.5, 38.7
 */
@Composable
private fun CollectionTopBar(
    isCategoryView:   Boolean,
    categoryName:     String?,
    searchQuery:      String,
    onSearchQuery:    (String) -> Unit,
    isGridView:       Boolean,
    onToggleGrid:     () -> Unit,
    sortOrder:        SortOrder,
    onSortOrder:      (SortOrder) -> Unit,
    onBackPress:      (() -> Unit)?,
    // Category overflow menu parameters — null when not in category-contents mode
    isUserManaged:    Boolean = false,
    onChangeCover:    ((String) -> Unit)? = null,
    onUseCoverAuto:   (() -> Unit)? = null,
    onEditCategory:   (() -> Unit)? = null,
    onDeleteCategory: (() -> Unit)? = null,
    modifier:         Modifier = Modifier,
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }

    // SAF image picker for "Change cover image" (Req 9.3).
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onChangeCover?.invoke(uri.toString())
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (isCategoryView && categoryName != null) {
            // Category view: title bar with back button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
            ) {
                if (onBackPress != null) {
                    IconButton(
                        onClick  = onBackPress,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector        = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint               = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Text(
                    text     = categoryName,
                    style    = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color    = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                // Grid/List toggle
                GridListToggleButton(
                    isGridView  = isGridView,
                    onToggle    = onToggleGrid,
                )
                // Sort button
                Box {
                    SortButton(onClick = { showSortMenu = true }, sortOrder = sortOrder)
                    SortDropdownMenu(
                        expanded  = showSortMenu,
                        onDismiss = { showSortMenu = false },
                        current   = sortOrder,
                        onSelect  = { onSortOrder(it); showSortMenu = false },
                    )
                }
                // ── Category overflow menu (Req 38.1) ─────────────────────────
                if (onChangeCover != null || onUseCoverAuto != null) {
                    Box {
                        IconButton(
                            onClick  = { showCategoryMenu = true },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector        = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.category_menu),
                                tint               = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        DropdownMenu(
                            expanded         = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false },
                        ) {
                            // "Change cover image" (Req 24.7, 38.1)
                            DropdownMenuItem(
                                text    = { Text(stringResource(R.string.category_action_change_cover)) },
                                onClick = {
                                    showCategoryMenu = false
                                    pickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            )
                            // "Use automatic cover" (Req 9.4, 38.1)
                            DropdownMenuItem(
                                text    = { Text(stringResource(R.string.category_action_auto_cover)) },
                                onClick = {
                                    showCategoryMenu = false
                                    onUseCoverAuto?.invoke()
                                },
                            )
                            // Edit and Delete — user-managed categories only (Req 38.1, 38.7)
                            if (isUserManaged) {
                                HorizontalDivider()
                                // "Edit category" (Req 38.2)
                                DropdownMenuItem(
                                    text    = { Text(stringResource(R.string.action_edit_category)) },
                                    onClick = {
                                        showCategoryMenu = false
                                        onEditCategory?.invoke()
                                    },
                                )
                                // "Delete category" (Req 38.3, 38.4, 38.5, 38.6)
                                DropdownMenuItem(
                                    text    = { Text(stringResource(R.string.action_delete_category)) },
                                    onClick = {
                                        showCategoryMenu = false
                                        onDeleteCategory?.invoke()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Root collection: search bar row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            ) {
                // Frosted search bar (Req 18.4)
                OutlinedTextField(
                    value         = searchQuery,
                    onValueChange = onSearchQuery,
                    placeholder   = {
                        Text(
                            text  = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector        = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.action_search),
                            tint               = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    singleLine = true,
                    shape  = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor      = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor    = Color.Transparent,
                        focusedContainerColor   = MaterialTheme.colorScheme.surface.copy(alpha = 0.0f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.0f),
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier  = Modifier
                        .weight(1f)
                        .height(56.dp),
                )
                // Grid/List toggle
                GridListToggleButton(
                    isGridView  = isGridView,
                    onToggle    = onToggleGrid,
                )
                // Sort button
                Box {
                    SortButton(onClick = { showSortMenu = true }, sortOrder = sortOrder)
                    SortDropdownMenu(
                        expanded  = showSortMenu,
                        onDismiss = { showSortMenu = false },
                        current   = sortOrder,
                        onSelect  = { onSortOrder(it); showSortMenu = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun GridListToggleButton(
    isGridView: Boolean,
    onToggle:   () -> Unit,
    modifier:   Modifier = Modifier,
) {
    IconButton(
        onClick  = onToggle,
        modifier = modifier.size(48.dp),
    ) {
        Icon(
            imageVector = if (isGridView) Icons.AutoMirrored.Filled.List
                          else Icons.Filled.Menu,
            contentDescription = stringResource(if (isGridView) R.string.view_switch_list else R.string.view_switch_grid),
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SortButton(
    onClick:   () -> Unit,
    sortOrder: SortOrder,
    modifier:  Modifier = Modifier,
) {
    IconButton(
        onClick  = onClick,
        modifier = modifier.size(48.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector        = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.action_sort),
                tint               = MaterialTheme.colorScheme.onSurface,
                modifier           = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SortDropdownMenu(
    expanded:  Boolean,
    onDismiss: () -> Unit,
    current:   SortOrder,
    onSelect:  (SortOrder) -> Unit,
) {
    DropdownMenu(
        expanded        = expanded,
        onDismissRequest = onDismiss,
    ) {
        sortOptions.forEach { (order, label) ->
            DropdownMenuItem(
                text = {
                    Text(
                        text  = stringResource(label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (order == current)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (order == current) FontWeight.SemiBold else null,
                    )
                },
                onClick = { onSelect(order) },
            )
        }
    }
}

private val sortOptions = listOf(
    SortOrder.NAME_ASC       to R.string.sort_name_asc,
    SortOrder.RECENTLY_ADDED to R.string.sort_recently_added,
    SortOrder.LAST_OPENED    to R.string.sort_last_opened,
    SortOrder.MOST_OPENED    to R.string.sort_most_opened,
)

// ── Filter chip row ───────────────────────────────────────────────────────────

/**
 * Horizontal scrollable row of solid filter chips for type and status filters.
 *
 * Chips are always solid (Req 18.4). Touch target ≥ 48 dp (Req 18.11).
 *
 * Requirements: 14.5, 14.6
 */
@Composable
private fun FilterChipRow(
    typeFilter:    TypeFilter,
    statusFilter:  ReadStatus?,
    onTypeFilter:  (TypeFilter) -> Unit,
    onStatusFilter: (ReadStatus?) -> Unit,
    modifier:      Modifier = Modifier,
) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // ── Type filters ──────────────────────────────────────────────────
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.filter_all),
                selected = typeFilter == TypeFilter.ALL,
                onClick  = { onTypeFilter(TypeFilter.ALL) },
            )
        }
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.type_pdf),
                selected = typeFilter == TypeFilter.PDF,
                onClick  = { onTypeFilter(TypeFilter.PDF) },
            )
        }
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.filter_documents),
                selected = typeFilter == TypeFilter.DOCUMENTS,
                onClick  = { onTypeFilter(TypeFilter.DOCUMENTS) },
            )
        }
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.type_video),
                selected = typeFilter == TypeFilter.VIDEO,
                onClick  = { onTypeFilter(TypeFilter.VIDEO) },
            )
        }
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.type_audio),
                selected = typeFilter == TypeFilter.AUDIO,
                onClick  = { onTypeFilter(TypeFilter.AUDIO) },
            )
        }

        // ── Divider ───────────────────────────────────────────────────────
        item {
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            )
        }

        // ── Status filters ────────────────────────────────────────────────
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.filter_all_status),
                selected = statusFilter == null,
                onClick  = { onStatusFilter(null) },
            )
        }
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.status_unread),
                selected = statusFilter == ReadStatus.UNREAD,
                onClick  = { onStatusFilter(ReadStatus.UNREAD) },
            )
        }
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.status_reading),
                selected = statusFilter == ReadStatus.READING,
                onClick  = { onStatusFilter(ReadStatus.READING) },
            )
        }
        item {
            CollectionFilterChip(
                label    = stringResource(R.string.status_finished),
                selected = statusFilter == ReadStatus.FINISHED,
                onClick  = { onStatusFilter(ReadStatus.FINISHED) },
            )
        }
    }
}

@Composable
private fun CollectionFilterChip(
    label:    String,
    selected: Boolean,
    onClick:  () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick  = onClick,
        label    = {
            Text(
                text  = label,
                style = MaterialTheme.typography.labelMedium,
            )
        },
        // Solid chip (Req 18.4)
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor    = MaterialTheme.colorScheme.primary,
            selectedLabelColor        = MaterialTheme.colorScheme.onPrimary,
            containerColor            = MaterialTheme.colorScheme.surface,
            labelColor                = MaterialTheme.colorScheme.onSurface,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled         = true,
            selected        = selected,
            borderColor     = MaterialTheme.colorScheme.outline,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = modifier.height(48.dp),
    )
}

// ── Grid entry card ───────────────────────────────────────────────────────────

/**
 * Grid-layout card for a File Entry.
 *
 * Shows:
 * - SpineRibbon on the left edge in the category swatch color (Req 26.2)
 * - Thumbnail or book-spine ribbon (Req 18.13, 26.1)
 * - Broken-link overlay when broken (Req 14.2, 4.1)
 * - Favorite / Pin markers (Req 14.2)
 * - Title in FileCardTitle style (Req 26.3, 26.4, 26.5)
 * - Category name
 * - File size
 * - Read status as icon + text (Req 18.7)
 * - 12 dp corner radius and Hairline Border (Req 27.1, 27.2)
 *
 * When [onMenuAction] is null the per-file menu button is hidden entirely —
 * no dead button is rendered (Steering 2 Option A).
 *
 * Requirements: 14.2, 18.7, 18.13, 26.1, 26.2, 26.3, 26.4, 26.5, 27.1, 27.2
 */
@Composable
internal fun GridEntryCard(
    entry:           FileEntry,
    cover:           CardImage,
    swatchColor:     Color,
    categoryName:    String,
    isUncategorized: Boolean,
    onClick:         () -> Unit,
    onMenuAction:    ((FileEntry, FileMenuAction) -> Unit)?,
    modifier:        Modifier = Modifier,
) {
    val ribbonColor = spineRibbonColor(swatchColor, isUncategorized)

    Card(
        shape  = RoundedCornerShape(CardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = HairlineBorder(),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        // The SpineRibbon sits inside the card clipped by the card shape, so the
        // top-left and bottom-left corners round together with the card (Req 26.2).
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // ── 4 dp spine ribbon on the left edge (Req 26.2) ────────────────
            SpineRibbon(color = ribbonColor)

            Column {
                // Cover / thumbnail area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(topEnd = CardCornerRadius)),
                ) {
                    CardCoverImage(
                        cover       = cover,
                        swatchColor = swatchColor,
                        fileType    = entry.fileType,
                        brokenLink  = entry.broken,
                        modifier    = Modifier.fillMaxSize(),
                    )
                    // Markers in top-right corner
                    EntryMarkers(
                        isFavorite = entry.isFavorite,
                        isPinned   = entry.isPinned,
                        modifier   = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    )
                    // Broken-link overlay (Req 4.1, 14.2)
                    if (entry.broken) {
                        BrokenLinkOverlay(modifier = Modifier.align(Alignment.BottomCenter))
                    }
                }

                // Metadata
                Column(
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        // FileCardTitle: 14sp Medium, LineBreak.Paragraph, Hyphens.None (Req 26.4, 26.5, 33.1–33.4)
                        // TitleDisplay.titleForCard inserts U+200B after hyphens; stored title is unchanged (Req 33.3).
                        Text(
                            text     = TitleDisplay.titleForCard(entry.title),
                            style    = ReadMateTextStyles.FileCardTitle,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color    = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(top = 4.dp),
                        )
                        // Per-file menu (Req 16.4); 48 dp touch target.
                        // Hidden when onMenuAction is null (Steering 2 Option A — no dead button).
                        if (onMenuAction != null) {
                            FileMenuButton(entry = entry, onAction = onMenuAction)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text     = categoryName,
                        style    = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text  = formatFileSize(entry.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    // Read status — icon + text (Req 18.7)
                    ReadStatusBadge(status = entry.readStatus)
                }
            }
        }
    }
}

// ── List entry card ───────────────────────────────────────────────────────────

/**
 * List-layout card for a File Entry (single-column, Req 18.8).
 *
 * SpineRibbon is on the leftmost edge (Req 26.2). Title uses FileCardTitle
 * (14sp Medium, Req 26.3, 26.4, 26.5). Card has 12 dp radius and Hairline
 * Border (Req 27.1, 27.2).
 *
 * When [onMenuAction] is null the per-file menu button is hidden entirely —
 * no dead button is rendered (Steering 2 Option A).
 *
 * Requirements: 14.2, 18.7, 18.13, 26.1, 26.2, 26.3, 26.4, 26.5, 27.1, 27.2
 */
@Composable
internal fun ListEntryCard(
    entry:           FileEntry,
    cover:           CardImage,
    swatchColor:     Color,
    categoryName:    String,
    isUncategorized: Boolean,
    onClick:         () -> Unit,
    onMenuAction:    ((FileEntry, FileMenuAction) -> Unit)?,
    modifier:        Modifier = Modifier,
) {
    val ribbonColor = spineRibbonColor(swatchColor, isUncategorized)

    Card(
        shape  = RoundedCornerShape(CardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = HairlineBorder(),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // ── 4 dp spine ribbon on the leftmost edge (Req 26.2) ────────────
            SpineRibbon(color = ribbonColor)

            // Thumbnail / book-spine ribbon (Req 18.13)
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(0.dp)),
            ) {
                CardCoverImage(
                    cover       = cover,
                    swatchColor = swatchColor,
                    fileType    = entry.fileType,
                    brokenLink  = entry.broken,
                    modifier    = Modifier.fillMaxSize(),
                )
                // Broken-link overlay icon
                if (entry.broken) {
                    Icon(
                        imageVector        = Icons.Filled.Warning,
                        contentDescription = stringResource(R.string.broken_link),
                        tint               = MaterialTheme.colorScheme.error,
                        modifier           = Modifier
                            .size(20.dp)
                            .align(Alignment.BottomEnd)
                            .padding(2.dp),
                    )
                }
            }

            // Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Title row + markers
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // FileCardTitle: 14sp Medium, LineBreak.Paragraph, Hyphens.None (Req 26.4, 26.5, 33.1–33.4)
                    // TitleDisplay.titleForCard inserts U+200B after hyphens; stored title is unchanged (Req 33.3).
                    Text(
                        text     = TitleDisplay.titleForCard(entry.title),
                        style    = ReadMateTextStyles.FileCardTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color    = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    EntryMarkers(
                        isFavorite = entry.isFavorite,
                        isPinned   = entry.isPinned,
                        modifier   = Modifier.padding(start = 4.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                // Category + size on one line
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text     = categoryName,
                        style    = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color    = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text  = formatFileSize(entry.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Broken label or read status (icon + text, Req 18.7)
                if (entry.broken) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector        = Icons.Filled.Warning,
                            contentDescription = null,
                            tint               = MaterialTheme.colorScheme.error,
                            modifier           = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text  = stringResource(R.string.file_not_found),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    ReadStatusBadge(status = entry.readStatus)
                }
            }

            // Per-file menu (Req 16.4); 48 dp touch target.
            // Hidden when onMenuAction is null (Steering 2 Option A — no dead button).
            if (onMenuAction != null) {
                FileMenuButton(
                    entry    = entry,
                    onAction = onMenuAction,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
        }
    }
}

// ── Entry markers (favorite / pin) ────────────────────────────────────────────

/**
 * Small icon markers for favorite and pin state.
 *
 * Uses a solid background pill so icons remain readable on all covers.
 * Icon-only markers are supplemented by the read-status text below (Req 18.7).
 *
 * Requirements: 14.2
 */
@Composable
private fun EntryMarkers(
    isFavorite: Boolean,
    isPinned:   Boolean,
    modifier:   Modifier = Modifier,
) {
    if (!isFavorite && !isPinned) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isPinned) {
            Icon(
                imageVector        = Icons.Filled.Star,
                contentDescription = stringResource(R.string.marker_pinned),
                tint               = MaterialTheme.colorScheme.primary,
                modifier           = Modifier.size(14.dp),
            )
        }
        if (isFavorite) {
            Icon(
                imageVector        = Icons.Filled.Favorite,
                contentDescription = stringResource(R.string.action_favorite),
                tint               = MaterialTheme.colorScheme.secondary,
                modifier           = Modifier.size(14.dp),
            )
        }
    }
}

// ── Broken-link overlay ───────────────────────────────────────────────────────

/**
 * Overlay shown on the bottom of a card image when the file is a broken link.
 *
 * Shows broken-chain icon and "File not found" label (Req 4.1, 14.2).
 *
 * Requirements: 14.2, 4.1
 */
@Composable
private fun BrokenLinkOverlay(
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
            .padding(vertical = 4.dp, horizontal = 8.dp),
    ) {
        Icon(
            imageVector        = Icons.Filled.Warning,
            contentDescription = null,
            tint               = MaterialTheme.colorScheme.onError,
            modifier           = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text  = stringResource(R.string.file_not_found),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onError,
        )
    }
}

// ── Read status badge ─────────────────────────────────────────────────────────

/**
 * Read status rendered as an icon plus text — never color alone (Req 18.7).
 *
 * - UNREAD   → circle outline icon + "Unread"
 * - READING  → open book icon + "Reading"
 * - FINISHED → check-circle icon + "Finished"
 *
 * Requirements: 18.7
 */
@Composable
fun ReadStatusBadge(
    status:   ReadStatus,
    modifier: Modifier = Modifier,
) {
    val (icon, label, tint) = when (status) {
        ReadStatus.UNREAD   -> Triple(
            Icons.Filled.Info,
            stringResource(R.string.status_unread),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ReadStatus.READING  -> Triple(
            Icons.Filled.PlayArrow,
            stringResource(R.string.status_reading),
            MaterialTheme.colorScheme.secondary,
        )
        ReadStatus.FINISHED -> Triple(
            Icons.Filled.CheckCircle,
            stringResource(R.string.status_finished),
            MaterialTheme.colorScheme.primary,
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier          = modifier,
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = null,
            tint               = tint,
            modifier           = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text  = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

// ── Empty collection state ────────────────────────────────────────────────────

/**
 * Empty state shown when the visible list has no entries. The [state] is decided by
 * [EmptyState.decide], so it names the real cause (Req 18.9). Scrolls when the
 * window is short (landscape, large font) so the action stays reachable.
 *
 * Requirements: 18.9
 */
@Composable
private fun EmptyCollectionState(
    state:          EmptyState,
    categoryName:   String?,
    onClearFilters: () -> Unit,
    onAddFile:      () -> Unit,
    modifier:       Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val minHeight = maxHeight
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            EmptyStateContent(
                state          = state,
                categoryName   = categoryName,
                onAddFile      = onAddFile,
                onClearFilters = onClearFilters,
                modifier       = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight),
            )
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

/**
 * Resolves the [CardImage] for a [FileEntry] using its own thumbnail path.
 * Falls back to [CardImage.Backup] for the entry's file type.
 *
 * The category custom cover is only relevant in the category grid on the Home
 * screen; individual file cards always show the entry's own thumbnail.
 */
private fun resolveEntryCover(entry: FileEntry): CardImage =
    if (entry.thumbnailPath != null) {
        CardImage.Original(entry.thumbnailPath)
    } else {
        CardImage.Backup(entry.fileType)
    }

/**
 * Formats a byte count as a size string (KB / MB / GB) using the decimal
 * separator of the applied language (Req 5.5). Returns "—" when [bytes] is null.
 */
@Composable
private fun formatFileSize(bytes: Long?): String =
    LocaleFormat.formatFileSize(bytes, currentAppLocale()) ?: "—"

// ── Category cover header ─────────────────────────────────────────────────────

/**
 * Cover header shown at the top of the category contents page.
 *
 * Shows a 160 dp tall, 12 dp-radius cover resolved by [CoverSelector.categoryCover]:
 * - Custom Cover (user-chosen image stored in internal storage)
 * - Automatic Cover (first entry's thumbnail)
 * - Fallback: category-colored book-spine ribbon (temporary cover, Req 9.2)
 *
 * Requirements: 24.6, 24.7, 9.1, 9.2, 9.3, 9.4
 */
@Composable
fun CategoryCoverHeader(
    cover:       CardImage,
    swatchColor: Color,
    fileType:    FileType?,
    cacheKey:    Any?,
    modifier:    Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // ── 160 dp cover image, 12 dp radius ──────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(CardCornerRadius)),
        ) {
            CategoryCoverImage(
                cover       = cover,
                swatchColor = swatchColor,
                fileType    = fileType,
                cacheKey    = cacheKey,
                modifier    = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Renders the category cover image following Custom → Original → fallback Book-Spine Ribbon.
 *
 * Requirements: 9.1, 9.2, 9.3, 9.4
 */
@Composable
private fun CategoryCoverImage(
    cover:       CardImage,
    swatchColor: Color,
    fileType:    FileType?,
    cacheKey:    Any?,
    modifier:    Modifier = Modifier,
) {
    val context = LocalContext.current
    when (cover) {
        is CardImage.Custom -> {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(cover.path))
                    .memoryCacheKey("${cover.path}#$cacheKey")
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale       = ContentScale.Crop,
                modifier           = modifier,
                error              = painterResource(backupDrawableForEmptyCategory()),
            )
        }
        is CardImage.Original -> {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(cover.path))
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale       = ContentScale.Crop,
                modifier           = modifier,
                error              = painterResource(backupDrawableForEmptyCategory()),
            )
        }
        is CardImage.Backup -> {
            // Temporary cover: category-colored book-spine ribbon holding the
            // empty-category backup drawable (Req 9.2).
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.background(swatchColor.copy(alpha = 0.18f)),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(8.dp)
                        .fillMaxHeight()
                        .background(swatchColor),
                )
                androidx.compose.foundation.Image(
                    painter            = painterResource(backupDrawableForEmptyCategory()),
                    contentDescription = null,
                    modifier           = Modifier.size(64.dp),
                )
            }
        }
    }
}
