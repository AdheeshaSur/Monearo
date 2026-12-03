package io.github.adheeshasur.monearo.domain.repository

import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    fun observePreferences(): Flow<UserPreferences>

    suspend fun setPreferredCurrencyCode(currencyCode: String)

    suspend fun setThemePreference(themePreference: ThemePreference)

    suspend fun setOnboardingCompleted(completed: Boolean)

    suspend fun setSelectedReportingPeriod(period: YearMonth)
}
