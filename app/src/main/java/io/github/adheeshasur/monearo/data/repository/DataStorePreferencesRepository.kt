package io.github.adheeshasur.monearo.data.repository

import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

class DataStorePreferencesRepository(
    private val preferencesDataStore: UserPreferencesDataStore,
    private val currencyRegistry: CurrencyRegistry,
) : PreferencesRepository {

    override fun observePreferences(): Flow<UserPreferences> =
        preferencesDataStore.observePreferences()

    override suspend fun setPreferredCurrencyCode(currencyCode: String) {
        val spec = currencyRegistry.requireByCode(currencyCode)
        preferencesDataStore.setPreferredCurrencyCode(spec.code)
    }

    override suspend fun completeOnboarding(currencyCode: String) {
        val spec = currencyRegistry.requireByCode(currencyCode)
        preferencesDataStore.completeOnboarding(spec.code)
    }

    override suspend fun setThemePreference(themePreference: ThemePreference) {
        preferencesDataStore.setThemePreference(themePreference)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        preferencesDataStore.setOnboardingCompleted(
            completed = completed,
            isValidCurrency = { code -> code != null && currencyRegistry.findByCode(code) != null },
        )
    }

    override suspend fun setSelectedReportingPeriod(period: YearMonth) {
        preferencesDataStore.setSelectedReportingPeriod(period)
    }
}
