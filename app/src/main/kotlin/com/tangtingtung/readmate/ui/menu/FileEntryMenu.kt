package com.tangtingtung.readmate.ui.menu

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.data.framework.SafLauncher
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.ui.screen.readStatusLabelRes
import com.tangtingtung.readmate.ui.util.categoryDisplayName
import com.tangtingtung.readmate.ui.viewmodel.CatalogViewModel

/** Actions offered by the per-file menu (Req 16.4). */
enum class FileMenuAction {
    OPEN_WITH,
    VIEW_DETAIL,
    EDIT_TITLE,
    EDIT_NOTE,
    CHANGE_STATUS,
    MOVE_CATEGORY,
    TOGGLE_FAVORITE,
    TOGGLE_PIN,
    SHARE,
    RELINK,
    REMOVE,
}

/** Pure menu composition rules; unit-tested. */
object FileMenu {

    /**
     * Menu items for [entry] in display order.
     *
     * - Relink appears only for Broken Link entries (Req 4.2, 16.4).
     * - View file detail is omitted on the detail screen itself ([includeViewDetail] = false).
     */
    fun items(entry: FileEntry, includeViewDetail: Boolean): List<FileMenuAction> = buildList {
        add(FileMenuAction.OPEN_WITH)
        if (includeViewDetail) add(FileMenuAction.VIEW_DETAIL)
        add(FileMenuAction.EDIT_TITLE)
        add(FileMenuAction.EDIT_NOTE)
        add(FileMenuAction.CHANGE_STATUS)
        add(FileMenuAction.MOVE_CATEGORY)
        add(FileMenuAction.TOGGLE_FAVORITE)
        add(FileMenuAction.TOGGLE_PIN)
        add(FileMenuAction.SHARE)
        if (entry.broken) add(FileMenuAction.RELINK)
        add(FileMenuAction.REMOVE)
    }

    /** Trimmed title to store, or null when the input is blank (rejected). */
    fun acceptedTitle(input: String): String? = input.trim().takeIf { it.isNotEmpty() }
}

/**
 * Hosts the per-file menu dialogs and the Relink picker for every card or screen
 * rendered by [content]. [content] receives the action dispatcher to pass to
 * [FileMenuButton]s.
 *
 * - Open with another app: `ACTION_VIEW` wrapped in `createChooser`, so the app chooser
 *   always shows; a missing handler shows a localized message; last-opened and open
 *   count are recorded only on successful dispatch (Req 16.5, 2.2–2.4).
 * - Share: `ACTION_SEND` with a read URI grant (Req 16.3).
 * - Change read status stores Unread/Reading/Finished (Req 15.2); opening never
 *   changes the status (Req 15.3).
 * - Move category (Req 15.4); favorite and pin toggle independently (Req 15.5).
 * - Relink (broken entries only) picks a replacement through SAF; the repository keeps
 *   title/category/favorite/status/note, takes a persistable permission, clears the
 *   broken flag, and regenerates the thumbnail where supported (Req 4.2–4.5).
 * - Remove asks for confirmation stating the original is not deleted; the repository
 *   deletes only the record and cached thumbnail and releases the URI permission when
 *   no other entry uses it (Req 3.1–3.4).
 */
@Composable
fun FileMenuHost(
    catalogViewModel: CatalogViewModel,
    categories: List<Category>,
    onViewDetail: (Long) -> Unit,
    content: @Composable (onAction: (FileEntry, FileMenuAction) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val entries by catalogViewModel.entries.collectAsStateWithLifecycle()

    var dialogEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var dialogAction by rememberSaveable { mutableStateOf<FileMenuAction?>(null) }
    var relinkEntryId by rememberSaveable { mutableStateOf<Long?>(null) }

    val closeDialog = {
        dialogEntryId = null
        dialogAction = null
    }

    val relinkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val id = relinkEntryId
        relinkEntryId = null
        if (uri != null && id != null) {
            catalogViewModel.relinkEntry(id, uri.toString(), displayNameOf(context, uri))
        }
    }

    val onAction: (FileEntry, FileMenuAction) -> Unit = { entry, action ->
        when (action) {
            FileMenuAction.OPEN_WITH -> catalogViewModel.openEntryWithApp(context, entry)
            FileMenuAction.VIEW_DETAIL -> onViewDetail(entry.id)
            FileMenuAction.TOGGLE_FAVORITE -> catalogViewModel.toggleFavorite(entry.id)
            FileMenuAction.TOGGLE_PIN -> catalogViewModel.togglePin(entry.id)
            FileMenuAction.SHARE -> catalogViewModel.shareEntry(context, entry)
            FileMenuAction.RELINK -> if (entry.broken) {
                relinkEntryId = entry.id
                try {
                    relinkLauncher.launch(SafLauncher.ACCEPTED_MIME_TYPES)
                } catch (_: ActivityNotFoundException) {
                    relinkEntryId = null
                    Toast.makeText(
                        context,
                        context.getString(R.string.error_no_app_to_open),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            FileMenuAction.EDIT_TITLE,
            FileMenuAction.EDIT_NOTE,
            FileMenuAction.CHANGE_STATUS,
            FileMenuAction.MOVE_CATEGORY,
            FileMenuAction.REMOVE -> {
                dialogEntryId = entry.id
                dialogAction = action
            }
        }
    }

    content(onAction)

    val dialogEntry = dialogEntryId?.let { id -> entries.firstOrNull { it.id == id } } ?: return
    when (dialogAction) {
        FileMenuAction.EDIT_TITLE -> EditTitleDialog(
            initial = dialogEntry.title,
            onConfirm = { title ->
                catalogViewModel.updateTitle(dialogEntry.id, title)
                closeDialog()
            },
            onDismiss = closeDialog,
        )
        FileMenuAction.EDIT_NOTE -> EditNoteDialog(
            initial = dialogEntry.note,
            onConfirm = { note ->
                catalogViewModel.updateNote(dialogEntry.id, note)
                closeDialog()
            },
            onDismiss = closeDialog,
        )
        FileMenuAction.CHANGE_STATUS -> ChangeStatusDialog(
            current = dialogEntry.readStatus,
            onConfirm = { status ->
                catalogViewModel.updateReadStatus(dialogEntry.id, status)
                closeDialog()
            },
            onDismiss = closeDialog,
        )
        FileMenuAction.MOVE_CATEGORY -> MoveCategoryDialog(
            categories = categories,
            currentCategoryId = dialogEntry.categoryId,
            onConfirm = { categoryId ->
                if (categoryId != dialogEntry.categoryId) {
                    catalogViewModel.moveCategory(dialogEntry.id, categoryId)
                }
                closeDialog()
            },
            onDismiss = closeDialog,
        )
        FileMenuAction.REMOVE -> RemoveEntryDialog(
            title = dialogEntry.title,
            onConfirm = {
                catalogViewModel.removeEntry(dialogEntry.id)
                closeDialog()
            },
            onDismiss = closeDialog,
        )
        else -> Unit
    }
}

/**
 * Overflow ("more") button with the per-file dropdown menu. 48 dp touch target.
 */
@Composable
fun FileMenuButton(
    entry: FileEntry,
    onAction: (FileEntry, FileMenuAction) -> Unit,
    modifier: Modifier = Modifier,
    includeViewDetail: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.detail_more_options),
                tint = tint,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            FileMenu.items(entry, includeViewDetail).forEach { action ->
                val isRemove = action == FileMenuAction.REMOVE
                val color = if (isRemove) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    text = { Text(stringResource(menuLabelRes(action, entry)), color = color) },
                    leadingIcon = { Icon(menuIcon(action, entry), contentDescription = null, tint = color) },
                    onClick = {
                        expanded = false
                        onAction(entry, action)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@StringRes
internal fun menuLabelRes(action: FileMenuAction, entry: FileEntry): Int = when (action) {
    FileMenuAction.OPEN_WITH -> R.string.file_menu_open_with
    FileMenuAction.VIEW_DETAIL -> R.string.file_menu_view_detail
    FileMenuAction.EDIT_TITLE -> R.string.file_menu_edit_title
    FileMenuAction.EDIT_NOTE -> R.string.file_menu_edit_note
    FileMenuAction.CHANGE_STATUS -> R.string.file_menu_change_status
    FileMenuAction.MOVE_CATEGORY -> R.string.file_menu_move_category
    FileMenuAction.TOGGLE_FAVORITE ->
        if (entry.isFavorite) R.string.action_unfavorite else R.string.action_favorite
    FileMenuAction.TOGGLE_PIN -> if (entry.isPinned) R.string.action_unpin else R.string.action_pin
    FileMenuAction.SHARE -> R.string.action_share
    FileMenuAction.RELINK -> R.string.file_menu_relink
    FileMenuAction.REMOVE -> R.string.file_menu_remove
}

private fun menuIcon(action: FileMenuAction, entry: FileEntry): ImageVector = when (action) {
    FileMenuAction.OPEN_WITH -> Icons.AutoMirrored.Filled.ExitToApp
    FileMenuAction.VIEW_DETAIL -> Icons.Filled.Info
    FileMenuAction.EDIT_TITLE -> Icons.Filled.Edit
    FileMenuAction.EDIT_NOTE -> Icons.Filled.Create
    FileMenuAction.CHANGE_STATUS -> Icons.Filled.CheckCircle
    FileMenuAction.MOVE_CATEGORY -> Icons.AutoMirrored.Filled.ArrowForward
    FileMenuAction.TOGGLE_FAVORITE ->
        if (entry.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
    FileMenuAction.TOGGLE_PIN -> if (entry.isPinned) Icons.Filled.Star else Icons.Outlined.Star
    FileMenuAction.SHARE -> Icons.Filled.Share
    FileMenuAction.RELINK -> Icons.Filled.Refresh
    FileMenuAction.REMOVE -> Icons.Filled.Delete
}

/** Display name of a picked document, falling back to the last path segment. */
private fun displayNameOf(context: Context, uri: Uri): String {
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
    } catch (_: Exception) {
        // Fall through to the URI-based name.
    }
    return uri.lastPathSegment ?: uri.toString()
}

// ── Dialogs (solid Material 3 dialogs with default tonal elevation, Req 18.4, 18.12) ──

@Composable
private fun EditTitleDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(initial) }
    val accepted = FileMenu.acceptedTitle(value)
    MenuDialog(
        title = stringResource(R.string.file_menu_edit_title),
        confirmLabel = stringResource(R.string.action_save),
        confirmEnabled = accepted != null,
        onConfirm = { accepted?.let(onConfirm) },
        onDismiss = onDismiss,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(stringResource(R.string.file_title_label)) },
            singleLine = true,
            isError = accepted == null,
            supportingText = if (accepted == null) {
                { Text(stringResource(R.string.file_title_error_empty)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun EditNoteDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(initial) }
    MenuDialog(
        title = stringResource(R.string.file_menu_edit_note),
        confirmLabel = stringResource(R.string.action_save),
        onConfirm = { onConfirm(value.trim()) },
        onDismiss = onDismiss,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(stringResource(R.string.file_note_label)) },
            minLines = 3,
            maxLines = 8,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ChangeStatusDialog(
    current: ReadStatus,
    onConfirm: (ReadStatus) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(current) }
    MenuDialog(
        title = stringResource(R.string.file_menu_change_status),
        confirmLabel = stringResource(R.string.action_save),
        onConfirm = { onConfirm(selected) },
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            ReadStatus.entries.forEach { status ->
                RadioRow(
                    label = stringResource(readStatusLabelRes(status)),
                    selected = selected == status,
                    onSelect = { selected = status },
                )
            }
        }
    }
}

@Composable
private fun MoveCategoryDialog(
    categories: List<Category>,
    currentCategoryId: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf(currentCategoryId) }
    MenuDialog(
        title = stringResource(R.string.file_menu_move_category),
        confirmLabel = stringResource(R.string.action_save),
        confirmEnabled = categories.any { it.id == selectedId },
        onConfirm = { onConfirm(selectedId) },
        onDismiss = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .selectableGroup(),
        ) {
            items(categories, key = { it.id }) { category ->
                RadioRow(
                    // Displayed Name: localized for Uncategorized and untouched
                    // Default Categories, stored name otherwise (Req 21.9, 21.11).
                    label = categoryDisplayName(category),
                    selected = selectedId == category.id,
                    onSelect = { selectedId = category.id },
                )
            }
        }
    }
}

/** Remove confirmation; the wording states the original file is not deleted (Req 3.1). */
@Composable
private fun RemoveEntryDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
        title = { Text(stringResource(R.string.file_remove_title, title)) },
        text = { Text(stringResource(R.string.file_remove_message)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.action_remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun MenuDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    body: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = body,
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** Single-choice row; the whole row is the ≥48 dp touch target. */
@Composable
private fun RadioRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
