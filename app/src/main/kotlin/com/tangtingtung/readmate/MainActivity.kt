package com.tangtingtung.readmate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.tangtingtung.readmate.data.preferences.PreferencesStore
import com.tangtingtung.readmate.domain.model.AppTheme
import androidx.compose.ui.tooling.preview.Preview
import com.tangtingtung.readmate.data.Repository
import com.tangtingtung.readmate.data.framework.SafLauncher
import com.tangtingtung.readmate.ui.MainScaffold
import com.tangtingtung.readmate.ui.theme.ReadMateTheme
import com.tangtingtung.readmate.ui.util.ProvideAppLocale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.tangtingtung.readmate.ui.viewmodel.CatalogViewModel

class MainActivity : ComponentActivity() {

    /**
     * Activity-scoped catalog ViewModel. `viewModel()` inside [MainScaffold] resolves
     * to this same instance because both use the activity's ViewModelStore and the
     * default key, so picked files land in the ViewModel the UI observes.
     */
    private val catalogViewModel: CatalogViewModel by viewModels {
        CatalogViewModel.Factory(Repository.create(applicationContext))
    }

    /** SAF multi-select launcher; must be registered before the activity is STARTED. */
    private lateinit var safLauncher: SafLauncher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        safLauncher = SafLauncher(
            activity = this,
            contentResolver = contentResolver,
            onFilesPicked = { candidates -> catalogViewModel.onFilesPicked(candidates) },
        )
        enableEdgeToEdge()
        val preferencesStore = PreferencesStore(applicationContext)
        // Read the stored Language Preference once up front so the first frame is
        // already in the chosen language (no English flash for Indonesian users).
        val initialLanguage = runBlocking { preferencesStore.language.first() }
        setContent {
            // Apply the persisted Language Preference in-app (Req 5.2, 5.4).
            val language by preferencesStore.language.collectAsState(initial = initialLanguage)
            // Apply the persisted Theme Preference (Req 6.2); updates as soon as OK commits it.
            val theme by preferencesStore.theme.collectAsState(initial = PreferencesStore.DEFAULT_THEME)
            val darkTheme = when (theme) {
                AppTheme.DARK          -> true
                AppTheme.LIGHT         -> false
                AppTheme.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            }
            ProvideAppLocale(language = language) {
                ReadMateTheme(darkTheme = darkTheme) {
                    MainScaffold(onAddFileRequest = { safLauncher.launch() })
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ReadMateAppPreview() {
    ReadMateTheme {
        MainScaffold()
    }
}
