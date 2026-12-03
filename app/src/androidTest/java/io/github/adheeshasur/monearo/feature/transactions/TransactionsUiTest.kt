package io.github.adheeshasur.monearo.feature.transactions

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import io.github.adheeshasur.monearo.core.formatting.DateFormatter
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TransactionsUiTest {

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
        testPrefsFile = File(context.filesDir, "datastore/tx_history_ui_${System.nanoTime()}.preferences_pb")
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
            override val database = this@TransactionsUiTest.database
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

    private fun launchTransactionsRoot() {
        composeRule.setContent {
            MonearoTheme {
                MonearoApp(
                    startDestination = MonearoRoute.Transactions,
                    appContainer = testContainer,
                )
            }
        }
    }

    @Test
    fun emptyLedger_showsEmptyMessageAndAddButton() {
        launchTransactionsRoot()

        composeRule.onNodeWithText(context.getString(R.string.transactions_empty_body))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.cta_add_transaction))
            .assertIsDisplayed()
    }

    @Test
    fun populatedLedger_displaysSignTypeLabelCurrencyCodeAndArchivedBadge() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name == "Groceries" }
        val archivedIncome = testContainer.categoryRepository.createCategory(
            name = "Legacy Grant",
            type = TransactionType.INCOME,
        )
        val kwdTxMoney = Money(1_250L, "KWD", 3)
        val jpyTxMoney = Money(5_000L, "JPY", 0)

        testContainer.transactionRepository.addTransaction(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                money = kwdTxMoney,
                transactionDate = LocalDate.of(2026, 5, 18),
                categoryId = groceries.id,
                note = "Imported spices",
            ),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(
                type = TransactionType.INCOME,
                money = jpyTxMoney,
                transactionDate = LocalDate.of(2026, 5, 15),
                categoryId = archivedIncome.id,
                note = "Spring stipend",
            ),
        )
        // Archive category after transaction already references it
        testContainer.categoryRepository.setArchived(archivedIncome.id, archived = true)

        launchTransactionsRoot()

        val expectedKwdAmount = "-${MoneyFormatter.format(kwdTxMoney)}"
        val expectedJpyAmount = "+${MoneyFormatter.format(jpyTxMoney)}"
        val expectedKwdSubtitle = context.getString(
            R.string.transactions_row_type_date,
            context.getString(R.string.transaction_type_expense),
            DateFormatter.formatMedium(LocalDate.of(2026, 5, 18)),
        )
        val expectedJpySubtitle = context.getString(
            R.string.transactions_row_type_date,
            context.getString(R.string.transaction_type_income),
            DateFormatter.formatMedium(LocalDate.of(2026, 5, 15)),
        )

        composeRule.onNodeWithText("Groceries").assertIsDisplayed()
        composeRule.onNodeWithText(expectedKwdAmount).assertIsDisplayed()
        composeRule.onNodeWithText("KWD").assertIsDisplayed()
        composeRule.onNodeWithText(expectedKwdSubtitle).assertIsDisplayed()
        composeRule.onNodeWithText("Imported spices").assertIsDisplayed()

        composeRule.onNodeWithText("Legacy Grant").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.transaction_category_archived_badge)).assertIsDisplayed()
        composeRule.onNodeWithText(expectedJpyAmount).assertIsDisplayed()
        composeRule.onNodeWithText("JPY").assertIsDisplayed()
        composeRule.onNodeWithText(expectedJpySubtitle).assertIsDisplayed()
    }

    @Test
    fun noteSearch_filtersResultsAndClearSearchRestoresAll() = runTest {
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first()

        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(1_000L, "USD", 2), fixedToday, groceries.id, "Weekly bakery run"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(2_200L, "USD", 2), fixedToday.minusDays(1), groceries.id, "Hardware store"),
        )

        launchTransactionsRoot()

        composeRule.onNodeWithText("Weekly bakery run").assertIsDisplayed()
        composeRule.onNodeWithText("Hardware store").assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.transactions_search_label))
            .performTextInput("bakery")

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Hardware store").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Weekly bakery run").assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(R.string.transactions_clear_search))
            .performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Hardware store").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Weekly bakery run").assertIsDisplayed()
    }

    @Test
    fun combinableFilters_showNoMatchesAndClearAllFiltersRestores() = runTest {
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name == "Groceries" }
        val salary = testContainer.categoryRepository
            .observeCategories(TransactionType.INCOME, includeArchived = false)
            .first()
            .first()

        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(1_500L, "USD", 2), LocalDate.of(2026, 5, 19), groceries.id, "Salad greens"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.INCOME, Money(8_000L, "LKR", 2), LocalDate.of(2026, 4, 28), salary.id, "April pay"),
        )

        launchTransactionsRoot()

        // Narrow by Type = Expense, then Currency = LKR -> 0 matches
        composeRule.onNodeWithText(context.getString(R.string.transactions_filter_type_expense)).performClick()
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            composeRule.onAllNodesWithText("April pay").fetchSemanticsNodes().isEmpty()
        }

        composeRule.onNodeWithText(context.getString(R.string.transactions_filter_currency)).performClick()
        composeRule.onNode(hasAnyAncestor(isDialog()) and hasText("LKR", substring = true)).performClick()

        composeRule.onNodeWithText(context.getString(R.string.transactions_no_matches_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.transactions_clear_all_filters)).performClick()

        composeRule.onNodeWithText("Salad greens").assertIsDisplayed()
        composeRule.onNodeWithText("April pay").assertIsDisplayed()
    }

    @Test
    fun monthAndCategoryFilters_filterTransactionsAccurately() = runTest {
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name == "Groceries" }
        val transport = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name != "Groceries" }

        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(1_500L, "USD", 2), LocalDate.of(2026, 5, 10), groceries.id, "May food"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(2_500L, "USD", 2), LocalDate.of(2026, 4, 10), groceries.id, "April food"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(3_500L, "USD", 2), LocalDate.of(2026, 5, 12), transport.id, "May bus"),
        )

        launchTransactionsRoot()

        composeRule.onNodeWithText(context.getString(R.string.transactions_filter_category)).performClick()
        composeRule.onNode(hasAnyAncestor(isDialog()) and hasText(groceries.name)).performClick()

        composeRule.waitUntil(timeoutMillis = 2_000L) {
            composeRule.onAllNodesWithText("May bus").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("May food").assertIsDisplayed()
        composeRule.onNodeWithText("April food").assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.transactions_filter_month)).performClick()
        val aprilLabel = LocalDate.of(2026, 4, 1).month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        composeRule.onNode(hasAnyAncestor(isDialog()) and hasText(aprilLabel)).performClick()

        composeRule.waitUntil(timeoutMillis = 2_000L) {
            composeRule.onAllNodesWithText("May food").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("April food").assertIsDisplayed()
    }

    @Test
    fun tapTransaction_editAndSave_returnsWithSearchAndFiltersPreserved() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name == "Groceries" }
        val salary = testContainer.categoryRepository
            .observeCategories(TransactionType.INCOME, includeArchived = false)
            .first()
            .first()

        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.EXPENSE, Money(1_200L, "USD", 2), LocalDate.of(2026, 5, 19), groceries.id, "Coffee beans"),
        )
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(TransactionType.INCOME, Money(40_000L, "USD", 2), LocalDate.of(2026, 5, 18), salary.id, "Coffee refund"),
        )

        launchTransactionsRoot()

        composeRule.onNodeWithText(context.getString(R.string.transactions_filter_type_expense)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.transactions_search_label)).performTextInput("Coffee")
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Coffee refund").fetchSemanticsNodes().isEmpty()
        }

        // Open editor for the matching expense
        composeRule.onNodeWithText("Coffee beans").performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_editor_edit_title)).assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.transaction_amount_label)).performTextClearance()
        composeRule.onNodeWithText(context.getString(R.string.transaction_amount_label)).performTextInput("18.75")
        composeRule.onNodeWithText(context.getString(R.string.transaction_save_changes)).performClick()

        // Returns to TransactionsScreen with updated amount and preserved search + Expense filter
        val updatedFormatted = "-${MoneyFormatter.format(Money(1_875L, "USD", 2))}"
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(updatedFormatted).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Coffee").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Coffee refund").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun repositoryError_displaysErrorCardAndRetryRecovers() = runTest {
        val groceries = testContainer.categoryRepository
            .observeCategories(TransactionType.EXPENSE, includeArchived = false)
            .first()
            .first { it.name == "Groceries" }
        val sampleTx = Transaction(
            id = 1L,
            type = TransactionType.EXPENSE,
            money = Money(500L, "USD", 2),
            transactionDate = fixedToday,
            categoryId = groceries.id,
            note = "Recovered item",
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

            override fun observeRecentTransactions(limit: Int): Flow<List<Transaction>> =
                itemsFlow.map { list ->
                    if (shouldFail) throw IOException("Read error")
                    list.take(limit)
                }

            override fun observeById(id: Long): Flow<Transaction?> = itemsFlow.map { it.firstOrNull() }
            override suspend fun getById(id: Long): Transaction? = null
            override suspend fun addTransaction(draft: TransactionDraft): Long = 1L
            override suspend fun updateTransaction(id: Long, draft: TransactionDraft) = Unit
            override suspend fun deleteTransaction(id: Long) = Unit
        }

        val viewModel = TransactionsViewModel(
            transactionRepository = flakyRepo,
            categoryRepository = testContainer.categoryRepository,
            currencyRegistry = testContainer.currencyRegistry,
            clock = testClock,
        )

        composeRule.setContent {
            MonearoTheme {
                TransactionsScreen(
                    viewModel = viewModel,
                    onAddTransaction = {},
                    onEditTransaction = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.transactions_error_title)).assertIsDisplayed()

        shouldFail = false
        composeRule.onNodeWithText(context.getString(R.string.cta_retry)).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Recovered item").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val TEST_DB_NAME = "monearo_transactions_ui_test.db"
    }
}
