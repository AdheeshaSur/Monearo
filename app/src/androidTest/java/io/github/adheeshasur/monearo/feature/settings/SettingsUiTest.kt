package io.github.adheeshasur.monearo.feature.settings

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.BackgroundDark
import io.github.adheeshasur.monearo.core.design.BackgroundLight
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.core.formatting.AndroidIcuCurrencyAvailabilityFilter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.database.DatabaseMigrations
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.data.repository.DataStorePreferencesRepository
import io.github.adheeshasur.monearo.data.repository.RoomBudgetRepository
import io.github.adheeshasur.monearo.data.repository.RoomCategoryRepository
import io.github.adheeshasur.monearo.data.repository.RoomTransactionRepository
import io.github.adheeshasur.monearo.di.AppContainer
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.Money
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import io.github.adheeshasur.monearo.navigation.AppEntryUiState
import io.github.adheeshasur.monearo.navigation.AppEntryViewModel
import io.github.adheeshasur.monearo.navigation.MonearoApp
import io.github.adheeshasur.monearo.navigation.MonearoRoute
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var testPrefsFile: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var database: MonearoDatabase
    private lateinit var testContainer: AppContainer

    private val fixedToday = LocalDate.of(2026, 5, 20)
    private var fixedNowMillis = 1_779_235_200_000L

    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = fixedToday
        override fun currentYearMonth(): YearMonth = YearMonth.from(fixedToday)
        override fun nowEpochMillis(): Long = fixedNowMillis++
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB_NAME)
        testPrefsFile = File(context.filesDir, "datastore/settings_ui_${System.nanoTime()}.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { testPrefsFile },
        )

        val registry = CurrencyRegistry(
            availabilityFilter = AndroidIcuCurrencyAvailabilityFilter(testClock),
        )
        database = Room.databaseBuilder(context, MonearoDatabase::class.java, TEST_DB_NAME)
            .addMigrations(*DatabaseMigrations.ALL)
            .addCallback(MonearoDatabase.seedCallback(testClock))
            .build()

        val catRepo = RoomCategoryRepository(database, database.categoryDao(), testClock)
        val txRepo = RoomTransactionRepository(database, database.transactionDao(), database.categoryDao(), registry, testClock)
        val budgetRepo = RoomBudgetRepository(database, database.budgetDao(), database.categoryDao(), registry, testClock)
        val prefsRepo = DataStorePreferencesRepository(
            UserPreferencesDataStore(dataStore, testClock),
            registry,
        )

        testContainer = object : AppContainer {
            override val clock = testClock
            override val currencyRegistry = registry
            override val database = this@SettingsUiTest.database
            override val categoryRepository = catRepo
            override val transactionRepository = txRepo
            override val budgetRepository = budgetRepo
            override val preferencesRepository = prefsRepo
        }
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(TEST_DB_NAME)
        testPrefsFile.delete()
    }

    @Test
    fun changingPreferredCurrency_persistsToDataStore_defaultsNewEntries_andLeavesExistingRecordsUnchanged() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name == "Groceries" }

        val eurId = testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(4_250L, "EUR", 2), fixedToday, groceries.id, "Paris market"),
        )
        val jpyId = testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(3_500L, "JPY", 0), fixedToday, groceries.id, "Tokyo lunch"),
        )

        composeRule.setContent {
            MonearoTheme {
                MonearoApp(
                    startDestination = MonearoRoute.Dashboard,
                    appContainer = testContainer,
                )
            }
        }

        // Open Settings and change preferred currency USD -> LKR
        composeRule.onNodeWithContentDescription(context.getString(R.string.cta_open_settings))
            .performClick()
        composeRule.onNodeWithText("USD — US Dollar").assertIsDisplayed()
        composeRule.onNodeWithText("USD — US Dollar").performClick()

        composeRule.onNodeWithText(context.getString(R.string.onboarding_currency_search_label))
            .performTextInput("LKR")
        composeRule.onNodeWithText("LKR — Sri Lankan Rupee").performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("LKR — Sri Lankan Rupee").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(
            context.getString(R.string.settings_feedback_currency_updated, "LKR", "Sri Lankan Rupee"),
        ).assertIsDisplayed()

        // Persisted in DataStore
        val savedPrefs = testContainer.preferencesRepository.observePreferences().first()
        assertEquals("LKR", savedPrefs.preferredCurrencyCode)

        // Existing Room transactions keep original amounts and currencies untouched
        val reloadedEur = testContainer.transactionRepository.getById(eurId)!!
        val reloadedJpy = testContainer.transactionRepository.getById(jpyId)!!
        assertEquals(Money(4_250L, "EUR", 2), reloadedEur.money)
        assertEquals(Money(3_500L, "JPY", 0), reloadedJpy.money)

        // New transaction editor uses new preferred currency by default
        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.cta_add_transaction)).performClick()
        composeRule.onNodeWithText("LKR — Sri Lankan Rupee").assertIsDisplayed()
    }

    @Test
    fun changingThemeInSettings_updatesAppThemeImmediately_andPreservesCategoriesNavigation() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        var observedBackground: Color? = null
        var systemDarkExpected = false

        composeRule.setContent {
            val entryViewModel = remember {
                AppEntryViewModel(
                    preferencesRepository = testContainer.preferencesRepository,
                    currencyRegistry = testContainer.currencyRegistry,
                )
            }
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
                MonearoApp(
                    startDestination = MonearoRoute.Settings,
                    appContainer = testContainer,
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.settings_theme_dark)).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) { observedBackground == BackgroundDark }

        composeRule.onNodeWithText(context.getString(R.string.settings_theme_light)).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) { observedBackground == BackgroundLight }

        composeRule.onNodeWithText(context.getString(R.string.settings_theme_system)).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            observedBackground == (if (systemDarkExpected) BackgroundDark else BackgroundLight)
        }

        // Preserve Manage Categories navigation & Privacy copy
        composeRule.onNodeWithText(context.getString(R.string.settings_body))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.categories_title)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .assertIsDisplayed()
    }

    @Test
    fun preferenceLoadAndSaveErrors_displayRecoverableFeedback() {
        var failLoad = true
        var failSave = true
        val prefsFlow = MutableStateFlow(
            UserPreferences(
                preferredCurrencyCode = "USD",
                themePreference = ThemePreference.SYSTEM,
                onboardingCompleted = true,
                selectedReportingPeriod = YearMonth.of(2026, 5),
            ),
        )
        val flakyPrefsRepo = object : PreferencesRepository {
            override fun observePreferences(): Flow<UserPreferences> = prefsFlow.map { prefs ->
                if (failLoad) throw IOException("Read error")
                prefs
            }

            override suspend fun setPreferredCurrencyCode(currencyCode: String) {
                if (failSave) throw IOException("Write error")
                prefsFlow.value = prefsFlow.value.copy(preferredCurrencyCode = currencyCode)
            }

            override suspend fun completeOnboarding(currencyCode: String) = Unit
            override suspend fun setThemePreference(themePreference: ThemePreference) {
                if (failSave) throw IOException("Write error")
                prefsFlow.value = prefsFlow.value.copy(themePreference = themePreference)
            }

            override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
            override suspend fun setSelectedReportingPeriod(period: YearMonth) = Unit
        }

        val viewModel = SettingsViewModel(
            preferencesRepository = flakyPrefsRepo,
            currencyRegistry = testContainer.currencyRegistry,
        )

        composeRule.setContent {
            MonearoTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onManageCategories = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.settings_error_title)).assertIsDisplayed()

        failLoad = false
        composeRule.onNodeWithText(context.getString(R.string.cta_retry)).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("USD — US Dollar").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText(context.getString(R.string.settings_theme_dark)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_feedback_theme_save_error))
            .assertIsDisplayed()

        failSave = false
        composeRule.onNodeWithText(context.getString(R.string.settings_theme_dark)).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(context.getString(R.string.settings_theme_dark_hint))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private companion object {
        const val TEST_DB_NAME = "monearo_settings_ui_test.db"
    }
}
