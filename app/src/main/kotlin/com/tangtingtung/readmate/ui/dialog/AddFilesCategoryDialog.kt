package com.tangtingtung.readmate.ui.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.ui.util.categoryDisplayName
import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.CategoryRules
import com.tangtingtung.readmate.domain.model.Category

/** Sentinel selection id meaning "create a new category in place". */
private const val NEW_CATEGORY_SELECTION = -1L

/**
 * Destination-category chooser shown after the user picks files through SAF.
 *
 * Lists every existing category as a single-choice row and offers a
 * "New category" row with an inline name field. The name is validated with
 * [CategoryRules.isAcceptable] (rejects blank names and case-insensitive
 * duplicates); an invalid name shows an error and nothing is added.
 *
 * Solid Material 3 dialog (no glass); dialogs are one of the two places where
 * elevation is allowed. Each row has a minimum height of 48 dp.
 *
 * Requirements: 7.4, 7.5, 10.3, 18.4, 18.11
 *
 * @param fileCount           Number of files picked (for the title).
 * @param categories          Existing categories to choose from.
 * @param initialSelectionId  Category preselected when the dialog opens, if any.
 * @param onConfirmExisting   Invoked with the chosen existing category id.
 * @param onConfirmNew        Invoked with the trimmed new category name (already validated)
 *                            plus the chosen swatch index and icon key.
 * @param onDismiss           Invoked on Cancel / outside tap / back; nothing is added.
 */
@Composable
fun AddFilesCategoryDialog(
    fileCount: Int,
    categories: List<Category>,
    initialSelectionId: Long?,
    onConfirmExisting: (Long) -> Unit,
    onConfirmNew: (name: String, colorSwatch: Int, iconKey: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedId by rememberSaveable {
        mutableStateOf(initialSelectionId ?: categories.firstOrNull()?.id ?: NEW_CATEGORY_SELECTION)
    }
    var newName by rememberSaveable { mutableStateOf("") }
    var newNameTouched by rememberSaveable { mutableStateOf(false) }
    var newSwatch by rememberSaveable { mutableStateOf(0) }
    var newIconKey by rememberSaveable { mutableStateOf(CategoryIconKeys.ALL.first()) }

    val creatingNew = selectedId == NEW_CATEGORY_SELECTION
    // Duplicate checks run on Displayed Names in the current Language Preference,
    // so a submitted name colliding with a localized Default Category name is
    // rejected exactly like a stored user name (Req 21.15).
    val existingDisplayNames = categories.map { categoryDisplayName(it) }
    val nameBlank = newName.isBlank()
    val nameAcceptable = CategoryRules.isAcceptable(newName, existingDisplayNames)
    val nameError: String? = when {
        !creatingNew || !newNameTouched -> null
        nameBlank -> stringResource(R.string.add_files_error_name_empty)
        !nameAcceptable -> stringResource(R.string.add_files_error_name_duplicate)
        else -> null
    }
    val canConfirm = if (creatingNew) nameAcceptable else categories.any { it.id == selectedId }

    val confirm: () -> Unit = {
        if (creatingNew) {
            newNameTouched = true
            if (nameAcceptable) onConfirmNew(newName.trim(), newSwatch, newIconKey)
        } else if (canConfirm) {
            onConfirmExisting(selectedId)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = pluralStringResource(R.plurals.add_files_choose_category_title, fileCount, fileCount))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .selectableGroup(),
                ) {
                    items(categories, key = { it.id }) { category ->
                        ChoiceRow(
                            label = categoryDisplayName(category),
                            selected = selectedId == category.id,
                            onSelect = { selectedId = category.id },
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                ChoiceRow(
                    label = stringResource(R.string.add_files_new_category),
                    selected = creatingNew,
                    onSelect = { selectedId = NEW_CATEGORY_SELECTION },
                )
                if (creatingNew) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = {
                            newName = it
                            newNameTouched = true
                        },
                        label = { Text(stringResource(R.string.add_files_new_category_name)) },
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { confirm() },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                    // Color and icon choice for the new category (R7.2, R8.2).
                    CategoryStylePickers(
                        selectedSwatch = newSwatch,
                        onSwatchSelect = { newSwatch = it },
                        selectedIconKey = newIconKey,
                        onIconSelect = { newIconKey = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = confirm,
                // When creating a new category, tapping Add with an invalid name
                // reveals the validation message instead of adding anything.
                enabled = creatingNew || canConfirm,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.add_files_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** A single-choice row with a radio button; whole row is the ≥48 dp touch target. */
@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton,
            )
            .padding(horizontal = 4.dp),
    ) {
        // onClick = null: the row handles selection so the touch target is the full row.
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
