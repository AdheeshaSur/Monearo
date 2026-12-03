package io.github.adheeshasur.monearo.feature.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.CurrencySpec
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WelcomeError {
    INVALID_CURRENCY,
    SAVE_FAILED,
}

data class WelcomeUiState(
    val availableCurrencies: List<CurrencySpec>,
    val searchQuery: String = "",
    val selectedCurrency: CurrencySpec,
    val isSaving: Boolean = false,
    val error: WelcomeError? = null,
) {
    val filteredCurrencies: List<CurrencySpec>
        get() {
            val trimmed = searchQuery.trim()
            if (trimmed.isEmpty()) return availableCurrencies
            return availableCurrencies.filter { spec ->
                spec.code.contains(trimmed, ignoreCase = true) ||
                    spec.displayName.contains(trimmed, ignoreCase = true)
            }
        }
}

/**
 * Manages first-run currency selection and atomic onboarding completion.
 */
class WelcomeViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val currencyRegistry: CurrencyRegistry,
    localeProvider: () -> Locale = { Locale.getDefault() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        WelcomeUiState(
            availableCurrencies = currencyRegistry.allSupportedCurrencies(),
            selectedCurrency = currencyRegistry.defaultCurrencyForLocale(localeProvider()),
        ),
    )
    val uiState: StateFlow<WelcomeUiState> = _uiState.asStateFlow()

    private val _navigateToDashboard = Channel<Unit>(Channel.BUFFERED)
    val navigateToDashboard: Flow<Unit> = _navigateToDashboard.receiveAsFlow()

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onCurrencySelected(currency: CurrencySpec) {
        _uiState.update {
            it.copy(
                selectedCurrency = currency,
                searchQuery = "",
                error = null,
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    fun completeOnboarding() {
        val currentState = _uiState.value
        if (currentState.isSaving) return

        val validSpec = currencyRegistry.findByCode(currentState.selectedCurrency.code)
        if (validSpec == null) {
            _uiState.update { it.copy(error = WelcomeError.INVALID_CURRENCY) }
            return
        }

        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                preferencesRepository.completeOnboarding(validSpec.code)
                _uiState.update { it.copy(isSaving = false) }
                _navigateToDashboard.send(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isSaving = false, error = WelcomeError.INVALID_CURRENCY)
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, error = WelcomeError.SAVE_FAILED)
                }
            }
        }
    }
}
