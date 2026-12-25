package com.tangtingtung.readmate.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tangtingtung.readmate.ui.theme.AccentSkyBlue
import com.tangtingtung.readmate.ui.theme.PrimaryNavy
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.data.Repository
import com.tangtingtung.readmate.data.local.AppDatabase
import com.tangtingtung.readmate.data.preferences.PreferencesStore
import com.tangtingtung.readmate.ui.dialog.AddFilesCategoryDialog
import com.tangtingtung.readmate.ui.menu.FileMenuButton
import com.tangtingtung.readmate.ui.menu.FileMenuHost
import com.tangtingtung.readmate.ui.navigation.AppRoutes
import com.tangtingtung.readmate.ui.navigation.BottomNavItem
import com.tangtingtung.readmate.ui.navigation.NavTabStyle
import com.tangtingtung.readmate.ui.screen.CollectionScreen
import com.tangtingtung.readmate.ui.screen.FavoritesScreen
import com.tangtingtung.readmate.ui.screen.FileDetailScreen
import com.tangtingtung.readmate.ui.screen.HomeScreen
import com.tangtingtung.readmate.ui.screen.SettingsScreen
import com.tangtingtung.readmate.ui.util.DURATION_MS
import com.tangtingtung.readmate.ui.util.categoryDisplayName
import com.tangtingtung.readmate.ui.util.rememberReducedMotion
import com.tangtingtung.readmate.ui.viewmodel.CatalogViewModel
import com.tangtingtung.readmate.ui.viewmodel.CategoryViewModel
import com.tangtingtung.readmate.ui.viewmodel.SettingsViewModel

/**
 * Root composable that hosts the bottom navigation bar, the "Add file" FAB,
 * and the [NavHost] for the four top-level destinations.
 *
 * Requirements satisfied here:
 *   - 12.1  Exactly four bottom-bar tabs.
 *   - 12.2  Each tab has a text label (not icon alone).
 *   - 12.3  No Downloads or Profile tab.
 *   - 12.4  "Add file" FAB on Home and Collection only.
 *   - 18.4  Frosted-glass on bottom bar and search bar only; cards/dialogs/chips solid;
 *            elevation only on FAB and dialogs.
 *   - 18.10 Tab-switch and detail transitions 150–200 ms; honours reduced-motion.
 *   - 18.11 Touch targets ≥ 48 dp.
 *   - 18.12 No glass blobs, no pastel gradient backgrounds, no glow.
 *   - 28.1  Navigation Icons from drawable-nodpi.
 *   - 28.2  Icon size 34 dp (between 32 and 36 dp).
 */
@Composable
fun MainScaffold(
    /**
     * Launches the SAF multi-select picker (registered in the activity, Req 10.1).
     * Picked files arrive via [CatalogViewModel.onFilesPicked].
     */
    onAddFileRequest: () -> Unit = {},
) {
    val context = LocalContext.current
    val repository = remember(context) { Repository.create(context) }

    // ViewModels are scoped to the NavGraph host so they survive tab switches.
    val catalogViewModel: CatalogViewModel = viewModel(
        factory = CatalogViewModel.Factory(repository),
    )
    val categoryViewModel: CategoryViewModel = viewModel(
        factory = CategoryViewModel.Factory(repository),
    )

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(PreferencesStore(context.applicationContext)),
    )

    val navController = rememberNavController()
    val navBackStack  by navController.currentBackStackEntryAsState()
    val currentDest   = navBackStack?.destination

    // Determine which bottom-bar tab (if any) is currently selected.
    val currentTabRoute = BottomNavItem.items.firstOrNull { item ->
        currentDest?.hierarchy?.any { it.route == item.route } == true
    }?.route

    // The FAB is shown only on Home and Collection (Req 12.4).
    val showFab = currentTabRoute in listOf(
        AppRoutes.Home.route,
        AppRoutes.Collection.route,
    )

    // Read system reduced-motion preference (Req 18.10).
    val reducedMotion = rememberReducedMotion()
    val animDuration  = if (reducedMotion) 0 else DURATION_MS

    // ── Add-files flow (Req 10.1, 10.3, 10.5, 10.6) ───────────────────────
    val pendingCandidates by catalogViewModel.pendingCandidates.collectAsState()
    val addFilesResult    by catalogViewModel.addFilesResult.collectAsState()
    val categories        by categoryViewModel.categories.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // When adding from inside a category's contents, preselect that category.
    val currentCategoryId: Long? =
        if (currentDest?.route == AppRoutes.CategoryContents.route) {
            navBackStack?.arguments?.getLong(AppRoutes.CategoryContents.ARG_CATEGORY_ID)
        } else {
            null
        }

    // Displayed Names of every category in the current Language Preference,
    // hoisted into composable scope because the inline-create callback below is
    // not a composable context; it still rejects collisions with localized
    // Default Category names (Req 21.15).
    val existingDisplayNames = categories.map { categoryDisplayName(it) }

    pendingCandidates?.let { candidates ->
        AddFilesCategoryDialog(
            fileCount          = candidates.size,
            categories         = categories,
            initialSelectionId = currentCategoryId
                ?.takeIf { id -> categories.any { it.id == id } }
                ?: categories.firstOrNull { it.id == AppDatabase.UNCATEGORIZED_ID }?.id,
            onConfirmExisting  = { categoryId -> catalogViewModel.confirmPendingAdd(categoryId) },
            onConfirmNew       = { name, colorSwatch, iconKey ->
                catalogViewModel.confirmPendingAddToNewCategory(
                    name          = name,
                    // The Displayed-Name list is precomputed in composable scope
                    // above, so the inline create rejects collisions with
                    // localized Default Category names (Req 21.15) without a
                    // @Composable call inside this non-composable callback.
                    existingNames = existingDisplayNames,
                    colorSwatch   = colorSwatch,
                    iconKey       = iconKey,
                )
            },
            onDismiss          = { catalogViewModel.cancelPendingAdd() },
        )
    }

    // "X added, Y skipped" summary once the add finishes (Req 10.6).
    val summaryText = addFilesResult?.let { result ->
        stringResource(R.string.add_files_summary, result.addedCount, result.skippedCount)
    }
    LaunchedEffect(addFilesResult) {
        if (addFilesResult != null && summaryText != null) {
            snackbarHostState.showSnackbar(summaryText)
            catalogViewModel.dismissAddResult()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        // ── Bottom navigation bar ──────────────────────────────────────────
        bottomBar = {
            FrostedNavigationBar(
                items        = BottomNavItem.items,
                currentRoute = currentTabRoute,
                onItemClick  = { item ->
                    navController.navigate(item.route) {
                        // Pop back stack to the start destination to avoid
                        // building up a large back stack on tab re-selection.
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState    = true
                    }
                },
            )
        },
        // ── "Add file" FAB ─────────────────────────────────────────────────
        // Elevation is intentional per Req 18.12 (FAB and dialogs only).
        floatingActionButton = {
            if (showFab) {
                FloatingActionButton(
                    onClick   = onAddFileRequest,
                    elevation = FloatingActionButtonDefaults.elevation(),
                    // Min 48 dp touch target is provided by FAB default size (56 dp).
                ) {
                    Icon(
                        imageVector        = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.add_file),
                    )
                }
            }
        },
        // No top bar; each screen owns its own search bar / title area.
        topBar = {},
    ) { innerPadding ->
        // ── Navigation host ────────────────────────────────────────────────
        NavHost(
            navController       = navController,
            startDestination    = AppRoutes.Home.route,
            modifier            = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            // Global tab-switch transition (Req 18.10).
            enterTransition     = { fadeIn(tween(animDuration)) },
            exitTransition      = { fadeOut(tween(animDuration)) },
            popEnterTransition  = { fadeIn(tween(animDuration)) },
            popExitTransition   = { fadeOut(tween(animDuration)) },
        ) {
            composable(AppRoutes.Home.route) {
                HomeScreen(
                    catalogViewModel  = catalogViewModel,
                    categoryViewModel = categoryViewModel,
                    onAddFile         = onAddFileRequest,
                    onEntryClick      = { entryId ->
                        navController.navigate(AppRoutes.FileDetail.withId(entryId))
                    },
                    onCategoryClick   = { categoryId ->
                        navController.navigate(AppRoutes.CategoryContents.withId(categoryId))
                    },
                    onSearchCommit    = { /* navigates to Collection with query in task 16 */ },
                )
            }
            composable(AppRoutes.Collection.route) {
                CollectionScreen(
                    catalogViewModel  = catalogViewModel,
                    categoryViewModel = categoryViewModel,
                    onAddFile         = onAddFileRequest,
                    onEntryClick      = { entryId ->
                        navController.navigate(AppRoutes.FileDetail.withId(entryId))
                    },
                )
            }
            composable(AppRoutes.Favorites.route) {
                FavoritesScreen(
                    catalogViewModel  = catalogViewModel,
                    categoryViewModel = categoryViewModel,
                    onAddFile         = onAddFileRequest,
                    onEntryClick      = { entryId ->
                        navController.navigate(AppRoutes.FileDetail.withId(entryId))
                    },
                )
            }
            composable(AppRoutes.Settings.route) {
                SettingsScreen(settingsViewModel = settingsViewModel)
            }
            // Secondary destinations; full implementations in tasks 18 and 16.
            composable(
                route     = AppRoutes.FileDetail.route,
                arguments = listOf(
                    androidx.navigation.navArgument(AppRoutes.FileDetail.ARG_ENTRY_ID) {
                        type = androidx.navigation.NavType.LongType
                    },
                ),
                enterTransition = {
                    slideIntoContainer(
                        towards       = AnimatedContentTransitionScope.SlideDirection.Start,
                        animationSpec = tween(animDuration),
                    )
                },
                popExitTransition = {
                    slideOutOfContainer(
                        towards       = AnimatedContentTransitionScope.SlideDirection.End,
                        animationSpec = tween(animDuration),
                    )
                },
            ) { backStackEntry ->
                val entryId = backStackEntry.arguments
                    ?.getLong(AppRoutes.FileDetail.ARG_ENTRY_ID)
                    ?: return@composable
                // Per-file overflow menu in the detail top bar (Req 16.4).
                FileMenuHost(
                    catalogViewModel = catalogViewModel,
                    categories       = categories,
                    onViewDetail     = { /* already on the detail screen */ },
                ) { onMenuAction ->
                    FileDetailScreen(
                        entryId           = entryId,
                        catalogViewModel  = catalogViewModel,
                        categoryViewModel = categoryViewModel,
                        onBack            = { navController.popBackStack() },
                        topBarActions     = { entry ->
                            FileMenuButton(
                                entry             = entry,
                                onAction          = onMenuAction,
                                includeViewDetail = false,
                            )
                        },
                    )
                }
            }
            composable(
                route     = AppRoutes.CategoryContents.route,
                arguments = listOf(
                    androidx.navigation.navArgument(AppRoutes.CategoryContents.ARG_CATEGORY_ID) {
                        type = androidx.navigation.NavType.LongType
                    },
                ),
                enterTransition = {
                    slideIntoContainer(
                        towards       = AnimatedContentTransitionScope.SlideDirection.Start,
                        animationSpec = tween(animDuration),
                    )
                },
                popExitTransition = {
                    slideOutOfContainer(
                        towards       = AnimatedContentTransitionScope.SlideDirection.End,
                        animationSpec = tween(animDuration),
                    )
                },
            ) { backStackEntry ->
                val catId = backStackEntry.arguments
                    ?.getLong(AppRoutes.CategoryContents.ARG_CATEGORY_ID)
                CollectionScreen(
                    catalogViewModel  = catalogViewModel,
                    categoryViewModel = categoryViewModel,
                    onAddFile         = onAddFileRequest,
                    onEntryClick      = { entryId ->
                        navController.navigate(AppRoutes.FileDetail.withId(entryId))
                    },
                    onBackPress       = { navController.popBackStack() },
                    categoryId        = catId,
                )
            }
        }
    }
}

// ── Frosted-glass bottom navigation bar ───────────────────────────────────────

/**
 * Bottom navigation bar with a frosted-glass surface.
 *
 * Rules enforced (Req 18.4, 18.12):
 * - Frosted glass is ONLY on the bottom bar (and the search bar, handled separately).
 * - Cards, dialogs, and chips are always rendered solid — this component never touches them.
 * - No glow effects, no pastel gradient backgrounds, no floating glass blobs.
 * - Elevation is NOT applied here (bottom bar uses a translucent surface, not a shadow).
 *
 * Icon rendering (Req 28.1, 28.2):
 * - Navigation Icons from `drawable-nodpi` are rendered via [NavTabStyle.ICON_SIZE_DP] = 34 dp.
 * - Full [NavTabStyle] rendering (ring, saturation matrix, bold label) is wired in task 28.2.
 *   For now icons are shown via [painterResource] at the correct size, keeping the bar working.
 *
 * @param items        The four [BottomNavItem] descriptors.
 * @param currentRoute Route string of the currently selected tab.
 * @param onItemClick  Invoked when the user taps a tab.
 */
@Composable
private fun FrostedNavigationBar(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onItemClick: (BottomNavItem) -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    // Ring color: Deep Navy in light theme, Sky Blue in dark theme (Req 28.5).
    val ringColor = if (isDark) AccentSkyBlue else PrimaryNavy

    Box {
        // Blur backdrop — the frosted-glass accent (Req 18.4).
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(8.dp)
                .background(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                ),
        )

        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 0.dp,
            modifier       = Modifier.fillMaxWidth(),
        ) {
            items.forEach { item ->
                val selected = item.route == currentRoute
                // Derive visual style for the current selection state (Req 28.5, 28.6).
                val style = NavTabStyle.forState(selected)

                NavigationBarItem(
                    selected = selected,
                    onClick  = { onItemClick(item) },
                    // Icon: bundled Navigation Icon at 34 dp with saturation matrix,
                    // alpha, and optional selection ring (Req 28.1, 28.2, 28.5, 28.6).
                    icon = {
                        val ringWidthPx = with(LocalDensity.current) {
                            NavTabStyle.RING_WIDTH_DP.dp.toPx()
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(NavTabStyle.ICON_SIZE_DP.dp)
                                .drawBehind {
                                    if (style.showRing) {
                                        val radius = (size.minDimension / 2f) + ringWidthPx
                                        drawCircle(
                                            color  = ringColor,
                                            radius = radius,
                                            center = Offset(size.width / 2f, size.height / 2f),
                                            style  = Stroke(width = ringWidthPx),
                                        )
                                    }
                                },
                        ) {
                            Image(
                                painter     = painterResource(item.iconRes),
                                contentDescription = null, // label below is sufficient
                                modifier    = Modifier
                                    .size(NavTabStyle.ICON_SIZE_DP.dp)
                                    .graphicsLayer { alpha = style.alpha },
                                colorFilter = ColorFilter.colorMatrix(
                                    ColorMatrix().apply { setToSaturation(style.saturation) },
                                ),
                            )
                        }
                    },
                    // Text label — always visible, weight and color follow selection state
                    // (Req 12.2, 28.5, 28.6).
                    // Minimum 48 dp touch target is provided by NavigationBarItem defaults.
                    label = {
                        val labelColor = if (style.boldLabel) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val labelWeight = if (style.boldLabel) FontWeight.Bold else FontWeight.Normal
                        Text(
                            text      = stringResource(item.labelRes),
                            style     = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = labelWeight,
                                color      = labelColor,
                            ),
                            textAlign = TextAlign.Center,
                            maxLines  = 1,
                        )
                    },
                    alwaysShowLabel = true,
                    // Transparent indicator: the ring drawn via drawBehind replaces the
                    // Material indicator pill (Req 28.4, 28.5).
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor      = Color.Transparent,
                        selectedTextColor   = MaterialTheme.colorScheme.onSurface,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
