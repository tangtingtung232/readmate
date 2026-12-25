package com.tangtingtung.readmate.ui.dialog

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.CATEGORY_ICON_MAP
import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.CategoryRules
import com.tangtingtung.readmate.ui.theme.CardCornerRadius
import com.tangtingtung.readmate.ui.theme.ReadMateTheme

/** Cells per row in the swatch and icon pickers; keeps each cell ≥ 48 dp wide. */
private const val PICKER_COLUMNS = 4

/** Localized names of the 8 curated swatches, in [ReadMateTheme.categorySwatches] order. */
private val SWATCH_NAME_RES: List<Int> = listOf(
    R.string.swatch_coral,
    R.string.swatch_teal,
    R.string.swatch_amber,
    R.string.swatch_lavender,
    R.string.swatch_mint,
    R.string.swatch_peach,
    R.string.swatch_rose,
    R.string.swatch_sage,
)

/** Localized names of the 18 built-in category icons, keyed by icon key. */
private val ICON_NAME_RES: Map<String, Int> = mapOf(
    CategoryIconKeys.BELAJAR     to R.string.cat_icon_belajar,
    CategoryIconKeys.EXCEL       to R.string.cat_icon_excel,
    CategoryIconKeys.PROGRAMMING to R.string.cat_icon_programming,
    CategoryIconKeys.BAHASA      to R.string.cat_icon_bahasa,
    CategoryIconKeys.AGAMA       to R.string.cat_icon_agama,
    CategoryIconKeys.PEKERJAAN   to R.string.cat_icon_pekerjaan,
    CategoryIconKeys.KEUANGAN    to R.string.cat_icon_keuangan,
    CategoryIconKeys.NOVEL       to R.string.cat_icon_novel,
    CategoryIconKeys.KOMIK       to R.string.cat_icon_komik,
    CategoryIconKeys.VIDEO       to R.string.cat_icon_video,
    CategoryIconKeys.MUSIK       to R.string.cat_icon_musik,
    CategoryIconKeys.KESEHATAN   to R.string.cat_icon_kesehatan,
    CategoryIconKeys.MASAKAN     to R.string.cat_icon_masakan,
    CategoryIconKeys.PERJALANAN  to R.string.cat_icon_perjalanan,
    CategoryIconKeys.KELUARGA    to R.string.cat_icon_keluarga,
    CategoryIconKeys.TEKNOLOGI   to R.string.cat_icon_teknologi,
    CategoryIconKeys.SAINS       to R.string.cat_icon_sains,
    CategoryIconKeys.SEJARAH     to R.string.cat_icon_sejarah,
)

/**
 * Create / edit dialog for a user-created Category: name field, the 8-swatch
 * color picker, and the 18-icon picker.
 *
 * The name is validated with [CategoryRules.isAcceptable] against [otherNames]
 * (all existing names except the one being edited). Blank or case-insensitive
 * duplicate names show a localized error and nothing is saved.
 *
 * [onConfirm] returns `true` when the change was accepted (the dialog is then
 * dismissed by the caller) or `false` when the ViewModel rejected it; in that
 * case the duplicate-name error is shown and the category stays unchanged.
 *
 * Solid Material 3 dialog with default elevation (Req 18.4, 18.12).
 *
 * Requirements: 7.1, 7.2, 7.4, 7.5, 8.2, 18.5, 18.11
 */
@Composable
fun CategoryEditDialog(
    @StringRes titleRes: Int,
    @StringRes confirmRes: Int,
    initialName: String,
    initialSwatch: Int,
    initialIconKey: String,
    otherNames: List<String>,
    onConfirm: (name: String, colorSwatch: Int, iconKey: String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var touched by rememberSaveable { mutableStateOf(false) }
    var rejected by rememberSaveable { mutableStateOf(false) }
    var swatch by rememberSaveable {
        mutableStateOf(if (CategoryRules.isValidSwatch(initialSwatch)) initialSwatch else 0)
    }
    var iconKey by rememberSaveable {
        mutableStateOf(if (initialIconKey in CategoryIconKeys.ALL) initialIconKey else CategoryIconKeys.ALL.first())
    }

    val acceptable = CategoryRules.isAcceptable(name, otherNames)
    val nameError: String? = when {
        !touched -> null
        name.isBlank() -> stringResource(R.string.add_files_error_name_empty)
        !acceptable || rejected -> stringResource(R.string.add_files_error_name_duplicate)
        else -> null
    }

    val confirm: () -> Unit = {
        touched = true
        if (acceptable) {
            rejected = !onConfirm(name.trim(), swatch, iconKey)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        touched = true
                        rejected = false
                    },
                    label = { Text(stringResource(R.string.add_files_new_category_name)) },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                CategoryStylePickers(
                    selectedSwatch = swatch,
                    onSwatchSelect = { swatch = it },
                    selectedIconKey = iconKey,
                    onIconSelect = { iconKey = it },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = confirm, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(confirmRes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/**
 * Confirmation shown before deleting a Category that contains File Entries.
 * States that the entries move to Uncategorized and are not deleted.
 *
 * Requirements: 7.6, 7.7
 */
@Composable
fun CategoryDeleteConfirmDialog(
    categoryName: String,
    fileCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_delete_title, categoryName)) },
        text = {
            Text(pluralStringResource(R.plurals.category_delete_message, fileCount, fileCount))
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/**
 * The color and icon pickers shared by [CategoryEditDialog] and the inline
 * "New category" option of [AddFilesCategoryDialog].
 *
 * Requirements: 7.2, 8.2, 18.5
 */
@Composable
internal fun CategoryStylePickers(
    selectedSwatch: Int,
    onSwatchSelect: (Int) -> Unit,
    selectedIconKey: String,
    onIconSelect: (String) -> Unit,
) {
    PickerLabel(R.string.category_color_label)
    SwatchPicker(selected = selectedSwatch, onSelect = onSwatchSelect)
    PickerLabel(R.string.category_icon_label)
    CategoryIconPicker(selected = selectedIconKey, onSelect = onIconSelect)
}

@Composable
private fun PickerLabel(@StringRes res: Int) {
    Text(
        text = stringResource(res),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

/**
 * Grid of exactly the 8 curated swatches; there is no free color picker (Req 18.5).
 * Each cell is a ≥ 48 dp touch target.
 */
@Composable
private fun SwatchPicker(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val swatches = ReadMateTheme.categorySwatches
    val selectedLabel = stringResource(R.string.category_selected)
    PickerGrid(count = swatches.size) { index, cellModifier ->
        val color = swatches[index]
        val isSelected = index == selected
        val name = stringResource(SWATCH_NAME_RES.getOrElse(index) { R.string.category_color_label })
        Box(
            contentAlignment = Alignment.Center,
            modifier = cellModifier
                .selectable(selected = isSelected, onClick = { onSelect(index) }, role = Role.RadioButton)
                .semantics { contentDescription = if (isSelected) "$name, $selectedLabel" else name },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color)
                    .then(
                        if (isSelected) {
                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        // Dark check on light swatches, light check on darker ones.
                        tint = if (color.luminance() > 0.5f) Color(0xFF14213D) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * Grid presenting exactly the 18 built-in category icons (Req 8.2).
 * The icons are bundled artwork, so they are drawn untinted.
 */
@Composable
private fun CategoryIconPicker(
    selected: String,
    onSelect: (String) -> Unit,
) {
    val keys = CategoryIconKeys.ALL
    val selectedLabel = stringResource(R.string.category_selected)
    PickerGrid(count = keys.size) { index, cellModifier ->
        val key = keys[index]
        val isSelected = key == selected
        val name = stringResource(ICON_NAME_RES.getValue(key))
        val shape = RoundedCornerShape(CardCornerRadius)
        Box(
            contentAlignment = Alignment.Center,
            modifier = cellModifier
                .selectable(selected = isSelected, onClick = { onSelect(key) }, role = Role.RadioButton)
                .semantics { contentDescription = if (isSelected) "$name, $selectedLabel" else name },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(shape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Image(
                    painter = painterResource(CATEGORY_ICON_MAP.getValue(key)),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

/** Lays out [count] cells in rows of [PICKER_COLUMNS]; each cell is ≥ 48 dp tall. */
@Composable
private fun PickerGrid(
    count: Int,
    cell: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        for (rowStart in 0 until count step PICKER_COLUMNS) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (index in rowStart until rowStart + PICKER_COLUMNS) {
                    if (index < count) {
                        cell(index, Modifier.weight(1f).heightIn(min = 56.dp))
                    } else {
                        Spacer(Modifier.weight(1f).height(56.dp))
                    }
                }
            }
        }
    }
}
