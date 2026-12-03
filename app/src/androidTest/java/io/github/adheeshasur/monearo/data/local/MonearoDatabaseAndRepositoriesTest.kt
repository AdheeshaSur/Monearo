package io.github.adheeshasur.monearo.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.adheeshasur.monearo.MonearoApplication
import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.database.DatabaseMigrations
import io.github.adheeshasur.monearo.data.local.database.DefaultCategoriesSeeder
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.repository.RoomBudgetRepository
import io.github.adheeshasur.monearo.data.repository.RoomCategoryRepository
import io.github.adheeshasur.monearo.data.repository.RoomTransactionRepository
import io.github.adheeshasur.monearo.domain.model.BudgetDraft
import io.github.adheeshasur.monearo.domain.model.BudgetScope
import io.github.adheeshasur.monearo.domain.model.CategoryDeletionOutcome
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.Money
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonearoDatabaseAndRepositoriesTest {

    private lateinit var context: Context
    private val currencyRegistry = CurrencyRegistry()
    private var currentNowMillis = 1_700_000_000_000L
    private var currentToday: LocalDate = LocalDate.of(2026, 12, 3)

    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = currentToday
        override fun currentYearMonth(): YearMonth = YearMonth.from(currentToday)
        override fun nowEpochMillis(): Long = currentNowMillis
    }

    private lateinit var database: MonearoDatabase
    private lateinit var categoryRepo: RoomCategoryRepository
    private lateinit var transactionRepo: RoomTransactionRepository
    private lateinit var budgetRepo: RoomBudgetRepository

    @get:Rule
    val migrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MonearoDatabase::class.java,
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB_NAME)
        openFreshDatabase()
    }

    @After
    fun tearDown() {
        if (::database.isInitialized && database.isOpen) {
            database.close()
        }
        context.deleteDatabase(TEST_DB_NAME)
        context.deleteDatabase(MIGRATION_TEST_DB)
    }

    private fun openFreshDatabase() {
        database = Room.databaseBuilder(context, MonearoDatabase::class.java, TEST_DB_NAME)
            .addMigrations(*DatabaseMigrations.ALL)
            .addCallback(MonearoDatabase.seedCallback(testClock))
            .build()
        categoryRepo = RoomCategoryRepository(database, database.categoryDao(), testClock)
        transactionRepo = RoomTransactionRepository(
            database = database,
            transactionDao = database.transactionDao(),
            categoryDao = database.categoryDao(),
            currencyRegistry = currencyRegistry,
            clock = testClock,
        )
        budgetRepo = RoomBudgetRepository(
            database = database,
            budgetDao = database.budgetDao(),
            categoryDao = database.categoryDao(),
            currencyRegistry = currencyRegistry,
            clock = testClock,
        )
    }

    @Test
    fun cleanDatabaseSeedsExactSixteenCategoriesAndZeroTransactions() = runTest {
        val expenseCategories = categoryRepo.observeCategories(TransactionType.EXPENSE, includeArchived = true).first()
        val incomeCategories = categoryRepo.observeCategories(TransactionType.INCOME, includeArchived = true).first()

        assertEquals(
            listOf(
                "Education",
                "Entertainment",
                "Food & Dining",
                "Groceries",
                "Health",
                "Housing & Utilities",
                "Other",
                "Personal Care",
                "Shopping",
                "Transport",
                "Travel",
            ),
            expenseCategories.map { it.name },
        )
        assertEquals(
            listOf("Business", "Freelance", "Gifts", "Other", "Salary"),
            incomeCategories.map { it.name },
        )

        // Idempotent re-seed produces zero duplicates
        DefaultCategoriesSeeder.seedViaDao(database.categoryDao(), testClock.nowEpochMillis())
        assertEquals(16, categoryRepo.observeCategories(includeArchived = true).first().size)

        // Zero fake transactions or budgets
        assertTrue(transactionRepo.observeTransactions().first().isEmpty())
        assertTrue(budgetRepo.observeBudgets(activeOnly = false).first().isEmpty())
    }

    @Test
    fun transactionsAndBudgetsPersistAcrossDatabaseReopenAndEnforceValidation() = runTest {
        val groceries = categoryRepo.observeCategories(TransactionType.EXPENSE).first()
            .first { it.defaultKey == "expense_groceries" }
        val salary = categoryRepo.observeCategories(TransactionType.INCOME).first()
            .first { it.defaultKey == "income_salary" }

        val txId = transactionRepo.addTransaction(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                money = Money(4575L, "LKR", 2),
                transactionDate = LocalDate.of(2026, 12, 2),
                categoryId = groceries.id,
                note = "Weekly produce",
            ),
        )

        val budgetId = budgetRepo.createOrUpdateBudget(
            BudgetDraft(
                limit = Money(50000L, "LKR", 2),
                scope = BudgetScope.CATEGORY,
                categoryId = groceries.id,
                startYearMonth = YearMonth.of(2026, 12),
            ),
        )

        // Validation guards
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepo.addTransaction(
                    TransactionDraft(
                        type = TransactionType.EXPENSE,
                        money = Money(1000L, "USD", 2),
                        transactionDate = LocalDate.of(2026, 12, 3),
                        categoryId = salary.id, // Wrong type
                    ),
                )
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepo.addTransaction(
                    TransactionDraft(
                        type = TransactionType.EXPENSE,
                        money = Money(1000L, "USD", 2),
                        transactionDate = LocalDate.of(2026, 12, 4), // Future date
                        categoryId = groceries.id,
                    ),
                )
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepo.addTransaction(
                    TransactionDraft(
                        type = TransactionType.EXPENSE,
                        money = Money(1000L, "JPY", 2), // Scale mismatch
                        transactionDate = LocalDate.of(2026, 12, 2),
                        categoryId = groceries.id,
                    ),
                )
            }
        }

        // Reopen DB to verify real persistence
        database.close()
        openFreshDatabase()

        val loadedTx = transactionRepo.getById(txId)
        assertNotNull(loadedTx)
        assertEquals(Money(4575L, "LKR", 2), loadedTx!!.money)
        assertEquals("Weekly produce", loadedTx.note)
        assertEquals(1, transactionRepo.observeTransactions(TransactionFilter(searchQuery = "produce")).first().size)

        val loadedBudget = budgetRepo.getById(budgetId)
        assertNotNull(loadedBudget)
        assertEquals(Money(50000L, "LKR", 2), loadedBudget!!.limit)
        assertEquals(YearMonth.of(2026, 12), loadedBudget.startYearMonth)
    }

    @Test
    fun categoryDeletionArchivesWhenReferencedAndDeletesWhenUnreferenced() = runTest {
        val customUnused = categoryRepo.createCategory("Side Hobby", TransactionType.EXPENSE)
        assertEquals(CategoryDeletionOutcome.DELETED, categoryRepo.deleteSafely(customUnused.id))
        assertNull(categoryRepo.getById(customUnused.id))

        val inUse = categoryRepo.createCategory("Coffee", TransactionType.EXPENSE)
        val txId = transactionRepo.addTransaction(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                money = Money(350L, "USD", 2),
                transactionDate = LocalDate.of(2026, 12, 1),
                categoryId = inUse.id,
            ),
        )

        // Direct SQL delete is blocked by ForeignKey.RESTRICT
        assertThrows(SQLiteConstraintException::class.java) {
            kotlinx.coroutines.runBlocking {
                database.categoryDao().deleteById(inUse.id)
            }
        }

        // Safe delete archives instead and preserves transaction history
        assertEquals(CategoryDeletionOutcome.ARCHIVED_BECAUSE_IN_USE, categoryRepo.deleteSafely(inUse.id))
        val archived = categoryRepo.getById(inUse.id)
        assertNotNull(archived)
        assertTrue(archived!!.isArchived)
        assertNotNull(transactionRepo.getById(txId))

        // Category linked ONLY to a budget (no transactions) also archives instead of deleting
        val budgetOnlyCategory = categoryRepo.createCategory("Budgeted Hobbies", TransactionType.EXPENSE)
        val budgetId = budgetRepo.createOrUpdateBudget(
            BudgetDraft(
                limit = Money(10_000L, "USD", 2),
                scope = BudgetScope.CATEGORY,
                categoryId = budgetOnlyCategory.id,
                startYearMonth = YearMonth.of(2026, 12),
            ),
        )
        assertEquals(
            CategoryDeletionOutcome.ARCHIVED_BECAUSE_IN_USE,
            categoryRepo.deleteSafely(budgetOnlyCategory.id),
        )
        val archivedBudgetCat = categoryRepo.getById(budgetOnlyCategory.id)
        assertNotNull(archivedBudgetCat)
        assertTrue(archivedBudgetCat!!.isArchived)
        assertNotNull(budgetRepo.getById(budgetId))
    }

    @Test
    fun exportedSchemaCreatesValidV1DatabaseAndDesugaredApisWorkOnDevice() {
        migrationTestHelper.createDatabase(MIGRATION_TEST_DB, 1).close()

        val leapDate = YearMonth.of(2024, 2).atEndOfMonth()
        assertEquals(LocalDate.of(2024, 2, 29), leapDate)
        val formattedKwd = MoneyFormatter.format(Money(12500L, "KWD", 3), Locale.US)
        assertTrue(formattedKwd.contains("12.500"))
    }

    @Test
    fun applicationProvidesAppContainerRepositories() {
        val app = context.applicationContext as MonearoApplication
        assertNotNull(app.appContainer.clock)
        assertNotNull(app.appContainer.currencyRegistry.findByCode("USD"))
        assertNotNull(app.appContainer.categoryRepository)
        assertNotNull(app.appContainer.transactionRepository)
        assertNotNull(app.appContainer.budgetRepository)
        assertNotNull(app.appContainer.preferencesRepository)
    }

    private companion object {
        const val TEST_DB_NAME = "monearo_repo_test.db"
        const val MIGRATION_TEST_DB = "monearo_migration_test.db"
    }
}
