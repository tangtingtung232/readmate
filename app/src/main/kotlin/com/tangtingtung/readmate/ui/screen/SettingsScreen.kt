package com.tangtingtung.readmate.ui.screen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.AppTheme
import com.tangtingtung.readmate.ui.viewmodel.SettingsViewModel

/**
 * Settings screen: Language and Theme preferences (each confirmed with OK/Cancel)
 * and the About section.
 *
 * The dialogs edit a *pending* selection held by [SettingsViewModel]; only OK
 * persists it, Cancel (or dismiss) discards it and keeps the previous value.
 *
 * Requirements: 5.1, 5.2, 5.3, 6.1, 6.2, 6.3, 17.1, 17.2, 17.3
 */
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val currentLanguage by settingsViewModel.currentLanguage.collectAsStateWithLifecycle()
    val currentTheme by settingsViewModel.currentTheme.collectAsStateWithLifecycle()
    val pendingLanguage by settingsViewModel.pendingLanguage.collectAsStateWithLifecycle()
    val pendingTheme by settingsViewModel.pendingTheme.collectAsStateWithLifecycle()

    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val versionName = remember(context) { appVersionName(context) }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Text(
            text  = stringResource(R.string.tab_settings),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // ── Preferences ──────────────────────────────────────────────────
        SettingsCard {
            SettingsRow(
                label   = stringResource(R.string.settings_language),
                value   = stringResource(currentLanguage.labelRes()),
                onClick = { showLanguageDialog = true },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsRow(
                label   = stringResource(R.string.settings_theme),
                value   = stringResource(currentTheme.labelRes()),
                onClick = { showThemeDialog = true },
            )
        }

        // ── About (Req 17.3) ─────────────────────────────────────────────
        Text(
            text  = stringResource(R.string.settings_about),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        SettingsCard {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Text(
                    text  = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text  = stringResource(R.string.settings_version, versionName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text  = stringResource(R.string.settings_about_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsRow(
                label   = stringResource(R.string.settings_update),
                value   = stringResource(R.string.settings_update_body),
                onClick = { openUpdatePage(context) },
            )
        }
    }

    // ── Language dialog (Req 5.1–5.3, 17.1) ──────────────────────────────
    if (showLanguageDialog) {
        ChoiceDialog(
            title     = stringResource(R.string.settings_language),
            options   = AppLanguage.entries,
            selected  = pendingLanguage ?: currentLanguage,
            labelOf   = { it.labelRes() },
            onSelect  = { settingsViewModel.selectLanguage(it) },
            onConfirm = {
                settingsViewModel.confirmLanguage()
                showLanguageDialog = false
            },
            onCancel  = {
                settingsViewModel.cancelLanguage()
                showLanguageDialog = false
            },
        )
    }

    // ── Theme dialog (Req 6.1–6.3, 17.2) ─────────────────────────────────
    if (showThemeDialog) {
        ChoiceDialog(
            title     = stringResource(R.string.settings_theme),
            options   = ThemeOptions,
            selected  = pendingTheme ?: currentTheme,
            labelOf   = { it.labelRes() },
            onSelect  = { settingsViewModel.selectTheme(it) },
            onConfirm = {
                settingsViewModel.confirmTheme()
                showThemeDialog = false
            },
            onCancel  = {
                settingsViewModel.cancelTheme()
                showThemeDialog = false
            },
        )
    }
}

/** Latest-release page; stays valid when a signed APK is attached later. */
private const val UPDATE_PAGE_URL =
    "https://github.com/tangtingtung232/readmate/releases/latest"

/**
 * Opens the update page in the user's browser. The app itself stays offline:
 * no INTERNET permission is needed because the browser does the fetching.
 */
private fun openUpdatePage(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_PAGE_URL)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, UPDATE_PAGE_URL, Toast.LENGTH_LONG).show()
    }
}

/** Display order for the theme options: Dark, Light, Follow System (Req 6.1). */
private val ThemeOptions = listOf(AppTheme.DARK, AppTheme.LIGHT, AppTheme.FOLLOW_SYSTEM)

private fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.ENGLISH    -> R.string.language_english
    AppLanguage.INDONESIAN -> R.string.language_indonesian
}

private fun AppTheme.labelRes(): Int = when (this) {
    AppTheme.DARK          -> R.string.theme_dark
    AppTheme.LIGHT         -> R.string.theme_light
    AppTheme.FOLLOW_SYSTEM -> R.string.theme_follow_system
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    // Solid card surface (Req 18.4); no elevation (Req 18.12).
    Card(
        colors    = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier  = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp) // ≥ 48 dp touch target (Req 18.11)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text  = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text  = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector        = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint               = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Single-choice dialog with explicit OK and Cancel buttons. Dismissing the
 * dialog by tapping outside or pressing back counts as Cancel.
 */
@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> Int,
    onSelect: (T) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(text = title) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                options.forEach { option ->
                    val isSelected = option == selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = isSelected,
                                role     = Role.RadioButton,
                                onClick  = { onSelect(option) },
                            ),
                    ) {
                        RadioButton(selected = isSelected, onClick = null)
                        Text(
                            text     = stringResource(labelOf(option)),
                            style    = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(text = stringResource(R.string.action_cancel)) }
        },
    )
}

/** Reads the installed version name from the package manager (no BuildConfig needed). */
private fun appVersionName(context: Context): String = try {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0),
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    info.versionName ?: "—"
} catch (e: PackageManager.NameNotFoundException) {
    "—"
}
