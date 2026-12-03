package io.github.adheeshasur.monearo.navigation

import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.fakes.FakePreferencesRepository
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppEntryViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val currencyRegistry = CurrencyRegistry()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startsInLoadingAndRoutesNewUserToWelcome() = runTest {
        val repo = FakePreferencesRepository(initialPreferences = null, currencyRegistry = currencyRegistry)
        val viewModel = AppEntryViewModel(repo, currencyRegistry)

        assertEquals(AppEntryUiState.Loading, viewModel.uiState.value)

        val collectJob = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }
        repo.emitPreferences(
            UserPreferences(
                preferredCurrencyCode = null,
                themePreference = ThemePreference.SYSTEM,
                onboardingCompleted = false,
                selectedReportingPeriod = YearMonth.of(2026, 12),
            ),
        )
        advanceUntilIdle()

        assertEquals(
            AppEntryUiState.Ready(
                themePreference = ThemePreference.SYSTEM,
                startDestination = MonearoRoute.Welcome,
            ),
            viewModel.uiState.value,
        )
        collectJob.cancel()
    }

    @Test
    fun returningUserWithValidCurrencySkipsOnboardingAndAppliesThemeChanges() = runTest {
        val repo = FakePreferencesRepository(
            initialPreferences = UserPreferences(
                preferredCurrencyCode = "LKR",
                themePreference = ThemePreference.DARK,
                onboardingCompleted = true,
                selectedReportingPeriod = YearMonth.of(2026, 12),
            ),
            currencyRegistry = currencyRegistry,
        )
        val viewModel = AppEntryViewModel(repo, currencyRegistry)

        val ready = viewModel.uiState.first { it is AppEntryUiState.Ready } as AppEntryUiState.Ready
        assertEquals(MonearoRoute.Dashboard, ready.startDestination)
        assertEquals(ThemePreference.DARK, ready.themePreference)

        val collectJob = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }
        repo.setThemePreference(ThemePreference.LIGHT)
        advanceUntilIdle()
        assertEquals(
            AppEntryUiState.Ready(
                themePreference = ThemePreference.LIGHT,
                startDestination = MonearoRoute.Dashboard,
            ),
            viewModel.uiState.value,
        )
        collectJob.cancel()
    }

    @Test
    fun onboardingCompletedWithMissingOrObsoleteCurrencyFallsBackToWelcome() = runTest {
        val repo = FakePreferencesRepository(
            initialPreferences = UserPreferences(
                preferredCurrencyCode = "DEM",
                themePreference = ThemePreference.SYSTEM,
                onboardingCompleted = true,
                selectedReportingPeriod = YearMonth.of(2026, 12),
            ),
            currencyRegistry = currencyRegistry,
        )
        val viewModel = AppEntryViewModel(repo, currencyRegistry)

        val ready = viewModel.uiState.first { it is AppEntryUiState.Ready } as AppEntryUiState.Ready
        assertEquals(MonearoRoute.Welcome, ready.startDestination)
    }
}
