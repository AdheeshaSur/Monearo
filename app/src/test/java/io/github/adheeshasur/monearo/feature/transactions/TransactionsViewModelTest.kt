package io.github.adheeshasur.monearo.feature.transactions

import io.github.adheeshasur.monearo.core.formatting.DateFormatter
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
import kotlinx.coroutines.test.advanceTimeBy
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
class TransactionsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val currencyRegistry = CurrencyRegistry()

    private val today = LocalDate.of(2026, 5, 20)
    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = today
        override fun currentYearMonth(): YearMonth = YearMonth.from(today)
        override fun nowEpochMillis(): Long = 2_000_000_000_000L
    }

    private val groceries = Category(1L, "Groceries", TransactionType.EXPENSE, false, "expense_groceries", 1L, 1L)
    private val archivedTravel = Category(2L, "Legacy Travel", TransactionType.EXPENSE, true, null, 1L, 1L)
    private val salary = Category(3L, "Salary", TransactionType.INCOME, false, "income_salary", 1L, 1L)
    private val bonus = Category(4L, "Bonus", TransactionType.INCOME, false, null, 1L, 1L)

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
        categories: List<Category> = listOf(groceries, archivedTravel, salary, bonus),
        txRepo: FakeTransactionRepository = FakeTransactionRepository(transactions),
        catRepo: FakeCategoryRepository = FakeCategoryRepository(categories),
        searchDebounceMillis: Long = TransactionsViewModel.DEFAULT_SEARCH_DEBOUNCE_MILLIS,
    ): TransactionsViewModel = TransactionsViewModel(
        transactionRepository = txRepo,
        categoryRepository = catRepo,
        currencyRegistry = currencyRegistry,
        clock = testClock,
        localeProvider = { Locale.US },
        searchDebounceMillis = searchDebounceMillis,
    )

    private fun TestScope.collectUiState(viewModel: TransactionsViewModel) {
        backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect()
        }
    }

    @Test
    fun emptyLedger_showsEmptyLedgerStateAndHidesSearchAndFilters() = runTest {
        val viewModel = createViewModel(transactions = emptyList())
        collectUiState(viewModel)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(TransactionsContentState.EmptyLedger, state.contentState)
        assertFalse(state.showSearchAndFilters)
        assertFalse(state.hasActiveFilters)
    }

    @Test
    fun populatedLedger_ordersNewestFirst_formatsSignCurrencyAndArchivedBadge() = runTest {
        val txOldest = Transaction(
            id = 1L,
            type = TransactionType.EXPENSE,
            money = Money(1_250L, "USD", 2),
            transactionDate = LocalDate.of(2026, 5, 10),
            categoryId = groceries.id,
            note = "Morning coffee",
            createdAtEpochMillis = 100L,
            updatedAtEpochMillis = 100L,
        )
        val txSameDayEarlier = Transaction(
            id = 2L,
            type = TransactionType.INCOME,
            money = Money(50_000L, "JPY", 0),
            transactionDate = LocalDate.of(2026, 5, 14),
            categoryId = salary.id,
            note = "   ",
            createdAtEpochMillis = 200L,
            updatedAtEpochMillis = 200L,
        )
        val txSameDayNewer = Transaction(
            id = 3L,
            type = TransactionType.EXPENSE,
            money = Money(1_250L, "KWD", 3),
            transactionDate = LocalDate.of(2026, 5, 14),
            categoryId = archivedTravel.id,
            note = "Airport taxi",
            createdAtEpochMillis = 300L,
            updatedAtEpochMillis = 300L,
        )

        val viewModel = createViewModel(
            transactions = listOf(txOldest, txSameDayEarlier, txSameDayNewer),
        )
        collectUiState(viewModel)
        runCurrent()

        val state = viewModel.uiState.value
        assertTrue(state.showSearchAndFilters)
        assertEquals(listOf("JPY", "KWD", "USD"), state.usedCurrencies.map { it.code })

        val items = (state.contentState as TransactionsContentState.Data).items
        assertEquals(listOf(3L, 2L, 1L), items.map { it.id })

        val first = items[0]
        assertEquals(TransactionType.EXPENSE, first.type)
        assertEquals("Legacy Travel", first.categoryName)
        assertTrue(first.isCategoryArchived)
        assertEquals("KWD", first.currencyCode)
        assertTrue(first.formattedAmount.startsWith("-"))
        assertEquals(DateFormatter.formatMedium(LocalDate.of(2026, 5, 14), Locale.US), first.formattedDate)
        assertEquals("Airport taxi", first.note)

        val second = items[1]
        assertEquals(TransactionType.INCOME, second.type)
        assertFalse(second.isCategoryArchived)
        assertEquals("JPY", second.currencyCode)
        assertTrue(second.formattedAmount.startsWith("+"))
        assertNull(second.note)

        val third = items[2]
        assertEquals("-$12.50", third.formattedAmount)
        assertEquals("USD", third.currencyCode)
    }

    @Test
    fun noteSearch_debouncesInput_andClearSearchRestoresImmediately() = runTest {
        val tx1 = Transaction(1L, TransactionType.EXPENSE, Money(500L, "USD", 2), today, groceries.id, "Fresh veggies", 10L, 10L)
        val tx2 = Transaction(2L, TransactionType.INCOME, Money(100_000L, "USD", 2), today, salary.id, "Monthly paycheck", 20L, 20L)

        val viewModel = createViewModel(transactions = listOf(tx1, tx2))
        collectUiState(viewModel)
        runCurrent()

        viewModel.onSearchQueryChanged("veggie")
        assertEquals("veggie", viewModel.uiState.value.searchQuery)
        advanceTimeBy(TransactionsViewModel.DEFAULT_SEARCH_DEBOUNCE_MILLIS - 1L)
        runCurrent()
        assertEquals(2, (viewModel.uiState.value.contentState as TransactionsContentState.Data).items.size)

        advanceTimeBy(1L)
        runCurrent()
        val matched = (viewModel.uiState.value.contentState as TransactionsContentState.Data).items
        assertEquals(listOf(1L), matched.map { it.id })

        viewModel.clearSearch()
        runCurrent()
        assertEquals("", viewModel.uiState.value.searchQuery)
        assertEquals(2, (viewModel.uiState.value.contentState as TransactionsContentState.Data).items.size)
    }

    @Test
    fun typeFilter_narrowsAvailableCategories_andClearsIncompatibleCategory() = runTest {
        val txExpense = Transaction(1L, TransactionType.EXPENSE, Money(900L, "USD", 2), today, groceries.id, "Milk", 10L, 10L)
        val txIncome = Transaction(2L, TransactionType.INCOME, Money(200_000L, "USD", 2), today, salary.id, "Payroll", 20L, 20L)

        val viewModel = createViewModel(transactions = listOf(txExpense, txIncome))
        collectUiState(viewModel)
        runCurrent()

        viewModel.selectCategory(salary.id)
        runCurrent()
        assertEquals(salary.id, viewModel.uiState.value.selectedCategoryId)
        assertEquals(listOf(2L), (viewModel.uiState.value.contentState as TransactionsContentState.Data).items.map { it.id })

        // Switching to EXPENSE clears incompatible INCOME category selection.
        viewModel.selectType(TransactionType.EXPENSE)
        runCurrent()
        assertNull(viewModel.uiState.value.selectedCategoryId)
        assertEquals(
            listOf(groceries.id, archivedTravel.id),
            viewModel.uiState.value.availableCategories.map { it.id },
        )
        assertEquals(listOf(1L), (viewModel.uiState.value.contentState as TransactionsContentState.Data).items.map { it.id })

        // Compatible category selection is retained when narrowing from All to EXPENSE.
        viewModel.selectType(null)
        viewModel.selectCategory(groceries.id)
        viewModel.selectType(TransactionType.EXPENSE)
        runCurrent()
        assertEquals(groceries.id, viewModel.uiState.value.selectedCategoryId)
    }

    @Test
    fun currencyAndMonthFilters_supportMultiCurrencyAndLeapFebruaryBoundaries() = runTest {
        val febLeapEnd = Transaction(
            id = 1L,
            type = TransactionType.EXPENSE,
            money = Money(12_3456L, "CLF", 4),
            transactionDate = LocalDate.of(2024, 2, 29),
            categoryId = groceries.id,
            note = "Leap day CLF",
            createdAtEpochMillis = 10L,
            updatedAtEpochMillis = 10L,
        )
        val marchStart = Transaction(
            id = 2L,
            type = TransactionType.EXPENSE,
            money = Money(1_000L, "USD", 2),
            transactionDate = LocalDate.of(2024, 3, 1),
            categoryId = groceries.id,
            note = "March USD",
            createdAtEpochMillis = 20L,
            updatedAtEpochMillis = 20L,
        )
        val febUsd = Transaction(
            id = 3L,
            type = TransactionType.EXPENSE,
            money = Money(2_500L, "USD", 2),
            transactionDate = LocalDate.of(2024, 2, 1),
            categoryId = archivedTravel.id,
            note = "Feb first USD",
            createdAtEpochMillis = 30L,
            updatedAtEpochMillis = 30L,
        )

        val viewModel = createViewModel(
            transactions = listOf(febLeapEnd, marchStart, febUsd),
            searchDebounceMillis = 0L,
        )
        collectUiState(viewModel)
        runCurrent()

        viewModel.selectMonth(YearMonth.of(2024, 2))
        runCurrent()
        val febIds = (viewModel.uiState.value.contentState as TransactionsContentState.Data).items.map { it.id }
        assertEquals(listOf(1L, 3L), febIds)

        viewModel.selectCurrency("CLF")
        runCurrent()
        val febClfIds = (viewModel.uiState.value.contentState as TransactionsContentState.Data).items.map { it.id }
        assertEquals(listOf(1L), febClfIds)
    }

    @Test
    fun combinedFiltersWithZeroMatches_showsNoFilterMatches_andClearAllFiltersRestores() = runTest {
        val tx = Transaction(1L, TransactionType.EXPENSE, Money(1_500L, "USD", 2), today, groceries.id, "Lunch", 10L, 10L)
        val viewModel = createViewModel(
            transactions = listOf(tx),
            searchDebounceMillis = 0L,
        )
        collectUiState(viewModel)
        runCurrent()

        viewModel.selectType(TransactionType.INCOME)
        viewModel.onSearchQueryChanged("Lunch")
        runCurrent()

        val noMatches = viewModel.uiState.value
        assertEquals(TransactionsContentState.NoFilterMatches, noMatches.contentState)
        assertTrue(noMatches.hasActiveFilters)
        assertTrue(noMatches.showSearchAndFilters)

        viewModel.clearAllFilters()
        runCurrent()
        val restored = viewModel.uiState.value
        assertFalse(restored.hasActiveFilters)
        assertEquals(listOf(1L), (restored.contentState as TransactionsContentState.Data).items.map { it.id })
    }

    @Test
    fun repositoryError_transitionsToError_andRetryRecovers() = runTest {
        val tx = Transaction(1L, TransactionType.EXPENSE, Money(500L, "USD", 2), today, groceries.id, "Tea", 10L, 10L)
        val txRepo = FakeTransactionRepository(listOf(tx)).apply {
            observeError = IOException("Disk read failure")
        }
        val viewModel = createViewModel(txRepo = txRepo)
        collectUiState(viewModel)
        runCurrent()

        assertEquals(TransactionsContentState.Error, viewModel.uiState.value.contentState)

        txRepo.observeError = null
        viewModel.retry()
        runCurrent()

        val items = (viewModel.uiState.value.contentState as TransactionsContentState.Data).items
        assertEquals(listOf(1L), items.map { it.id })
    }
}
