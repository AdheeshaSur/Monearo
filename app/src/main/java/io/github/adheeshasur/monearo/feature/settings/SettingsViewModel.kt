package io.github.adheeshasur.monearo.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.CurrencySpec
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SettingsFeedback {
    val isError: Boolean get() = false

    data class CurrencyUpdated(
        val currencyCode: String,
        val currencyDisplayName: String,
    ) : SettingsFeedback

    data class ThemeUpdated(
        val themePreference: ThemePreference,
    ) : SettingsFeedback

    data object CurrencySaveFailed : SettingsFeedback {
        override val isError: Boolean = true
    }

    data object ThemeSaveFailed : SettingsFeedback {
        override val isError: Boolean = true
    }
}

sealed interface SettingsContentState {
    data object Loading : SettingsContentState

    data class Data(
        val selectedCurrency: CurrencySpec,
        val themePreference: ThemePreference,
    ) : SettingsContentState

    data object Error : SettingsContentState
}

data class SettingsUiState(
    val contentState: SettingsContentState = SettingsContentState.Loading,
    val availableCurrencies: List<CurrencySpec> = emptyList(),
    val currencySearchQuery: String = "",
    val isCurrencyPickerVisible: Boolean = false,
    val isSavingCurrency: Boolean = false,
    val isSavingTheme: Boolean = false,
    val feedback: SettingsFeedback? = null,
) {
    val isSaving: Boolean
        get() = isSavingCurrency || isSavingTheme

    val filteredCurrencies: List<CurrencySpec>
        get() {
            val trimmed = currencySearchQuery.trim()
            if (trimmed.isEmpty()) return availableCurrencies
            return availableCurrencies.filter { spec ->
                spec.code.contains(trimmed, ignoreCase = true) ||
                    spec.displayName.contains(trimmed, ignoreCase = true)
            }
        }
}

private data class SettingsInteractionState(
    val currencySearchQuery: String = "",
    val isCurrencyPickerVisible: Boolean = false,
    val isSavingCurrency: Boolean = false,
    val isSavingTheme: Boolean = false,
    val feedback: SettingsFeedback? = null,
) {
    val isSaving: Boolean
        get() = isSavingCurrency || isSavingTheme
}

private sealed interface PreferencesSnapshotState {
    data object Loading : PreferencesSnapshotState
    data class Loaded(val preferences: UserPreferences) : PreferencesSnapshotState
    data object Failed : PreferencesSnapshotState
}

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val currencyRegistry: CurrencyRegistry,
    private val localeProvider: () -> Locale = { Locale.getDefault() },
) : ViewModel() {

    private val availableCurrencies: List<CurrencySpec> = currencyRegistry.allSupportedCurrencies()
    private val interactionState = MutableStateFlow(SettingsInteractionState())
    private val retryTrigger = MutableStateFlow(0)
    private val currentDataCache = MutableStateFlow<SettingsContentState.Data?>(null)

    private val preferencesSnapshotFlow: Flow<PreferencesSnapshotState> = retryTrigger.flatMapLatest {
        preferencesRepository.observePreferences()
            .map { prefs ->
                val resolvedCurrency = prefs.preferredCurrencyCode
                    ?.let(currencyRegistry::findByCode)
                    ?: currencyRegistry.defaultCurrencyForLocale(localeProvider())
                currentDataCache.value = SettingsContentState.Data(
                    selectedCurrency = resolvedCurrency,
                    themePreference = prefs.themePreference,
                )
                PreferencesSnapshotState.Loaded(prefs) as PreferencesSnapshotState
            }
            .onStart { emit(PreferencesSnapshotState.Loading) }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                currentDataCache.value = null
                emit(PreferencesSnapshotState.Failed)
            }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesSnapshotFlow,
        interactionState,
    ) { snapshotState, interaction ->
        val contentState = when (snapshotState) {
            PreferencesSnapshotState.Loading -> SettingsContentState.Loading
            PreferencesSnapshotState.Failed -> SettingsContentState.Error
            is PreferencesSnapshotState.Loaded -> {
                val resolvedCurrency = snapshotState.preferences.preferredCurrencyCode
                    ?.let(currencyRegistry::findByCode)
                    ?: currencyRegistry.defaultCurrencyForLocale(localeProvider())
                SettingsContentState.Data(
                    selectedCurrency = resolvedCurrency,
                    themePreference = snapshotState.preferences.themePreference,
                )
            }
        }

        SettingsUiState(
            contentState = contentState,
            availableCurrencies = availableCurrencies,
            currencySearchQuery = interaction.currencySearchQuery,
            isCurrencyPickerVisible = interaction.isCurrencyPickerVisible,
            isSavingCurrency = interaction.isSavingCurrency,
            isSavingTheme = interaction.isSavingTheme,
            feedback = interaction.feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = SettingsUiState(availableCurrencies = availableCurrencies),
    )

    fun openCurrencyPicker() {
        val current = interactionState.value
        if (current.isSavingCurrency || currentDataCache.value == null) return
        interactionState.update {
            it.copy(
                isCurrencyPickerVisible = true,
                currencySearchQuery = "",
            )
        }
    }

    fun dismissCurrencyPicker() {
        interactionState.update {
            it.copy(
                isCurrencyPickerVisible = false,
                currencySearchQuery = "",
            )
        }
    }

    fun onCurrencySearchQueryChanged(query: String) {
        interactionState.update { it.copy(currencySearchQuery = query) }
    }

    fun selectCurrency(currency: CurrencySpec) {
        val currentInteraction = interactionState.value
        val currentData = currentDataCache.value ?: return
        if (currentInteraction.isSaving) return

        val validSpec = currencyRegistry.findByCode(currency.code) ?: return
        if (validSpec.code == currentData.selectedCurrency.code) {
            dismissCurrencyPicker()
            return
        }

        interactionState.update {
            it.copy(
                isCurrencyPickerVisible = false,
                currencySearchQuery = "",
                isSavingCurrency = true,
                feedback = null,
            )
        }

        viewModelScope.launch {
            try {
                preferencesRepository.setPreferredCurrencyCode(validSpec.code)
                interactionState.update {
                    it.copy(
                        isSavingCurrency = false,
                        feedback = SettingsFeedback.CurrencyUpdated(
                            currencyCode = validSpec.code,
                            currencyDisplayName = validSpec.displayName,
                        ),
                    )
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                interactionState.update {
                    it.copy(
                        isSavingCurrency = false,
                        feedback = SettingsFeedback.CurrencySaveFailed,
                    )
                }
            }
        }
    }

    fun selectTheme(themePreference: ThemePreference) {
        val currentInteraction = interactionState.value
        val currentData = currentDataCache.value ?: return
        if (currentInteraction.isSaving || currentData.themePreference == themePreference) return

        interactionState.update {
            it.copy(
                isSavingTheme = true,
                feedback = null,
            )
        }

        viewModelScope.launch {
            try {
                preferencesRepository.setThemePreference(themePreference)
                interactionState.update {
                    it.copy(
                        isSavingTheme = false,
                        feedback = SettingsFeedback.ThemeUpdated(themePreference),
                    )
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                interactionState.update {
                    it.copy(
                        isSavingTheme = false,
                        feedback = SettingsFeedback.ThemeSaveFailed,
                    )
                }
            }
        }
    }

    fun dismissFeedback() {
        interactionState.update { it.copy(feedback = null) }
    }

    fun retry() {
        interactionState.update { it.copy(feedback = null) }
        retryTrigger.update { it + 1 }
    }
}
