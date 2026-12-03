package io.github.adheeshasur.monearo.fakes

import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update

class FakePreferencesRepository(
    initialPreferences: UserPreferences? = UserPreferences(
        preferredCurrencyCode = null,
        themePreference = ThemePreference.SYSTEM,
        onboardingCompleted = false,
        selectedReportingPeriod = YearMonth.of(2026, 12),
    ),
    private val currencyRegistry: CurrencyRegistry = CurrencyRegistry(),
) : PreferencesRepository {

    private val state = MutableStateFlow(initialPreferences)
    var completeOnboardingError: Throwable? = null

    fun emitPreferences(preferences: UserPreferences) {
        state.value = preferences
    }

    fun currentPreferencesOrNull(): UserPreferences? = state.value

    override fun observePreferences(): Flow<UserPreferences> = state.asStateFlow().filterNotNull()

    override suspend fun setPreferredCurrencyCode(currencyCode: String) {
        val spec = currencyRegistry.requireByCode(currencyCode)
        state.update { current ->
            requireNotNull(current).copy(preferredCurrencyCode = spec.code)
        }
    }

    override suspend fun completeOnboarding(currencyCode: String) {
        completeOnboardingError?.let { throw it }
        val spec = currencyRegistry.requireByCode(currencyCode)
        state.update { current ->
            requireNotNull(current).copy(
                preferredCurrencyCode = spec.code,
                onboardingCompleted = true,
            )
        }
    }

    override suspend fun setThemePreference(themePreference: ThemePreference) {
        state.update { current ->
            requireNotNull(current).copy(themePreference = themePreference)
        }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        state.update { current ->
            val currentPrefs = requireNotNull(current)
            if (completed) {
                val code = currentPrefs.preferredCurrencyCode
                require(code != null && currencyRegistry.findByCode(code) != null) {
                    "Cannot complete onboarding without a valid currency"
                }
            }
            currentPrefs.copy(onboardingCompleted = completed)
        }
    }

    override suspend fun setSelectedReportingPeriod(period: YearMonth) {
        state.update { current ->
            requireNotNull(current).copy(selectedReportingPeriod = period)
        }
    }
}
