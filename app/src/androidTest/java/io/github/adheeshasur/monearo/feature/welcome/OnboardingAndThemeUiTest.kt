package io.github.adheeshasur.monearo.feature.welcome

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.BackgroundDark
import io.github.adheeshasur.monearo.core.design.BackgroundLight
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.core.formatting.AndroidIcuCurrencyAvailabilityFilter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.data.repository.DataStorePreferencesRepository
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.navigation.AppEntryUiState
import io.github.adheeshasur.monearo.navigation.AppEntryViewModel
import io.github.adheeshasur.monearo.navigation.MonearoApp
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class OnboardingAndThemeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var testFile: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var preferencesRepository: DataStorePreferencesRepository
    private lateinit var currencyRegistry: CurrencyRegistry

    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = LocalDate.of(2026, 12, 3)
        override fun currentYearMonth(): YearMonth = YearMonth.of(2026, 12)
        override fun nowEpochMillis(): Long = 1_796_256_000_000L
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        testFile = File(context.filesDir, "datastore/ui_test_prefs_${System.nanoTime()}.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { testFile },
        )
        currencyRegistry = CurrencyRegistry(
            availabilityFilter = AndroidIcuCurrencyAvailabilityFilter(testClock),
        )
        preferencesRepository = DataStorePreferencesRepository(
            preferencesDataStore = UserPreferencesDataStore(dataStore, testClock),
            currencyRegistry = currencyRegistry,
        )
    }

    @After
    fun tearDown() {
        testFile.delete()
    }

    @Test
    fun firstLaunchAllowsSearchableCurrencySelectionAndRemovesWelcomeFromBackStack() = runTest {
        lateinit var navController: NavHostController
        val factory = createFactory()

        composeRule.setContent {
            val entryViewModel = remember { AppEntryViewModel(preferencesRepository, currencyRegistry) }
            val entryState by entryViewModel.uiState.collectAsStateWithLifecycle()
            MonearoTheme {
                when (val state = entryState) {
                    AppEntryUiState.Loading -> Unit
                    is AppEntryUiState.Ready -> {
                        val initialStart = remember { state.startDestination }
                        navController = rememberNavController()
                        MonearoApp(
                            startDestination = initialStart,
                            navController = navController,
                            welcomeViewModelFactory = factory,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.welcome_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_currency_change))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_currency_search_label))
            .performTextInput("LKR")
        composeRule.onNodeWithText("LKR — Sri Lankan Rupee").performClick()
        composeRule.onNodeWithText("LKR — Sri Lankan Rupee").assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.cta_get_started))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.dashboard_empty_title)).assertIsDisplayed()

        composeRule.runOnIdle {
            assertNull(navController.previousBackStackEntry)
        }

        val saved = preferencesRepository.observePreferences().first()
        assertEquals("LKR", saved.preferredCurrencyCode)
        assertTrue(saved.onboardingCompleted)
    }

    @Test
    fun returningUserSkipsOnboardingDirectlyToDashboard() = runTest {
        preferencesRepository.completeOnboarding("EUR")
        val factory = createFactory()

        composeRule.setContent {
            val entryViewModel = remember { AppEntryViewModel(preferencesRepository, currencyRegistry) }
            val entryState by entryViewModel.uiState.collectAsStateWithLifecycle()
            MonearoTheme {
                when (val state = entryState) {
                    AppEntryUiState.Loading -> Unit
                    is AppEntryUiState.Ready -> {
                        val initialStart = remember { state.startDestination }
                        MonearoApp(
                            startDestination = initialStart,
                            welcomeViewModelFactory = factory,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.dashboard_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.welcome_title)).assertDoesNotExist()
    }

    @Test
    fun missingCurrencyWithCompletedFlagRoutesSafelyToWelcome() = runTest {
        dataStore.edit { prefs ->
            prefs[booleanPreferencesKey("onboarding_completed")] = true
        }
        val factory = createFactory()

        composeRule.setContent {
            val entryViewModel = remember { AppEntryViewModel(preferencesRepository, currencyRegistry) }
            val entryState by entryViewModel.uiState.collectAsStateWithLifecycle()
            MonearoTheme {
                when (val state = entryState) {
                    AppEntryUiState.Loading -> Unit
                    is AppEntryUiState.Ready -> {
                        val initialStart = remember { state.startDestination }
                        MonearoApp(
                            startDestination = initialStart,
                            welcomeViewModelFactory = factory,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.welcome_title)).assertIsDisplayed()
    }

    @Test
    fun themePreferenceUpdatesMonearoThemeImmediately() = runTest {
        var observedBackground: Color? = null
        var systemDarkExpected = false

        composeRule.setContent {
            val entryViewModel = remember { AppEntryViewModel(preferencesRepository, currencyRegistry) }
            val entryState by entryViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            systemDarkExpected = systemDark
            val darkTheme = when (val state = entryState) {
                AppEntryUiState.Loading -> systemDark
                is AppEntryUiState.Ready -> when (state.themePreference) {
                    ThemePreference.SYSTEM -> systemDark
                    ThemePreference.LIGHT -> false
                    ThemePreference.DARK -> true
                }
            }
            MonearoTheme(darkTheme = darkTheme) {
                observedBackground = MaterialTheme.colorScheme.background
            }
        }

        composeRule.waitForIdle()
        assertEquals(if (systemDarkExpected) BackgroundDark else BackgroundLight, observedBackground)

        preferencesRepository.setThemePreference(ThemePreference.DARK)
        composeRule.waitUntil(timeoutMillis = 3_000L) { observedBackground == BackgroundDark }

        preferencesRepository.setThemePreference(ThemePreference.LIGHT)
        composeRule.waitUntil(timeoutMillis = 3_000L) { observedBackground == BackgroundLight }

        preferencesRepository.setThemePreference(ThemePreference.SYSTEM)
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            observedBackground == (if (systemDarkExpected) BackgroundDark else BackgroundLight)
        }
    }

    private fun createFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
            modelClass.isAssignableFrom(WelcomeViewModel::class.java) -> {
                WelcomeViewModel(
                    preferencesRepository = preferencesRepository,
                    currencyRegistry = currencyRegistry,
                    localeProvider = { Locale.US },
                ) as T
            }

            else -> throw IllegalArgumentException("Unexpected ViewModel: ${modelClass.name}")
        }
    }
}
