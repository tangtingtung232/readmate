package com.tangtingtung.readmate.ui.screen

import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.ActionLabel
import com.tangtingtung.readmate.domain.ImageResolver
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.ui.theme.CardCornerRadius
import com.tangtingtung.readmate.ui.theme.ReadMateTheme
import com.tangtingtung.readmate.ui.viewmodel.CatalogViewModel
import com.tangtingtung.readmate.ui.viewmodel.CategoryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tangtingtung.readmate.ui.util.categoryDisplayName
import com.tangtingtung.readmate.ui.util.formatDateTimeLocalized
import com.tangtingtung.readmate.ui.util.formatFileSizeLocalized

/**
 * File detail screen for a single File Entry.
 *
 * Shows a large thumbnail or File-type Icon (backup thumbnail plus a broken-link
 * label for Broken Link entries), title, category, read status (icon + text), note,
 * and metadata (original file name, type, size, date added, last opened, open count).
 * Offers the type-labeled primary open action and the secondary Favorite / Pin / Share
 * actions.
 *
 * [topBarActions] is the slot for the per-file overflow menu (task 18.2).
 *
 * Requirements: 2.5, 16.1, 16.2, 18.7, 18.11
 */
@Composable
fun FileDetailScreen(
    entryId: Long,
    catalogViewModel: CatalogViewModel,
    categoryViewModel: CategoryViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    topBarActions: @Composable RowScope.(FileEntry) -> Unit = {},
) {
    val entries by catalogViewModel.entries.collectAsStateWithLifecycle()
    val categories by categoryViewModel.categories.collectAsStateWithLifecycle()
    val entry = entries.firstOrNull { it.id == entryId }

    // Leave the screen if the entry disappears after it was shown (e.g. removed).
    var wasShown by remember { mutableStateOf(false) }
    LaunchedEffect(entry == null) {
        if (entry != null) wasShown = true else if (wasShown) onBack()
    }

    val context = LocalContext.current

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            onBack = onBack,
            actions = { if (entry != null) topBarActions(entry) },
        )
        if (entry == null) return@Column

        FileDetailContent(
            entry = entry,
            category = categories.firstOrNull { it.id == entry.categoryId },
            onOpen = { catalogViewModel.openEntryWithApp(context, entry) },
            onToggleFavorite = { catalogViewModel.toggleFavorite(entry.id) },
            onTogglePin = { catalogViewModel.togglePin(entry.id) },
            onShare = { catalogViewModel.shareEntry(context, entry) },
            modifier = Modifier.weight(1f),
        )
    }
}

// ── Top bar ───────────────────────────────────────────────────────────────────

@Composable
private fun DetailTopBar(
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = stringResource(R.string.detail_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        actions()
    }
}

// ── Content ───────────────────────────────────────────────────────────────────

@Composable
private fun FileDetailContent(
    entry: FileEntry,
    category: Category?,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Entries added before sizes were recorded have sizeBytes = null; read the
    // real size from the document provider so Detail does not show unknown
    // for a file that is actually there.
    val detailContext = LocalContext.current
    var liveSizeBytes by remember(entry.id, entry.uri) { mutableStateOf<Long?>(null) }
    LaunchedEffect(entry.id, entry.uri, entry.sizeBytes) {
        if (entry.sizeBytes == null) {
            liveSizeBytes = withContext(Dispatchers.IO) {
                resolveDocumentSize(detailContext, entry.uri)
            }
        }
    }
    val swatches = ReadMateTheme.categorySwatches
    val swatchColor = category?.let { swatches.getOrNull(it.colorSwatch) } ?: swatches.first()
    // Detail shows the entry's own image: Original Thumbnail, else the backup
    // thumbnail; broken entries always fall back to the backup (Req 4.1, 11.5).
    val cover = ImageResolver.resolve(
        customPath = null,
        originalPath = entry.thumbnailPath,
        type = entry.fileType,
        broken = entry.broken,
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    ) {
        // Large thumbnail / File-type Icon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(CardCornerRadius)),
        ) {
            CardCoverImage(
                cover = cover,
                swatchColor = swatchColor,
                fileType = entry.fileType,
                brokenLink = entry.broken,
                modifier = Modifier.fillMaxSize(),
            )
            if (entry.broken) {
                BrokenLinkBanner(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }

        // Title, category, read status
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Full title without maxLines limit (Req 26.6)
            Text(
                text  = entry.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = categoryDisplayName(category),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DetailReadStatus(status = entry.readStatus)
        }

        // Primary open action labeled by file type (Req 2.5, 16.2)
        Button(
            onClick = onOpen,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(primaryActionLabelRes(entry.fileType)),
                style = MaterialTheme.typography.labelLarge,
            )
        }

        // Secondary actions: Favorite / Pin / Share (Req 16.2)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SecondaryAction(
                icon = if (entry.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                label = stringResource(
                    if (entry.isFavorite) R.string.action_unfavorite else R.string.action_favorite,
                ),
                onClick = onToggleFavorite,
                modifier = Modifier.weight(1f),
            )
            SecondaryAction(
                icon = if (entry.isPinned) Icons.Filled.Star else Icons.Outlined.Star,
                label = stringResource(
                    if (entry.isPinned) R.string.action_unpin else R.string.action_pin,
                ),
                onClick = onTogglePin,
                modifier = Modifier.weight(1f),
            )
            SecondaryAction(
                icon = Icons.Filled.Share,
                label = stringResource(R.string.action_share),
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
        }

        // Note
        DetailCard(title = stringResource(R.string.detail_section_note)) {
            val hasNote = entry.note.isNotBlank()
            Text(
                text = if (hasNote) entry.note else stringResource(R.string.detail_note_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasNote) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        // Metadata
        DetailCard(title = stringResource(R.string.detail_section_info)) {
            val unknown = stringResource(R.string.detail_unknown)
            // Dates and sizes follow the applied Language Preference (Req 5.5).
            val rows = listOf(
                stringResource(R.string.detail_original_name) to
                    entry.originalFileName.ifBlank { unknown },
                stringResource(R.string.detail_type) to
                    stringResource(fileTypeLabelRes(entry.fileType)),
                stringResource(R.string.detail_size) to
                    formatFileSizeLocalized(entry.sizeBytes ?: liveSizeBytes),
                stringResource(R.string.detail_date_added) to
                    formatDateTimeLocalized(entry.dateAdded),
                stringResource(R.string.detail_last_opened) to
                    (entry.lastOpened?.let { formatDateTimeLocalized(it) }
                        ?: stringResource(R.string.detail_never_opened)),
                stringResource(R.string.detail_open_count) to entry.openCount.toString(),
            )
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                }
                MetadataRow(label = label, value = value)
            }
        }
    }
}

/** Read status as icon plus text, never color alone (Req 18.7). */
@Composable
private fun DetailReadStatus(status: ReadStatus) {
    val icon = when (status) {
        ReadStatus.UNREAD -> Icons.Filled.Info
        ReadStatus.READING -> Icons.Filled.PlayArrow
        ReadStatus.FINISHED -> Icons.Filled.CheckCircle
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(readStatusLabelRes(status)),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Broken-link icon plus "File not found" label over the backup thumbnail (Req 4.1). */
@Composable
private fun BrokenLinkBanner(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.error)
            .padding(vertical = 8.dp, horizontal = 12.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onError,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.file_not_found),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onError,
        )
    }
}

@Composable
private fun SecondaryAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Solid card section; no elevation (Req 18.4, 18.12). */
@Composable
private fun DetailCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f),
        )
    }
}

// ── Label resource mapping (pure; unit-tested) ────────────────────────────────

/**
 * String resource for the primary open action, derived from [ActionLabel.forFileType]
 * so the type → label rule lives in one place (Req 2.5).
 */
@StringRes
internal fun primaryActionLabelRes(type: FileType): Int = when (ActionLabel.forFileType(type)) {
    ActionLabel.LABEL_READ -> R.string.action_read
    ActionLabel.LABEL_WATCH -> R.string.action_watch
    ActionLabel.LABEL_LISTEN -> R.string.action_listen
    else -> R.string.action_open
}

@StringRes
internal fun fileTypeLabelRes(type: FileType): Int = when (type) {
    FileType.PDF -> R.string.type_pdf
    FileType.WORD -> R.string.type_word
    FileType.EXCEL -> R.string.type_excel
    FileType.POWERPOINT -> R.string.type_powerpoint
    FileType.EPUB -> R.string.type_epub
    FileType.TEXT -> R.string.type_text
    FileType.VIDEO -> R.string.type_video
    FileType.AUDIO -> R.string.type_audio
}

@StringRes
internal fun readStatusLabelRes(status: ReadStatus): Int = when (status) {
    ReadStatus.UNREAD -> R.string.status_unread
    ReadStatus.READING -> R.string.status_reading
    ReadStatus.FINISHED -> R.string.status_finished
}

/**
 * Reads the real size of the document at [uriString] from its provider
 * ([OpenableColumns.SIZE]), falling back to the asset file descriptor length.
 * Returns null when the file cannot be reached, keeping the unknown
 * placeholder honest for genuinely missing files.
 */
private fun resolveDocumentSize(context: android.content.Context, uriString: String): Long? {
    val uri = Uri.parse(uriString)
    try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    val size = cursor.getLong(sizeIndex)
                    if (size >= 0) return size
                }
            }
        }
    } catch (_: Exception) {
        // Fall through to the descriptor length.
    }
    return try {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
            descriptor.length.takeIf { it >= 0 }
        }
    } catch (_: Exception) {
        null
    }
}
