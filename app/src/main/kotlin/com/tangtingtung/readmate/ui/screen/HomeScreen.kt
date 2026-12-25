package com.tangtingtung.readmate.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.tangtingtung.readmate.ui.screen.home.HomeHeader
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.filled.Menu
import androidx.compose.ui.res.stringResource
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.TitleDisplay
import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.EmptyState
import com.tangtingtung.readmate.ui.dialog.CategoryDeleteConfirmDialog
import com.tangtingtung.readmate.ui.dialog.CategoryEditDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tangtingtung.readmate.domain.HomeCounts
import com.tangtingtung.readmate.domain.backupDrawableFor
import com.tangtingtung.readmate.domain.backupDrawableForEmptyCategory
import com.tangtingtung.readmate.domain.drawableRes
import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.ui.component.CategoryChip
import com.tangtingtung.readmate.ui.component.CategoryChipStyle
import com.tangtingtung.readmate.ui.component.SpineRibbon
import com.tangtingtung.readmate.ui.component.spineRibbonColor
import com.tangtingtung.readmate.ui.theme.CardCornerRadius
import com.tangtingtung.readmate.ui.theme.HairlineBorder
import com.tangtingtung.readmate.ui.theme.ReadMateTextStyles
import com.tangtingtung.readmate.ui.theme.ReadMateTheme
import com.tangtingtung.readmate.ui.util.categoryDisplayName
import com.tangtingtung.readmate.ui.util.rememberGridColumnCount
import com.tangtingtung.readmate.ui.viewmodel.CatalogViewModel
import com.tangtingtung.readmate.ui.viewmodel.CategoryViewModel
import java.io.File

/**
 * Home screen.
 *
 * Sections (Requirement 13.1):
 * 1. Large search bar (frosted-glass surface, top of screen)
 * 2. Summary row: total files, currently reading, finished
 * 3. "Continue" — recently opened files (last-opened, non-null lastOpened, up to 5)
 * 4. "Recent" — most recently added files (up to 5)
 * 5. Category chips — horizontal scrollable row for quick category filter
 * 6. Category grid — 2-column (phone) / 3–4-column (tablet/landscape) with counts and covers
 * 7. Smart Collections — Unfinished (Reading), Finished, Frequently Opened
 *
 * No recommendation/popular banners (Req 13.2).
 * No QR scan (Req 13.3).
 * Empty state when catalog is empty (Req 18.9).
 *
 * Requirements: 13.1, 13.2, 13.3, 18.9
 */
@Composable
fun HomeScreen(
    catalogViewModel: CatalogViewModel,
    categoryViewModel: CategoryViewModel,
    onAddFile: () -> Unit,
    onEntryClick: (Long) -> Unit,
    onCategoryClick: (Long) -> Unit,
    onSearchCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allEntries by catalogViewModel.entries.collectAsStateWithLifecycle()
    val searchQuery by catalogViewModel.searchQuery.collectAsStateWithLifecycle()
    val categoriesWithCounts by categoryViewModel.categoriesWithCounts.collectAsStateWithLifecycle()
    val coverImages by categoryViewModel.coverImages.collectAsStateWithLifecycle()
    val swatches = ReadMateTheme.categorySwatches
    val homeViewIsGrid by catalogViewModel.homeViewIsGrid.collectAsStateWithLifecycle()

    // Derived lists for each section.
    val recentlyOpened = allEntries
        .filter { it.lastOpened != null }
        .sortedByDescending { it.lastOpened }
        .take(5)

    val recentlyAdded = allEntries
        .sortedByDescending { it.dateAdded }
        .take(5)

    // Category id → swatch color lookup for file cards on Home.
    val categoryColorMap: Map<Long, Color> = categoriesWithCounts.associate { (cat, _) ->
        cat.id to swatches.getOrElse(cat.colorSwatch) { swatches.first() }
    }
    // Category id → isUncategorized lookup (for SpineRibbon outline color).
    val categoryUncategorizedMap: Map<Long, Boolean> = categoriesWithCounts.associate { (cat, _) ->
        cat.id to (cat.id == com.tangtingtung.readmate.domain.model.Category.UNCATEGORIZED_ID)
    }

    // Smart collection counts.
    val unfinishedEntries = allEntries.filter { it.readStatus == ReadStatus.READING }
    val finishedEntries   = allEntries.filter { it.readStatus == ReadStatus.FINISHED }
    // Frequent entries for the SmartCollections list view (sorted by openCount).
    // The count passed to SmartCollectionsRow comes from HomeCounts (uncapped).
    val frequentEntries   = allEntries
        .filter { it.openCount > 0 }
        .sortedByDescending { it.openCount }

    val homeCounts = HomeCounts.of(allEntries)

    // Chip list: all categories ordered by sortedByDisplayName (ViewModel already applies
    // this order via categoriesWithCounts). Uncategorized is shown only when it holds
    // at least one file (Req 36.7); all other categories are always shown (Req 36.1).
    val chipCategories = categoriesWithCounts.filter { (cat, count) ->
        CategoryChipStyle.shouldShowChip(cat, count, Category.UNCATEGORIZED_ID)
    }

    // ── Category management dialog state (create only — edit/delete move to CollectionScreen) ──
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    val categorySection: LazyListScope.() -> Unit = {
        // ── 5a. Section header (Kategori / Categories + "+" button) ──────────
        item(key = "chip_header") {
            CategoriesHeader(
                onCreate = { showCreateDialog = true },
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp),
            )
        }
        // ── 5b. Horizontal chip row (Req 36.1, 36.2, 36.3, 36.4, 37.1, 37.2) ─
        item(key = "category_chips") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding        = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            ) {
                items(chipCategories, key = { it.first.id }) { (category, _) ->
                    CategoryChip(
                        category        = category,
                        onCategoryClick = { onCategoryClick(it.id) },
                    )
                }
            }
        }
    }

    CategoryManagementDialogs(
        categoriesWithCounts = categoriesWithCounts,
        showCreate           = showCreateDialog,
        editCategoryId       = null,
        deleteCategoryId     = null,
        categoryViewModel    = categoryViewModel,
        onCreateClosed       = { showCreateDialog = false },
        onEditClosed         = {},
        onDeleteClosed       = {},
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // The HomeHeader's search bar overhangs by 28 dp (half of 56 dp), so the
        // first real content item needs that extra top padding to clear the bar.
        contentPadding = PaddingValues(top = 28.dp, bottom = 24.dp),
    ) {
        // ── 1. Home Header (wordmark + silhouette + summary + search bar) ────
        item(key = "home_header") {
            HomeHeader(
                counts        = homeCounts,
                query         = searchQuery,
                onQueryChange = { catalogViewModel.setSearchQuery(it) },
            )
        }

        // ── Empty catalog state (Req 18.9) ───────────────────────────────────
        if (allEntries.isEmpty()) {
            item(key = "empty_state") {
                EmptyCatalogState(onAddFile = onAddFile)
            }
            // Categories can be prepared before any file is added.
            categorySection()
            return@LazyColumn
        }

        // ── 3. Continue (recently opened) ────────────────────────────────────
        if (recentlyOpened.isNotEmpty()) {
            item(key = "continue_header") {
                HomeFileSectionHeader(
                    title         = stringResource(R.string.home_continue),
                    isGridView    = homeViewIsGrid,
                    onToggleView  = { catalogViewModel.toggleHomeView() },
                    modifier      = Modifier.padding(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            homeFileSectionItems(
                entries              = recentlyOpened,
                keyPrefix            = "continue",
                isGridView           = homeViewIsGrid,
                coverImages          = coverImages,
                categoryColorMap     = categoryColorMap,
                categoryUncategorizedMap = categoryUncategorizedMap,
                categoriesWithCounts = categoriesWithCounts,
                swatches             = swatches,
                onEntryClick         = onEntryClick,
            )
        }

        // ── 4. Recent (recently added) ────────────────────────────────────────
        item(key = "recent_header") {
            if (recentlyOpened.isEmpty()) {
                // Continue is hidden — put the only toggle here so it is always visible.
                HomeFileSectionHeader(
                    title        = stringResource(R.string.home_recent),
                    isGridView   = homeViewIsGrid,
                    onToggleView = { catalogViewModel.toggleHomeView() },
                    modifier     = Modifier.padding(start = 16.dp, end = 4.dp, top = 20.dp, bottom = 4.dp),
                )
            } else {
                // Continue header already carries the toggle.
                SectionHeader(
                    title    = stringResource(R.string.home_recent),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
                )
            }
        }
        homeFileSectionItems(
            entries              = recentlyAdded,
            keyPrefix            = "recent",
            isGridView           = homeViewIsGrid,
            coverImages          = coverImages,
            categoryColorMap     = categoryColorMap,
            categoryUncategorizedMap = categoryUncategorizedMap,
            categoriesWithCounts = categoriesWithCounts,
            swatches             = swatches,
            onEntryClick         = onEntryClick,
        )

        // ── 5. Category section header + horizontal chip row ─────────────────
        categorySection()

        // ── 7. Smart Collections ──────────────────────────────────────────────
        item(key = "smart_header") {
            SectionHeader(
                title    = stringResource(R.string.home_smart_collections),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
            )
        }
        item(key = "smart_collections") {
            SmartCollectionChips(
                counts          = homeCounts,
                onUnfinished    = { onSearchCommit("reading") },
                onFinished      = { onSearchCommit("finished") },
                onFrequent      = { onSearchCommit("frequent") },
                modifier        = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

// ── Section header ────────────────────────────────────────────────────────────

@Composable
private fun SectionHeader(
    title:    String,
    modifier: Modifier = Modifier,
) {
    Text(
        text     = title,
        style    = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color    = MaterialTheme.colorScheme.onBackground,
        modifier = modifier,
    )
}

// ── Home file section header (with Grid/List toggle) ──────────────────────────

/**
 * Section header for the Continue and Recent file sections on Home.
 *
 * Shows the section title and a Grid/List toggle icon button on the right,
 * matching the visual style of the toggle on CollectionScreen.
 *
 * Requirements: 35.1, 35.4
 */
@Composable
private fun HomeFileSectionHeader(
    title:        String,
    isGridView:   Boolean,
    onToggleView: () -> Unit,
    modifier:     Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier          = modifier.fillMaxWidth(),
    ) {
        Text(
            text     = title,
            style    = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color    = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        // Grid/List toggle button — same icon logic as CollectionScreen.
        // Shows List icon when in grid mode (tap to switch to list), Menu icon otherwise.
        IconButton(
            onClick  = onToggleView,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector        = if (isGridView) Icons.AutoMirrored.Filled.List
                                     else Icons.Filled.Menu,
                contentDescription = stringResource(
                    if (isGridView) R.string.view_switch_list else R.string.view_switch_grid
                ),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

// ── Home file section items (grid or list) ────────────────────────────────────

/**
 * Adds the items for a Continue or Recent section to the outer [LazyColumn].
 *
 * Grid mode (R35.4, R35.5): 2 columns on phones, 3–4 on tablets/landscape.
 *   Each row is added as a single LazyColumn item so there is no nested lazy layout.
 *   Uses [GridEntryCard] with onMenuAction = null (no dead menu button, Steering 2).
 *
 * List mode (R35.6): one [ListEntryCard] per row, full-width, with onMenuAction = null.
 *
 * SpineRibbon is handled inside [GridEntryCard] and [ListEntryCard] (each row
 * already wraps its content in Modifier.height(IntrinsicSize.Min)).
 *
 * Requirements: 35.4, 35.5, 35.6
 */
private fun LazyListScope.homeFileSectionItems(
    entries:                 List<FileEntry>,
    keyPrefix:               String,
    isGridView:              Boolean,
    coverImages:             Map<Long, CardImage>,
    categoryColorMap:        Map<Long, Color>,
    categoryUncategorizedMap: Map<Long, Boolean>,
    categoriesWithCounts:    List<Pair<Category, Int>>,
    swatches:                List<Color>,
    onEntryClick:            (Long) -> Unit,
) {
    if (isGridView) {
        // Grid mode: collect column count inside item composable via LocalConfiguration.
        item(key = "${keyPrefix}_grid") {
            val columns = rememberGridColumnCount()
            val rows = (entries.size + columns - 1) / columns
            Column(
                modifier            = Modifier.padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (rowIndex in 0 until rows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier              = Modifier.fillMaxWidth(),
                    ) {
                        for (colIndex in 0 until columns) {
                            val itemIndex = rowIndex * columns + colIndex
                            if (itemIndex < entries.size) {
                                val entry = entries[itemIndex]
                                val cover = resolveEntryCover(entry, coverImages)
                                val swatchColor = categoryColorMap[entry.categoryId]
                                    ?: swatches.first()
                                val isUncategorized =
                                    categoryUncategorizedMap[entry.categoryId] == true
                                val catName = categoriesWithCounts
                                    .firstOrNull { it.first.id == entry.categoryId }
                                    ?.first
                                    ?.let { categoryDisplayName(it) }
                                    ?: ""
                                GridEntryCard(
                                    entry           = entry,
                                    cover           = cover,
                                    swatchColor     = swatchColor,
                                    categoryName    = catName,
                                    isUncategorized = isUncategorized,
                                    onClick         = { onEntryClick(entry.id) },
                                    onMenuAction    = null,   // no dead button (Steering 2 Option A)
                                    modifier        = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    } else {
        // List mode: one ListEntryCard per entry, full-width vertical list.
        item(key = "${keyPrefix}_list") {
            Column(
                modifier            = Modifier.padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (entry in entries) {
                    val cover = resolveEntryCover(entry, coverImages)
                    val swatchColor = categoryColorMap[entry.categoryId] ?: swatches.first()
                    val isUncategorized = categoryUncategorizedMap[entry.categoryId] == true
                    val catName = categoriesWithCounts
                        .firstOrNull { it.first.id == entry.categoryId }
                        ?.first
                        ?.let { categoryDisplayName(it) }
                        ?: ""
                    ListEntryCard(
                        entry           = entry,
                        cover           = cover,
                        swatchColor     = swatchColor,
                        categoryName    = catName,
                        isUncategorized = isUncategorized,
                        onClick         = { onEntryClick(entry.id) },
                        onMenuAction    = null,   // no dead button (Steering 2 Option A)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

// ── Horizontal file card (used in Continue and Recent) ────────────────────────

/**
 * A compact portrait-oriented card showing a file's cover, title, and type.
 * Minimum touch target ≥ 48 dp (card is 120 dp wide × ~185 dp tall).
 *
 * SpineRibbon on the left edge (Req 26.1, 26.2), FileCardTitle text style
 * (Req 26.3, 26.4, 26.5), 12 dp corner radius, and Hairline Border (Req 27.1, 27.2).
 *
 * Requirements: 14.2, 18.11, 18.13, 26.1, 26.2, 26.3, 26.4, 26.5, 27.1, 27.2
 */
@Composable
private fun HorizontalFileCard(
    entry:           FileEntry,
    cover:           CardImage,
    swatchColor:     Color,
    isUncategorized: Boolean,
    onClick:         () -> Unit,
    modifier:        Modifier = Modifier,
) {
    val ribbonColor = spineRibbonColor(swatchColor, isUncategorized)

    Card(
        shape  = RoundedCornerShape(CardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = HairlineBorder(),
        modifier = modifier
            .width(120.dp)
            .clickable(onClick = onClick),
    ) {
        // The SpineRibbon sits on the left of the entire card; it fills the
        // full card height including the image area.
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // ── 4 dp spine ribbon (Req 26.2) ──────────────────────────────
            SpineRibbon(color = ribbonColor)

            Column {
                // Cover image area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(topEnd = CardCornerRadius)),
                ) {
                    CardCoverImage(
                        cover        = cover,
                        swatchColor  = swatchColor,
                        fileType     = entry.fileType,
                        brokenLink   = entry.broken,
                        modifier     = Modifier.fillMaxSize(),
                    )
                }
                // FileCardTitle: 14sp Medium, LineBreak.Paragraph, Hyphens.None (Req 26.4, 26.5, 33.1–33.4)
                // TitleDisplay.titleForCard inserts U+200B after hyphens so Compose breaks after
                // them; the stored title is never modified (Req 33.3).
                Text(
                    text     = TitleDisplay.titleForCard(entry.title),
                    style    = ReadMateTextStyles.FileCardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color    = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

// ── Category management ───────────────────────────────────────────────────────

/**
 * "Categories" section title with a "New category" action (48 dp target).
 *
 * Requirements: 7.1, 8.3, 18.11
 */
@Composable
private fun CategoriesHeader(
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier          = modifier.fillMaxWidth(),
    ) {
        SectionHeader(
            title    = stringResource(R.string.categories_section),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onCreate) {
            Icon(
                imageVector        = Icons.Filled.Add,
                contentDescription = stringResource(R.string.add_files_new_category),
                tint               = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Hosts the create, edit, and delete-confirmation dialogs for categories.
 * Validation and persistence go through [CategoryViewModel]; duplicate checks run
 * on Displayed Names in the current Language Preference, renames persist
 * `CategoryNaming.applyEdit`, and deleting a non-empty category moves its entries
 * to Uncategorized in the repository.
 *
 * Requirements: 7.1, 7.2, 7.4, 7.5, 7.6, 7.7, 8.2, 21.10, 21.15
 */
@Composable
private fun CategoryManagementDialogs(
    categoriesWithCounts: List<Pair<Category, Int>>,
    showCreate:           Boolean,
    editCategoryId:       Long?,
    deleteCategoryId:     Long?,
    categoryViewModel:    CategoryViewModel,
    onCreateClosed:       () -> Unit,
    onEditClosed:         () -> Unit,
    onDeleteClosed:       () -> Unit,
) {
    // Displayed Names of every category in the current Language Preference;
    // they are the comparison set for duplicate checks (Req 21.15).
    val allDisplayNames = categoriesWithCounts.map { categoryDisplayName(it.first) }

    if (showCreate) {
        CategoryEditDialog(
            titleRes       = R.string.add_files_new_category,
            confirmRes     = R.string.action_create,
            initialName    = "",
            initialSwatch  = 0,
            initialIconKey = CategoryIconKeys.ALL.first(),
            otherNames     = allDisplayNames,
            onConfirm      = { name, swatch, icon ->
                categoryViewModel.createCategory(name, swatch, icon).also { ok ->
                    if (ok) onCreateClosed()
                }
            },
            onDismiss      = onCreateClosed,
        )
    }

    val editTarget = categoriesWithCounts.firstOrNull { it.first.id == editCategoryId }?.first
    if (editCategoryId != null && editTarget != null) {
        // key() resets the dialog's saved state when a different category is edited.
        key(editTarget.id) {
            CategoryEditDialog(
                titleRes       = R.string.category_edit_title,
                confirmRes     = R.string.action_save,
                // Prefill with the Displayed Name, so a Default Category that is
                // not User-owned edits from its localized name (Req 21.9, 21.10).
                initialName    = categoryDisplayName(editTarget),
                initialSwatch  = editTarget.colorSwatch,
                initialIconKey = editTarget.iconKey,
                otherNames     = categoriesWithCounts
                    .filter { it.first.id != editTarget.id }
                    .map { categoryDisplayName(it.first) },
                onConfirm      = { name, swatch, icon ->
                    categoryViewModel.renameCategory(editTarget.id, name, swatch, icon).also { ok ->
                        if (ok) onEditClosed()
                    }
                },
                onDismiss      = onEditClosed,
            )
        }
    }

    val deleteTarget = categoriesWithCounts.firstOrNull { it.first.id == deleteCategoryId }
    if (deleteCategoryId != null && deleteTarget != null) {
        val (category, count) = deleteTarget
        CategoryDeleteConfirmDialog(
            categoryName = categoryDisplayName(category),
            fileCount    = count,
            onConfirm    = {
                categoryViewModel.deleteCategory(category.id)
                onDeleteClosed()
            },
            onDismiss    = onDeleteClosed,
        )
    }
}

// ── Card cover image ──────────────────────────────────────────────────────────

/**
 * Renders the cover image for a file-entry card or category card, following the
 * Custom → Original → Backup precedence (Req 11.5).
 *
 * When no Original Thumbnail exists, a category-colored book-spine ribbon holding
 * the File-type Icon is shown (Req 18.13).
 *
 * Requirements: 11.5, 18.13
 */
@Composable
fun CardCoverImage(
    cover:       CardImage,
    swatchColor: Color,
    fileType:    FileType?,
    brokenLink:  Boolean,
    modifier:    Modifier = Modifier,
    // Changes when a Custom Cover is replaced at the same path, forcing a reload.
    cacheKey:    Any? = null,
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
                error              = painterResource(cover.drawableResOrFallback(fileType)),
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
                error              = painterResource(backupDrawableFor(fileType)),
            )
        }
        is CardImage.Backup -> {
            // Render as the category-colored book-spine ribbon with the file-type icon
            // inside (Req 18.13) — not a plain colored block.
            BookSpineRibbon(
                swatchColor = swatchColor,
                fileType    = cover.type ?: fileType,
                brokenLink  = brokenLink,
                modifier    = modifier,
            )
        }
    }
}

/**
 * Returns a fallback drawable resource id for a [CardImage.Custom] when it fails to load.
 */
private fun CardImage.Custom.drawableResOrFallback(fileType: FileType?): Int =
    backupDrawableFor(fileType)

/**
 * The category-colored book-spine ribbon that holds a file-type icon.
 * This is shown when no Original Thumbnail is available (Req 18.13).
 */
@Composable
private fun BookSpineRibbon(
    swatchColor: Color,
    fileType:    FileType?,
    brokenLink:  Boolean,
    modifier:    Modifier = Modifier,
) {
    val backupRes = if (fileType == null) {
        backupDrawableForEmptyCategory()
    } else {
        backupDrawableFor(fileType)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(swatchColor.copy(alpha = 0.18f)),
    ) {
        // Spine ribbon — a vertical strip on the left edge, colored by the category.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(6.dp)
                .fillMaxSize()
                .background(swatchColor),
        )
        // Backup thumbnail icon centered.
        androidx.compose.foundation.Image(
            painter            = painterResource(backupRes),
            contentDescription = null,
            modifier           = Modifier.size(48.dp),
        )
    }
}

// ── Smart Collection Chips ────────────────────────────────────────────────────

/**
 * One equal-height row of three 12 dp chips: Unfinished, Finished, Frequently Opened.
 *
 * Visual spec (Requirements 25.1, 25.2, 25.3, 25.5, 22.4, 27.1, 27.2):
 *  - Row uses [IntrinsicSize.Min] so all three chips share the shortest natural height.
 *  - Each chip: [Modifier.weight(1f)] + [Modifier.fillMaxHeight()] for equal size.
 *  - Solid surface fill (no glass/frosted effect, no tint).
 *  - 12 dp corner radius and Hairline Border (1 dp outlineVariant).
 *  - Shows name in `labelLarge` and count in `titleMedium`, centered — no icon box, no subtitle.
 *  - Tap routes: Unfinished → "reading", Finished → "finished", Frequent → "frequent".
 */
@Composable
private fun SmartCollectionChips(
    counts:       HomeCounts,
    onUnfinished: () -> Unit,
    onFinished:   () -> Unit,
    onFrequent:   () -> Unit,
    modifier:     Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SmartChip(
            label    = stringResource(R.string.smart_unfinished),
            count    = counts.reading,
            onClick  = onUnfinished,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        SmartChip(
            label    = stringResource(R.string.status_finished),
            count    = counts.finished,
            onClick  = onFinished,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        SmartChip(
            label    = stringResource(R.string.smart_frequent),
            count    = counts.frequent,
            onClick  = onFrequent,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

/**
 * A single smart-collection chip.
 *
 * Solid surface (not frosted), 12 dp radius, Hairline Border.
 * Content: name in [MaterialTheme.typography.labelLarge], count in
 * [MaterialTheme.typography.titleMedium], centered vertically and horizontally.
 * No icon box, no description/subtitle.
 *
 * Requirements: 25.1, 25.2, 25.3, 27.1, 27.2
 */
@Composable
private fun SmartChip(
    label:    String,
    count:    Int,
    onClick:  () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape  = RoundedCornerShape(CardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = HairlineBorder(),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            Text(
                text     = count.toString(),
                style    = MaterialTheme.typography.titleMedium,
                color    = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text     = label,
                style    = MaterialTheme.typography.labelLarge,
                color    = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ── Empty catalog state ───────────────────────────────────────────────────────

/**
 * Shown when the catalog has no entries.
 *
 * Names the cause ("Your catalog is empty") and offers "Add first file" (Req 18.9).
 *
 * Requirements: 18.9
 */
@Composable
private fun EmptyCatalogState(
    onAddFile: () -> Unit,
    modifier:  Modifier = Modifier,
) {
    // Inside the Home LazyColumn: fixed vertical breathing room instead of fillMaxSize.
    EmptyStateContent(
        state          = EmptyState.Catalog,
        onAddFile      = onAddFile,
        onClearFilters = {},
        modifier       = modifier
            .fillMaxWidth()
            .padding(top = 56.dp, bottom = 56.dp),
    )
}

// ── Private helpers ───────────────────────────────────────────────────────────

/**
 * Resolves the [CardImage] for a [FileEntry] using the category's cover map.
 * Falls back to the entry's own thumbnail, then to a [CardImage.Backup] for the
 * entry's file type.
 */
private fun resolveEntryCover(
    entry:       FileEntry,
    coverImages: Map<Long, CardImage>,
): CardImage {
    // The entry's own Original Thumbnail takes precedence over the category cover
    // in the context of a file card (the category's custom cover is for the category
    // grid, not for individual file cards).
    return if (entry.thumbnailPath != null) {
        CardImage.Original(entry.thumbnailPath)
    } else {
        CardImage.Backup(entry.fileType)
    }
}
