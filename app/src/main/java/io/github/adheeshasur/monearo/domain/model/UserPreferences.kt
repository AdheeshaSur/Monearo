package io.github.adheeshasur.monearo.domain.model

import java.time.YearMonth

data class UserPreferences(
    val preferredCurrencyCode: String?,
    val themePreference: ThemePreference,
    val onboardingCompleted: Boolean,
    val selectedReportingPeriod: YearMonth,
)
