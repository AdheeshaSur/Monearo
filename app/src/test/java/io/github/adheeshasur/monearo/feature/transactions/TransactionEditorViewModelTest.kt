package io.github.adheeshasur.monearo.feature.transactions

import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.model.UserPreferences
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.Money
import io.github.adheeshasur.monearo.fakes.FakeCategoryRepository
import io.github.adheeshasur.monearo.fakes.FakePreferencesRepository
import io.github.adheeshasur.monearo.fakes.FakeTransactionRepository
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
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
class TransactionEditorViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val currencyRegistry = CurrencyRegistry()

    private var nowMillis = 2_000_000_000_000L
    private val today = LocalDate.of(2026, 12, 3)
    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = today
        override fun currentYearMonth(): YearMonth = YearMonth.from(today)
        override fun nowEpochMillis(): Long = nowMillis
    }

    private val groceries = Category(1L, "Groceries", TransactionType.EXPENSE, false, "expense_groceries", 1L, 1L)
    private val archivedExpense = Category(2L, "Old Expense", TransactionType.EXPENSE, true, null, 1L, 1L)
    private val salary = Category(3L, "Salary", TransactionType.INCOME, false, "income_salary", 1L, 1L)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        transactionId: Long? = null,
        txRepo: FakeTransactionRepository = FakeTransactionRepository(nowProvider = { nowMillis }),
        catRepo: FakeCategoryRepository = FakeCategoryRepository(listOf(groceries, archivedExpense, salary)),
        prefsRepo: FakePreferencesRepository = FakePreferencesRepository(
            UserPreferences(
                preferredCurrencyCode = "LKR",
                themePreference = ThemePreference.SYSTEM,
                onboardingCompleted = true,
                selectedReportingPeriod = YearMonth.of(2026, 12),
            ),
            currencyRegistry = currencyRegistry,
        ),
    ): TransactionEditorViewModel = TransactionEditorViewModel(
        transactionId = transactionId,
        transactionRepository = txRepo,
        categoryRepository = catRepo,
        preferencesRepository = prefsRepo,
        currencyRegistry = currencyRegistry,
        clock = testClock,
        localeProvider = { Locale.US },
    )

    @Test
    fun newEditorStartsWithExpectedDefaultsAndExcludesArchivedCategories() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isEditMode)
        assertEquals(TransactionType.EXPENSE, state.type)
        assertEquals("LKR", state.selectedCurrency.code)
        assertEquals(today, state.selectedDate)
        assertNull(state.selectedCategoryId)
        assertEquals("", state.amountInput)
        assertEquals("", state.note)
        assertEquals(listOf(groceries), state.availableCategories)
    }

    @Test
    fun addsValidExpenseAndIncomeTransactionsWithSelectedCurrency() = runTest {
        val txRepo = FakeTransactionRepository(nowProvider = { nowMillis })
        val viewModel = createViewModel(txRepo = txRepo)
        advanceUntilIdle()

        var savedCount = 0
        val eventJob = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { if (it == TransactionEditorEvent.Saved) savedCount++ }
        }

        // Add USD Expense
        viewModel.onCurrencySelected(currencyRegistry.requireByCode("USD"))
        viewModel.onAmountChanged("19.95")
        viewModel.onCategorySelected(groceries.id)
        viewModel.onDateSelected(today.minusDays(1))
        viewModel.onNoteChanged("  Fresh vegetables ")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, savedCount)
        assertEquals(1, txRepo.currentTransactions().size)
        val expenseTx = txRepo.currentTransactions()[0]
        assertEquals(TransactionType.EXPENSE, expenseTx.type)
        assertEquals(Money(1995L, "USD", 2), expenseTx.money)
        assertEquals(today.minusDays(1), expenseTx.transactionDate)
        assertEquals(groceries.id, expenseTx.categoryId)
        assertEquals("Fresh vegetables", expenseTx.note)

        // Add JPY Income via new editor instance
        val incomeVm = createViewModel(txRepo = txRepo)
        advanceUntilIdle()
        val incomeJob = backgroundScope.launch(testDispatcher) {
            incomeVm.events.collect { if (it == TransactionEditorEvent.Saved) savedCount++ }
        }

        incomeVm.onTypeSelected(TransactionType.INCOME)
        assertEquals(listOf(salary), incomeVm.uiState.value.availableCategories)
        incomeVm.onCurrencySelected(currencyRegistry.requireByCode("JPY"))
        incomeVm.onAmountChanged("250000")
        incomeVm.onCategorySelected(salary.id)
        incomeVm.save()
        advanceUntilIdle()

        assertEquals(2, savedCount)
        val incomeTx = txRepo.currentTransactions()[1]
        assertEquals(TransactionType.INCOME, incomeTx.type)
        assertEquals(Money(250_000L, "JPY", 0), incomeTx.money)
        assertEquals(salary.id, incomeTx.categoryId)

        eventJob.cancel()
        incomeJob.cancel()
    }

    @Test
    fun rejectsInvalidPrecisionZeroNegativeAndFutureDateWhilePreservingInput() = runTest {
        val txRepo = FakeTransactionRepository(nowProvider = { nowMillis })
        val viewModel = createViewModel(txRepo = txRepo)
        advanceUntilIdle()

        viewModel.onCurrencySelected(currencyRegistry.requireByCode("USD"))
        viewModel.onCategorySelected(groceries.id)

        // Invalid precision (3 decimals for USD)
        viewModel.onAmountChanged("10.505")
        viewModel.onNoteChanged("Keep this note")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(
            TransactionAmountError.ExcessPrecision(allowedScale = 2, actualScale = 3),
            viewModel.uiState.value.amountError,
        )
        assertEquals("10.505", viewModel.uiState.value.amountInput)
        assertEquals("Keep this note", viewModel.uiState.value.note)
        assertEquals(0, txRepo.addCallCount)

        // Zero and negative amounts
        viewModel.onAmountChanged("0.00")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(TransactionAmountError.NonPositive, viewModel.uiState.value.amountError)

        viewModel.onAmountChanged("-12.00")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(TransactionAmountError.InvalidFormat, viewModel.uiState.value.amountError)

        // Future date rejected
        viewModel.onAmountChanged("12.00")
        viewModel.onDateSelected(today.plusDays(1))
        assertEquals(TransactionDateError.FUTURE_DATE, viewModel.uiState.value.dateError)
        viewModel.save()
        advanceUntilIdle()
        assertEquals(TransactionDateError.FUTURE_DATE, viewModel.uiState.value.dateError)
        assertEquals(0, txRepo.addCallCount)
    }

    @Test
    fun switchingTypeClearsIncompatibleCategoryAndRejectsMissingCategory() = runTest {
        val txRepo = FakeTransactionRepository(nowProvider = { nowMillis })
        val viewModel = createViewModel(txRepo = txRepo)
        advanceUntilIdle()

        viewModel.onAmountChanged("50.00")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(TransactionCategoryError.REQUIRED, viewModel.uiState.value.categoryError)

        viewModel.onCategorySelected(groceries.id)
        assertEquals(groceries.id, viewModel.uiState.value.selectedCategoryId)

        viewModel.onTypeSelected(TransactionType.INCOME)
        assertNull(viewModel.uiState.value.selectedCategoryId)
        assertEquals(listOf(salary), viewModel.uiState.value.availableCategories)
    }

    @Test
    fun editExistingPreservesArchivedCategoryCreatedAtAndUpdatesUpdatedAt() = runTest {
        val createdTime = 1_500_000_000_000L
        val existing = Transaction(
            id = 42L,
            type = TransactionType.EXPENSE,
            money = Money(12345L, "KWD", 3),
            transactionDate = LocalDate.of(2026, 11, 20),
            categoryId = archivedExpense.id,
            note = "Initial note",
            createdAtEpochMillis = createdTime,
            updatedAtEpochMillis = createdTime,
        )
        val txRepo = FakeTransactionRepository(listOf(existing), nowProvider = { nowMillis })
        val viewModel = createViewModel(transactionId = 42L, txRepo = txRepo)
        advanceUntilIdle()

        val loaded = viewModel.uiState.value
        assertTrue(loaded.isEditMode)
        assertFalse(loaded.isMissingTransaction)
        assertEquals("KWD", loaded.selectedCurrency.code)
        assertEquals("12.345", loaded.amountInput)
        assertEquals(archivedExpense.id, loaded.selectedCategoryId)
        assertTrue(loaded.availableCategories.any { it.id == archivedExpense.id })

        nowMillis = 2_500_000_000_000L
        viewModel.onAmountChanged("15.500")
        viewModel.onNoteChanged("Updated note")
        viewModel.save()
        advanceUntilIdle()

        val updated = txRepo.getById(42L)!!
        assertEquals(Money(15500L, "KWD", 3), updated.money)
        assertEquals("Updated note", updated.note)
        assertEquals(archivedExpense.id, updated.categoryId)
        assertEquals(createdTime, updated.createdAtEpochMillis)
        assertEquals(2_500_000_000_000L, updated.updatedAtEpochMillis)
    }

    @Test
    fun missingTransactionHandledSafelyWithoutCrash() = runTest {
        val viewModel = createViewModel(transactionId = 999L)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isMissingTransaction)
    }

    @Test
    fun saveFailurePreservesFormStateAndDuplicateSubmitIsBlocked() = runTest {
        val gate = CompletableDeferred<Unit>()
        val txRepo = FakeTransactionRepository(nowProvider = { nowMillis }).apply {
            pendingSaveGate = gate
            saveError = IOException("Write failed")
        }
        val viewModel = createViewModel(txRepo = txRepo)
        advanceUntilIdle()

        viewModel.onAmountChanged("45.00")
        viewModel.onCategorySelected(groceries.id)
        viewModel.onNoteChanged("Preserved note")

        // First save starts, second save while in-flight is ignored
        viewModel.save()
        assertTrue(viewModel.uiState.value.isSaving)
        viewModel.save()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, txRepo.addCallCount)
        assertFalse(viewModel.uiState.value.isSaving)
        assertEquals(TransactionSubmitError.SAVE_FAILED, viewModel.uiState.value.submitError)
        assertEquals("45.00", viewModel.uiState.value.amountInput)
        assertEquals("Preserved note", viewModel.uiState.value.note)
        assertEquals(groceries.id, viewModel.uiState.value.selectedCategoryId)

        // Clear error and retry succeeds
        txRepo.pendingSaveGate = null
        txRepo.saveError = null
        viewModel.save()
        advanceUntilIdle()
        assertEquals(1, txRepo.currentTransactions().size)
    }

    @Test
    fun deleteRequiresConfirmationAndEmitsDeletedOnConfirm() = runTest {
        val existing = Transaction(
            id = 7L,
            type = TransactionType.EXPENSE,
            money = Money(1000L, "USD", 2),
            transactionDate = today,
            categoryId = groceries.id,
            note = null,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
        )
        val txRepo = FakeTransactionRepository(listOf(existing), nowProvider = { nowMillis })
        val viewModel = createViewModel(transactionId = 7L, txRepo = txRepo)
        advanceUntilIdle()

        var deletedCount = 0
        val eventJob = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { if (it == TransactionEditorEvent.Deleted) deletedCount++ }
        }

        viewModel.requestDelete()
        assertTrue(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(0, txRepo.deleteCallCount)

        viewModel.dismissDeleteConfirmation()
        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(0, txRepo.deleteCallCount)

        viewModel.requestDelete()
        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(1, txRepo.deleteCallCount)
        assertEquals(1, deletedCount)
        assertTrue(txRepo.currentTransactions().isEmpty())
        eventJob.cancel()
    }
}
