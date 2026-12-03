package io.github.adheeshasur.monearo.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import java.io.IOException
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private const val PREFERENCES_NAME = "monearo_preferences"

val Context.monearoPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = PREFERENCES_NAME,
)

class UserPreferencesDataStore(
    private val dataStore: DataStore<Preferences>,
    private val clock: MonearoClock,
) {

    fun observePreferences(): Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val theme = prefs[KEY_THEME_PREFERENCE]
                ?.let { raw -> runCatching { ThemePreference.valueOf(raw) }.getOrNull() }
                ?: ThemePreference.SYSTEM

            val selectedPeriod = prefs[KEY_SELECTED_REPORTING_PERIOD]
                ?.let { raw -> runCatching { YearMonth.parse(raw) }.getOrNull() }
                ?: clock.currentYearMonth()

            UserPreferences(
                preferredCurrencyCode = prefs[KEY_PREFERRED_CURRENCY_CODE],
                themePreference = theme,
                onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
                selectedReportingPeriod = selectedPeriod,
            )
        }

    suspend fun setPreferredCurrencyCode(currencyCode: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PREFERRED_CURRENCY_CODE] = currencyCode
        }
    }

    suspend fun completeOnboarding(currencyCode: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PREFERRED_CURRENCY_CODE] = currencyCode
            prefs[KEY_ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun setThemePreference(themePreference: ThemePreference) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_PREFERENCE] = themePreference.name
        }
    }

    suspend fun setOnboardingCompleted(
        completed: Boolean,
        isValidCurrency: (String?) -> Boolean = { !it.isNullOrBlank() },
    ) {
        dataStore.edit { prefs ->
            if (completed) {
                val savedCode = prefs[KEY_PREFERRED_CURRENCY_CODE]
                require(isValidCurrency(savedCode)) {
                    "Cannot mark onboarding complete without a valid preferred currency"
                }
            }
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setSelectedReportingPeriod(period: YearMonth) {
        dataStore.edit { prefs ->
            prefs[KEY_SELECTED_REPORTING_PERIOD] = period.toString()
        }
    }

    private companion object {
        val KEY_PREFERRED_CURRENCY_CODE = stringPreferencesKey("preferred_currency_code")
        val KEY_THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_SELECTED_REPORTING_PERIOD = stringPreferencesKey("selected_reporting_period")
    }
}
