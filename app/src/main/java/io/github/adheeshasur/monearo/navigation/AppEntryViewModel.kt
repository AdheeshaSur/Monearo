package io.github.adheeshasur.monearo.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface AppEntryUiState {
    data object Loading : AppEntryUiState

    data class Ready(
        val themePreference: ThemePreference,
        val startDestination: MonearoRoute,
    ) : AppEntryUiState
}

/**
 * Coordinates initial preference loading, theme application, and start-destination routing.
 */
class AppEntryViewModel(
    preferencesRepository: PreferencesRepository,
    currencyRegistry: CurrencyRegistry,
) : ViewModel() {

    val uiState: StateFlow<AppEntryUiState> = preferencesRepository.observePreferences()
        .map { prefs ->
            val hasValidCurrency = prefs.preferredCurrencyCode
                ?.let(currencyRegistry::findByCode) != null
            val startDestination = if (prefs.onboardingCompleted && hasValidCurrency) {
                MonearoRoute.Dashboard
            } else {
                MonearoRoute.Welcome
            }
            AppEntryUiState.Ready(
                themePreference = prefs.themePreference,
                startDestination = startDestination,
            ) as AppEntryUiState
        }
        .catch {
            emit(
                AppEntryUiState.Ready(
                    themePreference = ThemePreference.SYSTEM,
                    startDestination = MonearoRoute.Welcome,
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppEntryUiState.Loading,
        )
}
