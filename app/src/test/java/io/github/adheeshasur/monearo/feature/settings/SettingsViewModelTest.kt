package io.github.adheeshasur.monearo.feature.settings

import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.fakes.FakePreferencesRepository
import java.io.IOException
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
class SettingsViewModelTest {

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

    private fun createViewModel(
        prefs: UserPreferences? = UserPreferences(
            preferredCurrencyCode = "USD",
            themePreference = ThemePreference.SYSTEM,
            onboardingCompleted = true,
            selectedReportingPeriod = YearMonth.of(2026, 5),
        ),
        repo: FakePreferencesRepository = FakePreferencesRepository(prefs, currencyRegistry),
    ): SettingsViewModel = SettingsViewModel(
        preferencesRepository = repo,
        currencyRegistry = currencyRegistry,
        localeProvider = { Locale.US },
    )

    private fun TestScope.collectUiState(viewModel: SettingsViewModel) {
        backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect()
        }
    }

    @Test
    fun loadsPreferredCurrencyAndTheme_andFallsBackToLocaleWhenUnset() = runTest {
        val loadedVm = createViewModel(
            UserPreferences("LKR", ThemePreference.DARK, true, YearMonth.of(2026, 5)),
        )
        collectUiState(loadedVm)
        runCurrent()

        val data = loadedVm.uiState.value.contentState as SettingsContentState.Data
        assertEquals("LKR", data.selectedCurrency.code)
        assertEquals(ThemePreference.DARK, data.themePreference)

        val fallbackVm = createViewModel(
            UserPreferences(null, ThemePreference.SYSTEM, false, YearMonth.of(2026, 5)),
        )
        collectUiState(fallbackVm)
        runCurrent()
        val fallbackData = fallbackVm.uiState.value.contentState as SettingsContentState.Data
        assertEquals("USD", fallbackData.selectedCurrency.code)
    }

    @Test
    fun currencySelection_filtersSearch_persistsToRepository_andSkipsUnchanged() = runTest {
        val repo = FakePreferencesRepository(
            UserPreferences("USD", ThemePreference.SYSTEM, true, YearMonth.of(2026, 5)),
            currencyRegistry,
        )
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        viewModel.openCurrencyPicker()
        assertTrue(viewModel.uiState.value.isCurrencyPickerVisible)

        viewModel.onCurrencySearchQueryChanged("LKR")
        assertEquals(listOf("LKR"), viewModel.uiState.value.filteredCurrencies.map { it.code })

        // Selecting currently active currency is a no-op
        val usd = currencyRegistry.requireByCode("USD")
        viewModel.selectCurrency(usd)
        runCurrent()
        assertEquals(0, repo.setPreferredCurrencyCallCount)
        assertFalse(viewModel.uiState.value.isCurrencyPickerVisible)

        // Selecting new currency persists via PreferencesRepository
        viewModel.openCurrencyPicker()
        val lkr = currencyRegistry.requireByCode("LKR")
        viewModel.selectCurrency(lkr)
        runCurrent()

        assertEquals(1, repo.setPreferredCurrencyCallCount)
        assertEquals("LKR", repo.currentPreferencesOrNull()?.preferredCurrencyCode)
        val data = viewModel.uiState.value.contentState as SettingsContentState.Data
        assertEquals("LKR", data.selectedCurrency.code)
        assertEquals(
            SettingsFeedback.CurrencyUpdated("LKR", lkr.displayName),
            viewModel.uiState.value.feedback,
        )
    }

    @Test
    fun themePreference_switchesBetweenSystemLightAndDark() = runTest {
        val repo = FakePreferencesRepository(
            UserPreferences("USD", ThemePreference.SYSTEM, true, YearMonth.of(2026, 5)),
            currencyRegistry,
        )
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        viewModel.selectTheme(ThemePreference.DARK)
        runCurrent()
        assertEquals(ThemePreference.DARK, repo.currentPreferencesOrNull()?.themePreference)
        assertEquals(SettingsFeedback.ThemeUpdated(ThemePreference.DARK), viewModel.uiState.value.feedback)

        viewModel.selectTheme(ThemePreference.LIGHT)
        runCurrent()
        assertEquals(ThemePreference.LIGHT, repo.currentPreferencesOrNull()?.themePreference)
        assertEquals(SettingsFeedback.ThemeUpdated(ThemePreference.LIGHT), viewModel.uiState.value.feedback)

        viewModel.selectTheme(ThemePreference.SYSTEM)
        runCurrent()
        assertEquals(ThemePreference.SYSTEM, repo.currentPreferencesOrNull()?.themePreference)
        assertEquals(SettingsFeedback.ThemeUpdated(ThemePreference.SYSTEM), viewModel.uiState.value.feedback)
        assertEquals(3, repo.setThemePreferenceCallCount)
    }

    @Test
    fun currencyAndThemeSaveFailures_showRecoverableErrorAndPreservePreviousValues() = runTest {
        val repo = FakePreferencesRepository(
            UserPreferences("USD", ThemePreference.LIGHT, true, YearMonth.of(2026, 5)),
            currencyRegistry,
        ).apply {
            setPreferredCurrencyError = IOException("Disk write failed")
            setThemePreferenceError = IOException("Disk write failed")
        }
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        viewModel.openCurrencyPicker()
        viewModel.selectCurrency(currencyRegistry.requireByCode("JPY"))
        runCurrent()

        assertEquals(SettingsFeedback.CurrencySaveFailed, viewModel.uiState.value.feedback)
        assertEquals("USD", repo.currentPreferencesOrNull()?.preferredCurrencyCode)
        assertFalse(viewModel.uiState.value.isSaving)

        viewModel.dismissFeedback()
        assertNull(viewModel.uiState.value.feedback)

        viewModel.selectTheme(ThemePreference.DARK)
        runCurrent()

        assertEquals(SettingsFeedback.ThemeSaveFailed, viewModel.uiState.value.feedback)
        assertEquals(ThemePreference.LIGHT, repo.currentPreferencesOrNull()?.themePreference)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun concurrentSaveGuard_blocksDuplicateSavesWhileRequestInFlight() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakePreferencesRepository(
            UserPreferences("USD", ThemePreference.SYSTEM, true, YearMonth.of(2026, 5)),
            currencyRegistry,
        ).apply {
            pendingSaveGate = gate
        }
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        viewModel.selectCurrency(currencyRegistry.requireByCode("EUR"))
        assertTrue(viewModel.uiState.value.isSaving)

        // Second currency or theme save while first is in flight is ignored
        viewModel.selectCurrency(currencyRegistry.requireByCode("LKR"))
        viewModel.selectTheme(ThemePreference.DARK)
        assertEquals(1, repo.setPreferredCurrencyCallCount)
        assertEquals(0, repo.setThemePreferenceCallCount)

        gate.complete(Unit)
        runCurrent()

        assertFalse(viewModel.uiState.value.isSaving)
        assertEquals("EUR", repo.currentPreferencesOrNull()?.preferredCurrencyCode)
        assertEquals(ThemePreference.SYSTEM, repo.currentPreferencesOrNull()?.themePreference)
    }

    @Test
    fun preferenceLoadError_displaysErrorAndRetryRecovers() = runTest {
        val repo = FakePreferencesRepository(
            UserPreferences("USD", ThemePreference.SYSTEM, true, YearMonth.of(2026, 5)),
            currencyRegistry,
        ).apply {
            observeError = IOException("Corrupted prefs")
        }
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        assertEquals(SettingsContentState.Error, viewModel.uiState.value.contentState)

        repo.observeError = null
        viewModel.retry()
        runCurrent()

        val data = viewModel.uiState.value.contentState as SettingsContentState.Data
        assertEquals("USD", data.selectedCurrency.code)
        assertEquals(ThemePreference.SYSTEM, data.themePreference)
    }
}
