package io.github.adheeshasur.monearo.feature.dashboard

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.core.formatting.AndroidIcuCurrencyAvailabilityFilter
import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.database.DatabaseMigrations
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.data.repository.DataStorePreferencesRepository
import io.github.adheeshasur.monearo.data.repository.RoomBudgetRepository
import io.github.adheeshasur.monearo.data.repository.RoomCategoryRepository
import io.github.adheeshasur.monearo.data.repository.RoomTransactionRepository
import io.github.adheeshasur.monearo.di.AppContainer
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.Money
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository
import io.github.adheeshasur.monearo.navigation.MonearoApp
import io.github.adheeshasur.monearo.navigation.MonearoRoute
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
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
class DashboardUiTest {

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
        testPrefsFile = File(context.filesDir, "datastore/dashboard_ui_${System.nanoTime()}.preferences_pb")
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
            override val database = this@DashboardUiTest.database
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

    private fun launchDashboardRoot() {
        composeRule.setContent {
            MonearoTheme {
                MonearoApp(
                    startDestination = MonearoRoute.Dashboard,
                    appContainer = testContainer,
                )
            }
        }
    }

    private fun monthTitle(month: YearMonth): String =
        "${month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())} ${month.year}"

    @Test
    fun emptyLedger_showsWelcomeEmptyStateAndAddAction() {
        launchDashboardRoot()

        composeRule.onNodeWithText(context.getString(R.string.dashboard_empty_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.cta_add_transaction))
            .assertIsDisplayed()
    }

    @Test
    fun multiCurrencyAndCategorySpending_rendersSeparateCurrencySectionsAndArchivedCategory() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name == "Groceries" }
        val archivedCategory = testContainer.categoryRepository.createCategory(
            name = "Legacy Dining",
            type = TransactionType.EXPENSE,
        )
        val salary = testContainer.categoryRepository
            .observeCategories(TransactionType.INCOME, includeArchived = false)
            .first()
            .first { it.name == "Salary" }

        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.INCOME, Money(200_000L, "USD", 2), LocalDate.of(2026, 5, 1), salary.id, "May salary"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(60_000L, "USD", 2), LocalDate.of(2026, 5, 5), groceries.id, "Supermarket"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(40_000L, "USD", 2), LocalDate.of(2026, 5, 10), archivedCategory.id, "Old dinner"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(5_000L, "JPY", 0), LocalDate.of(2026, 5, 12), groceries.id, "Kyoto ramen"),
        )
        testContainer.categoryRepository.setArchived(archivedCategory.id, archived = true)

        launchDashboardRoot()

        composeRule.onNodeWithText(monthTitle(YearMonth.of(2026, 5))).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.dashboard_next_month))
            .assertIsNotEnabled()

        val jpyHeader = context.getString(
            R.string.dashboard_currency_header,
            "JPY",
            testContainer.currencyRegistry.findByCode("JPY")!!.displayName,
        )
        val usdHeader = context.getString(
            R.string.dashboard_currency_header,
            "USD",
            testContainer.currencyRegistry.findByCode("USD")!!.displayName,
        )
        composeRule.onNodeWithText(jpyHeader).assertIsDisplayed()
        composeRule.onNodeWithText(usdHeader).performScrollTo().assertIsDisplayed()

        val formattedNetUsd = "+${MoneyFormatter.format(Money(100_000L, "USD", 2))}"
        composeRule.onNodeWithText(formattedNetUsd).performScrollTo().assertIsDisplayed()

        val groceriesBreakdown = context.getString(
            R.string.dashboard_category_amount_percent,
            MoneyFormatter.format(Money(60_000L, "USD", 2)),
            "60%",
        )
        val archivedBreakdown = context.getString(
            R.string.dashboard_category_amount_percent,
            MoneyFormatter.format(Money(40_000L, "USD", 2)),
            "40%",
        )
        composeRule.onNodeWithText(groceriesBreakdown).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(archivedBreakdown).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Legacy Dining").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Old dinner"))
        composeRule.onNodeWithText("Old dinner").assertIsDisplayed()
    }

    @Test
    fun addTransaction_fromDashboard_savesAndReturnsWithUpdatedSummary() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        launchDashboardRoot()

        composeRule.onNodeWithText(context.getString(R.string.dashboard_empty_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.cta_add_transaction))
            .performClick()

        composeRule.onNodeWithText(context.getString(R.string.transaction_editor_add_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.transaction_amount_label))
            .performTextInput("42.50")
        composeRule.onNodeWithText(context.getString(R.string.transaction_category_placeholder))
            .performClick()
        composeRule.onNodeWithText("Groceries").performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_note_label))
            .performScrollTo()
            .performTextInput("Quick bakery stop")
        composeRule.onNodeWithText(context.getString(R.string.transaction_save))
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Quick bakery stop").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(monthTitle(YearMonth.of(2026, 5))).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.dashboard_net_status_deficit))
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("-${MoneyFormatter.format(Money(4_250L, "USD", 2))}")
            .assertCountEquals(2)
    }

    @Test
    fun monthNavigation_showsPreviousMonthAndEmptySelectedMonthState() = runTest {
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first()

        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(2_500L, "USD", 2), LocalDate.of(2026, 4, 15), groceries.id, "April market"),
        )

        launchDashboardRoot()

        // Current month (May 2026) has 0 transactions while ledger has April transaction
        composeRule.onNodeWithText(
            context.getString(R.string.dashboard_empty_period_title, monthTitle(YearMonth.of(2026, 5))),
        ).assertIsDisplayed()

        // Navigate back to April 2026 -> displays April spending and Recent transaction
        composeRule.onNodeWithContentDescription(context.getString(R.string.dashboard_previous_month))
            .performClick()

        val aprilFormatted = "-${MoneyFormatter.format(Money(2_500L, "USD", 2))}"
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(aprilFormatted).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(monthTitle(YearMonth.of(2026, 4))).assertIsDisplayed()
        composeRule.onNodeWithText("April market").performScrollTo().assertIsDisplayed()

        // Return to current month via quick action
        composeRule.onNodeWithText(context.getString(R.string.dashboard_return_current_month))
            .performClick()
        composeRule.onNodeWithText(monthTitle(YearMonth.of(2026, 5))).assertIsDisplayed()
    }

    @Test
    fun recentTransactions_capsAtFive_supportsViewAllAndEditRoundTripPreservingMonth() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first()

        // Insert 7 April transactions so May is empty, April shows data, and Recent caps at 5
        for (day in 1..7) {
            testContainer.transactionRepository.addTransaction(
                TransactionDraft(
                    type = TransactionType.EXPENSE,
                    money = Money(day * 1_000L, "USD", 2),
                    transactionDate = LocalDate.of(2026, 4, day),
                    categoryId = groceries.id,
                    note = "April item $day",
                ),
            )
        }

        // Also assert Room LIMIT 5 query directly
        val limitedRecent = testContainer.transactionRepository.observeRecentTransactions(5).first()
        assertEquals(5, limitedRecent.size)
        assertEquals(
            listOf("April item 7", "April item 6", "April item 5", "April item 4", "April item 3"),
            limitedRecent.map { it.note },
        )

        launchDashboardRoot()

        // Switch Dashboard to April 2026 before tapping a recent item
        composeRule.onNodeWithContentDescription(context.getString(R.string.dashboard_previous_month))
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("April item 7").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, composeRule.onAllNodesWithText("April item 1").fetchSemanticsNodes().size)

        // Tap most recent transaction -> opens Editor -> save updated amount -> returns to April Dashboard
        composeRule.onNodeWithText("April item 7").performScrollTo().performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_editor_edit_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.transaction_amount_label))
            .performTextClearance()
        composeRule.onNodeWithText(context.getString(R.string.transaction_amount_label))
            .performTextInput("95.00")
        composeRule.onNodeWithText(context.getString(R.string.transaction_save_changes))
            .performClick()

        val updatedRowAmount = "-${MoneyFormatter.format(Money(9_500L, "USD", 2))}"
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(updatedRowAmount).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(monthTitle(YearMonth.of(2026, 4))).assertIsDisplayed()

        // Tap View All -> navigates to Transactions screen showing all 7 transactions
        composeRule.onNodeWithText(context.getString(R.string.dashboard_view_all))
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(context.getString(R.string.transactions_search_label))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun repositoryError_displaysErrorCardAndRetryRecovers() = runTest {
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first()
        val sampleTx = Transaction(
            id = 1L,
            type = TransactionType.EXPENSE,
            money = Money(1_500L, "USD", 2),
            transactionDate = fixedToday,
            categoryId = groceries.id,
            note = "Recovered expense",
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
        )
        var shouldFail = true
        val itemsFlow = MutableStateFlow(listOf(sampleTx))
        val flakyRepo = object : TransactionRepository {
            override fun observeTransactions(filter: TransactionFilter): Flow<List<Transaction>> =
                itemsFlow.map { list ->
                    if (shouldFail) throw IOException("Read error")
                    list
                }

            override fun observeRecentTransactions(limit: Int): Flow<List<Transaction>> =
                itemsFlow.map { list ->
                    if (shouldFail) throw IOException("Read error")
                    list.take(limit)
                }

            override fun observeTransactionCount(): Flow<Int> =
                itemsFlow.map { list ->
                    if (shouldFail) throw IOException("Read error")
                    list.size
                }

            override fun observeDistinctCurrencyCodes(): Flow<List<String>> =
                itemsFlow.map { list ->
                    if (shouldFail) throw IOException("Read error")
                    list.map { it.money.currencyCode }.distinct()
                }

            override fun observeById(id: Long): Flow<Transaction?> = itemsFlow.map { it.firstOrNull() }
            override suspend fun getById(id: Long): Transaction? = null
            override suspend fun addTransaction(draft: TransactionDraft): Long = 1L
            override suspend fun updateTransaction(id: Long, draft: TransactionDraft) = Unit
            override suspend fun deleteTransaction(id: Long) = Unit
        }

        val viewModel = DashboardViewModel(
            transactionRepository = flakyRepo,
            categoryRepository = testContainer.categoryRepository,
            currencyRegistry = testContainer.currencyRegistry,
            clock = testClock,
        )

        composeRule.setContent {
            MonearoTheme {
                DashboardScreen(
                    viewModel = viewModel,
                    onAddTransaction = {},
                    onEditTransaction = {},
                    onViewAllTransactions = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.dashboard_error_title))
            .assertIsDisplayed()

        shouldFail = false
        composeRule.onNodeWithText(context.getString(R.string.cta_retry)).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Recovered expense").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val TEST_DB_NAME = "monearo_dashboard_ui_test.db"
    }
}
