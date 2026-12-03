package io.github.adheeshasur.monearo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.di.MonearoViewModelFactory
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.navigation.AppEntryUiState
import io.github.adheeshasur.monearo.navigation.AppEntryViewModel
import io.github.adheeshasur.monearo.navigation.MonearoApp

/**
 * Single-activity Compose entry point for Monearo.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as MonearoApplication).appContainer
        val viewModelFactory = MonearoViewModelFactory(appContainer)

        setContent {
            val entryViewModel: AppEntryViewModel = viewModel(factory = viewModelFactory)
            val entryState by entryViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()

            val darkTheme = when (val state = entryState) {
                AppEntryUiState.Loading -> systemDark
                is AppEntryUiState.Ready -> when (state.themePreference) {
                    ThemePreference.SYSTEM -> systemDark
                    ThemePreference.LIGHT -> false
                    ThemePreference.DARK -> true
                }
            }

            MonearoTheme(darkTheme = darkTheme) {
                when (val state = entryState) {
                    AppEntryUiState.Loading -> AppEntryLoadingScreen()
                    is AppEntryUiState.Ready -> {
                        val initialStart = remember { state.startDestination }
                        MonearoApp(
                            startDestination = initialStart,
                            welcomeViewModelFactory = viewModelFactory,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppEntryLoadingScreen() {
    val loadingDescription = stringResource(id = R.string.loading_preferences)
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.semantics { contentDescription = loadingDescription },
            )
        }
    }
}
