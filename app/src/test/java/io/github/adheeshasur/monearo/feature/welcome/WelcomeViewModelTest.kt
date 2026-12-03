package io.github.adheeshasur.monearo.feature.welcome

import io.github.adheeshasur.monearo.domain.money.CurrencyAvailabilityFilter
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.CurrencySpec
import io.github.adheeshasur.monearo.fakes.FakePreferencesRepository
import java.io.IOException
import java.util.Currency
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {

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
    fun preselectsDeviceLocaleCurrencyAndFallsBackSafely() {
        val repo = FakePreferencesRepository(currencyRegistry = currencyRegistry)
        val japanVm = WelcomeViewModel(repo, currencyRegistry) { Locale.JAPAN }
        assertEquals("JPY", japanVm.uiState.value.selectedCurrency.code)

        val fallbackVm = WelcomeViewModel(repo, currencyRegistry) { Locale.ROOT }
        assertEquals("USD", fallbackVm.uiState.value.selectedCurrency.code)
    }

    @Test
    fun searchFiltersByCodeAndNameAndManualSelectionClearsQuery() {
        val repo = FakePreferencesRepository(currencyRegistry = currencyRegistry)
        val viewModel = WelcomeViewModel(repo, currencyRegistry) { Locale.US }

        viewModel.onSearchQueryChanged("lkr")
        assertTrue(viewModel.uiState.value.filteredCurrencies.any { it.code == "LKR" })

        viewModel.onSearchQueryChanged("Kuwaiti")
        assertEquals(listOf("KWD"), viewModel.uiState.value.filteredCurrencies.map { it.code })

        val lkr = currencyRegistry.requireByCode("LKR")
        viewModel.onCurrencySelected(lkr)
        assertEquals(lkr, viewModel.uiState.value.selectedCurrency)
        assertEquals("", viewModel.uiState.value.searchQuery)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun completeOnboardingPersistsAtomicallyAndNavigates() = runTest {
        val repo = FakePreferencesRepository(currencyRegistry = currencyRegistry)
        val viewModel = WelcomeViewModel(repo, currencyRegistry) { Locale.US }
        viewModel.onCurrencySelected(currencyRegistry.requireByCode("EUR"))

        var navigationCount = 0
        val navJob = backgroundScope.launch(testDispatcher) {
            viewModel.navigateToDashboard.collect { navigationCount++ }
        }

        viewModel.completeOnboarding()
        advanceUntilIdle()

        assertEquals(1, navigationCount)
        val prefs = repo.currentPreferencesOrNull()!!
        assertEquals("EUR", prefs.preferredCurrencyCode)
        assertTrue(prefs.onboardingCompleted)
        assertFalse(viewModel.uiState.value.isSaving)
        assertNull(viewModel.uiState.value.error)
        navJob.cancel()
    }

    @Test
    fun saveFailureKeepsUserOnOnboardingWithRecoverableError() = runTest {
        val repo = FakePreferencesRepository(currencyRegistry = currencyRegistry).apply {
            completeOnboardingError = IOException("Disk full")
        }
        val viewModel = WelcomeViewModel(repo, currencyRegistry) { Locale.US }

        var navigationCount = 0
        val navJob = backgroundScope.launch(testDispatcher) {
            viewModel.navigateToDashboard.collect { navigationCount++ }
        }

        viewModel.completeOnboarding()
        advanceUntilIdle()

        assertEquals(0, navigationCount)
        assertFalse(viewModel.uiState.value.isSaving)
        assertEquals(WelcomeError.SAVE_FAILED, viewModel.uiState.value.error)
        assertFalse(repo.currentPreferencesOrNull()!!.onboardingCompleted)
        assertNull(repo.currentPreferencesOrNull()!!.preferredCurrencyCode)

        // Retry after storage recovers
        repo.completeOnboardingError = null
        viewModel.completeOnboarding()
        advanceUntilIdle()

        assertEquals(1, navigationCount)
        assertTrue(repo.currentPreferencesOrNull()!!.onboardingCompleted)
        assertEquals("USD", repo.currentPreferencesOrNull()!!.preferredCurrencyCode)
        navJob.cancel()
    }

    @Test
    fun invalidCurrencyPreventsOnboardingCompletion() = runTest {
        val restrictedRegistry = CurrencyRegistry(
            availableCurrencies = setOf(Currency.getInstance("USD")),
            availabilityFilter = CurrencyAvailabilityFilter { it == "USD" },
        )
        val repo = FakePreferencesRepository(currencyRegistry = restrictedRegistry)
        val viewModel = WelcomeViewModel(repo, restrictedRegistry) { Locale.US }

        viewModel.onCurrencySelected(CurrencySpec("DEM", 2, "German Mark"))
        viewModel.completeOnboarding()
        advanceUntilIdle()

        assertEquals(WelcomeError.INVALID_CURRENCY, viewModel.uiState.value.error)
        assertFalse(repo.currentPreferencesOrNull()!!.onboardingCompleted)
        assertNull(repo.currentPreferencesOrNull()!!.preferredCurrencyCode)
    }
}
