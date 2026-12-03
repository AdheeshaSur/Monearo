package io.github.adheeshasur.monearo.feature.dashboard

import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.Money
import io.github.adheeshasur.monearo.fakes.FakeCategoryRepository
import io.github.adheeshasur.monearo.fakes.FakeTransactionRepository
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val currencyRegistry = CurrencyRegistry()

    private val today = LocalDate.of(2026, 5, 20)
    private val currentMonth = YearMonth.of(2026, 5)
    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = today
        override fun currentYearMonth(): YearMonth = currentMonth
        override fun nowEpochMillis(): Long = 2_000_000_000_000L
    }

    private val groceries = Category(1L, "Groceries", TransactionType.EXPENSE, false, "expense_groceries", 1L, 1L)
    private val housing = Category(2L, "Housing & Utilities", TransactionType.EXPENSE, false, "expense_housing", 1L, 1L)
    private val archivedDining = Category(3L, "Old Dining Club", TransactionType.EXPENSE, true, null, 1L, 1L)
    private val salary = Category(4L, "Salary", TransactionType.INCOME, false, "income_salary", 1L, 1L)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        transactions: List<Transaction> = emptyList(),
        categories: List<Category> = listOf(groceries, housing, archivedDining, salary),
        txRepo: FakeTransactionRepository = FakeTransactionRepository(transactions),
        catRepo: FakeCategoryRepository = FakeCategoryRepository(categories),
    ): DashboardViewModel = DashboardViewModel(
        transactionRepository = txRepo,
        categoryRepository = catRepo,
        currencyRegistry = currencyRegistry,
        clock = testClock,
        localeProvider = { Locale.US },
    )

    private fun TestScope.collectUiState(viewModel: DashboardViewModel) {
        backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect()
        }
    }

    @Test
    fun emptyLedger_showsEmptyLedgerStateAndDefaultsToCurrentMonth() = runTest {
        val viewModel = createViewModel(transactions = emptyList())
        collectUiState(viewModel)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(currentMonth, state.selectedMonth)
        assertEquals(currentMonth, state.currentMonth)
        assertFalse(state.canGoToNextMonth)
        assertTrue(state.isCurrentMonth)
        assertEquals(DashboardContentState.EmptyLedger, state.contentState)
    }

    @Test
    fun currentMonthSummary_groupsMultiCurrencySeparately_andPreservesArchivedCategory() = runTest {
        val txs = listOf(
            Transaction(1L, TransactionType.INCOME, Money(300_000L, "USD", 2), LocalDate.of(2026, 5, 1), salary.id, "May payroll", 10L, 10L),
            Transaction(2L, TransactionType.EXPENSE, Money(80_000L, "USD", 2), LocalDate.of(2026, 5, 5), housing.id, "Rent", 20L, 20L),
            Transaction(3L, TransactionType.EXPENSE, Money(20_000L, "USD", 2), LocalDate.of(2026, 5, 12), archivedDining.id, "Farewell dinner", 30L, 30L),
            Transaction(4L, TransactionType.EXPENSE, Money(5_000L, "JPY", 0), LocalDate.of(2026, 5, 15), groceries.id, "Tokyo snacks", 40L, 40L),
            // Out-of-period transaction must NOT be included in May totals
            Transaction(5L, TransactionType.EXPENSE, Money(50_000L, "USD", 2), LocalDate.of(2026, 4, 28), groceries.id, "April groceries", 5L, 5L),
        )

        val viewModel = createViewModel(transactions = txs)
        collectUiState(viewModel)
        runCurrent()

        val data = viewModel.uiState.value.contentState as DashboardContentState.Data
        assertEquals(listOf("JPY", "USD"), data.currencySections.map { it.currencyCode })

        val jpy = data.currencySections[0]
        assertEquals("$0".replace("$", "¥"), jpy.formattedIncome)
        assertEquals("¥5,000", jpy.formattedExpense)
        assertEquals("-¥5,000", jpy.formattedNetBalance)
        assertEquals(NetBalanceSign.NEGATIVE, jpy.netBalanceSign)
        assertEquals(1, jpy.transactionCount)
        assertEquals(1, jpy.categorySpending.size)
        assertEquals("Groceries", jpy.categorySpending[0].categoryName)
        assertEquals("100%", jpy.categorySpending[0].percentageText)

        val usd = data.currencySections[1]
        assertEquals("$3,000.00", usd.formattedIncome)
        assertEquals("$1,000.00", usd.formattedExpense)
        assertEquals("+$2,000.00", usd.formattedNetBalance)
        assertEquals(NetBalanceSign.POSITIVE, usd.netBalanceSign)
        assertEquals(3, usd.transactionCount)

        // Category spending sorted highest -> lowest and preserves archived category
        assertEquals(2, usd.categorySpending.size)
        assertEquals("Housing & Utilities", usd.categorySpending[0].categoryName)
        assertFalse(usd.categorySpending[0].isArchived)
        assertEquals("$800.00", usd.categorySpending[0].formattedAmount)
        assertEquals("80%", usd.categorySpending[0].percentageText)

        assertEquals("Old Dining Club", usd.categorySpending[1].categoryName)
        assertTrue(usd.categorySpending[1].isArchived)
        assertEquals("$200.00", usd.categorySpending[1].formattedAmount)
        assertEquals("20%", usd.categorySpending[1].percentageText)
    }

    @Test
    fun monthNavigation_switchesBetweenMonths_andEnforcesFutureMonthRestriction() = runTest {
        val txs = listOf(
            Transaction(1L, TransactionType.EXPENSE, Money(1_000L, "USD", 2), LocalDate.of(2026, 5, 10), groceries.id, "May entry", 20L, 20L),
            Transaction(2L, TransactionType.INCOME, Money(50_000L, "USD", 2), LocalDate.of(2026, 4, 15), salary.id, "April salary", 10L, 10L),
        )

        val viewModel = createViewModel(transactions = txs)
        collectUiState(viewModel)
        runCurrent()

        // Cannot move into future month
        assertFalse(viewModel.uiState.value.canGoToNextMonth)
        viewModel.goToNextMonth()
        runCurrent()
        assertEquals(currentMonth, viewModel.uiState.value.selectedMonth)

        viewModel.selectMonth(currentMonth.plusMonths(1))
        runCurrent()
        assertEquals(currentMonth, viewModel.uiState.value.selectedMonth)

        // Move to previous month (April 2026)
        viewModel.goToPreviousMonth()
        runCurrent()
        val aprilState = viewModel.uiState.value
        assertEquals(YearMonth.of(2026, 4), aprilState.selectedMonth)
        assertTrue(aprilState.canGoToNextMonth)
        assertFalse(aprilState.isCurrentMonth)

        val aprilData = aprilState.contentState as DashboardContentState.Data
        assertEquals(1, aprilData.currencySections.size)
        assertEquals("$500.00", aprilData.currencySections[0].formattedIncome)
        assertEquals("$0.00", aprilData.currencySections[0].formattedExpense)
        assertEquals("+$500.00", aprilData.currencySections[0].formattedNetBalance)
        assertTrue(aprilData.currencySections[0].categorySpending.isEmpty())

        // Move back to March 2026 (empty month, while ledger has historical transactions)
        viewModel.goToPreviousMonth()
        runCurrent()
        val marchState = viewModel.uiState.value
        assertEquals(YearMonth.of(2026, 3), marchState.selectedMonth)
        val emptyPeriod = marchState.contentState as DashboardContentState.EmptyPeriod
        assertEquals("March 2026", emptyPeriod.formattedMonth)
        assertEquals(2, emptyPeriod.recentTransactions.size)

        // Return directly to current month
        viewModel.goToCurrentMonth()
        runCurrent()
        assertEquals(currentMonth, viewModel.uiState.value.selectedMonth)
        assertTrue(viewModel.uiState.value.isCurrentMonth)
    }

    @Test
    fun recentTransactions_ordersNewestFirst_andCapsAtFive() = runTest {
        val txs = (1L..7L).map { index ->
            Transaction(
                id = index,
                type = if (index % 2L == 0L) TransactionType.INCOME else TransactionType.EXPENSE,
                money = Money(index * 1_000L, "USD", 2),
                transactionDate = LocalDate.of(2026, 5, index.toInt()),
                categoryId = if (index % 2L == 0L) salary.id else archivedDining.id,
                note = "Tx $index",
                createdAtEpochMillis = index * 100L,
                updatedAtEpochMillis = index * 100L,
            )
        }

        val viewModel = createViewModel(transactions = txs)
        collectUiState(viewModel)
        runCurrent()

        val data = viewModel.uiState.value.contentState as DashboardContentState.Data
        assertEquals(5, data.recentTransactions.size)
        assertEquals(listOf(7L, 6L, 5L, 4L, 3L), data.recentTransactions.map { it.id })
        assertTrue(data.recentTransactions[0].formattedAmount.startsWith("-"))
        assertTrue(data.recentTransactions[0].isCategoryArchived)
        assertTrue(data.recentTransactions[1].formattedAmount.startsWith("+"))
        assertFalse(data.recentTransactions[1].isCategoryArchived)
    }

    @Test
    fun zeroNetBalance_reportsBalancedSignWithoutDoubleMinus() = runTest {
        val txs = listOf(
            Transaction(1L, TransactionType.INCOME, Money(1_500L, "KWD", 3), today, salary.id, "In", 10L, 10L),
            Transaction(2L, TransactionType.EXPENSE, Money(1_500L, "KWD", 3), today, groceries.id, "Out", 20L, 20L),
        )
        val viewModel = createViewModel(transactions = txs)
        collectUiState(viewModel)
        runCurrent()

        val data = viewModel.uiState.value.contentState as DashboardContentState.Data
        val kwd = data.currencySections.single()
        assertEquals(NetBalanceSign.ZERO, kwd.netBalanceSign)
        assertEquals(MoneyFormatter.format(Money.zero("KWD", 3), Locale.US), kwd.formattedNetBalance)
    }

    @Test
    fun repositoryError_transitionsToError_andRetryRecovers() = runTest {
        val tx = Transaction(1L, TransactionType.EXPENSE, Money(500L, "USD", 2), today, groceries.id, "Coffee", 10L, 10L)
        val txRepo = FakeTransactionRepository(listOf(tx)).apply {
            observeError = IOException("Simulated read error")
        }
        val viewModel = createViewModel(txRepo = txRepo)
        collectUiState(viewModel)
        runCurrent()

        assertEquals(DashboardContentState.Error, viewModel.uiState.value.contentState)

        txRepo.observeError = null
        viewModel.retry()
        runCurrent()

        val data = viewModel.uiState.value.contentState as DashboardContentState.Data
        assertEquals(1, data.currencySections.size)
        assertEquals(1, data.recentTransactions.size)
    }
}
