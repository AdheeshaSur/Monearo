package io.github.adheeshasur.monearo.feature.transactions

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.core.formatting.AndroidIcuCurrencyAvailabilityFilter
import io.github.adheeshasur.monearo.core.formatting.DateFormatter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.database.DatabaseMigrations
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.data.repository.DataStorePreferencesRepository
import io.github.adheeshasur.monearo.data.repository.RoomBudgetRepository
import io.github.adheeshasur.monearo.data.repository.RoomCategoryRepository
import io.github.adheeshasur.monearo.data.repository.RoomTransactionRepository
import io.github.adheeshasur.monearo.di.AppContainer
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.Money
import io.github.adheeshasur.monearo.navigation.MonearoApp
import io.github.adheeshasur.monearo.navigation.MonearoRoute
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
class TransactionEditorUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var testPrefsFile: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var database: MonearoDatabase
    private lateinit var testContainer: AppContainer

    private val fixedToday = LocalDate.of(2026, 12, 3)
    private var fixedNowMillis = 1_796_256_000_000L

    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = fixedToday
        override fun currentYearMonth(): YearMonth = YearMonth.from(fixedToday)
        override fun nowEpochMillis(): Long = fixedNowMillis
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB_NAME)
        testPrefsFile = File(context.filesDir, "datastore/tx_editor_ui_${System.nanoTime()}.preferences_pb")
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
        val prefsRepo = DataStorePreferencesRepository(UserPreferencesDataStore(dataStore, testClock), registry)

        testContainer = object : AppContainer {
            override val clock = testClock
            override val currencyRegistry = registry
            override val database = this@TransactionEditorUiTest.database
            override val categoryRepository = catRepo
            override val transactionRepository = txRepo
            override val budgetRepository = budgetRepo
            override val preferencesRepository = prefsRepo
        }
    }

    @After
    fun tearDown() {
        if (::database.isInitialized && database.isOpen) {
            database.close()
        }
        context.deleteDatabase(TEST_DB_NAME)
        testPrefsFile.delete()
    }

    @Test
    fun addTransactionFlowValidatesPrecisionSelectsCurrencyCategoryDateAndSaves() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")

        composeRule.setContent {
            MonearoTheme {
                MonearoApp(
                    startDestination = MonearoRoute.Transactions,
                    appContainer = testContainer,
                    transactionEditorFactoryProvider = { txId -> editorFactory(txId) },
                )
            }
        }

        // Open editor from Transactions screen
        composeRule.onNodeWithText(context.getString(R.string.cta_add_transaction)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_editor_add_title)).assertIsDisplayed()

        // Switch Expense -> Income -> verify Income category appears
        composeRule.onNodeWithText(context.getString(R.string.transaction_type_income)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_category_placeholder)).performClick()
        composeRule.onNodeWithText("Salary").performClick()

        // Select KWD (3 decimals)
        composeRule.onNodeWithText("USD — US Dollar").performClick()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_currency_search_label))
            .performTextInput("KWD")
        composeRule.onNodeWithText("KWD — Kuwaiti Dinar").performClick()

        // Enter invalid 4-decimal precision for KWD -> shows validation error and preserves input
        composeRule.onNodeWithText(context.getString(R.string.transaction_amount_label))
            .performTextInput("12.3456")
        composeRule.onNodeWithText(context.getString(R.string.transaction_save))
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText(
            context.getString(R.string.transaction_error_amount_precision, 3, 4),
        ).assertIsDisplayed()
        composeRule.onNodeWithText("12.3456").assertIsDisplayed()

        // Correct amount to valid 3 decimals
        composeRule.onNodeWithText("12.3456").performTextClearance()
        composeRule.onNodeWithText(context.getString(R.string.transaction_amount_label))
            .performTextInput("12.345")

        // Open Material 3 DatePicker and confirm
        composeRule.onNodeWithText(DateFormatter.formatMedium(fixedToday, Locale.US))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_date_picker_confirm))
            .assertIsEnabled()
            .performClick()

        // Add note and save
        composeRule.onNodeWithText(context.getString(R.string.transaction_note_label))
            .performScrollTo()
            .performTextInput("Consulting payout")
        composeRule.onNodeWithText(context.getString(R.string.transaction_save))
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            kotlinx.coroutines.runBlocking {
                testContainer.transactionRepository.observeTransactions().first().isNotEmpty()
            }
        }

        // Returned to Transactions screen and persisted accurately
        composeRule.onNodeWithText(context.getString(R.string.cta_add_transaction)).assertIsDisplayed()
        val saved = testContainer.transactionRepository.observeTransactions().first().single()
        assertEquals(TransactionType.INCOME, saved.type)
        assertEquals(Money(12345L, "KWD", 3), saved.money)
        assertEquals(fixedToday, saved.transactionDate)
        assertEquals("Consulting payout", saved.note)
    }

    @Test
    fun editAndDeleteTransactionRequiresConfirmation() = runTest {
        val groceries = testContainer.categoryRepository.observeCategories(TransactionType.EXPENSE).first()
            .first { it.defaultKey == "expense_groceries" }
        val txId = testContainer.transactionRepository.addTransaction(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                money = Money(2550L, "USD", 2),
                transactionDate = LocalDate.of(2026, 12, 1),
                categoryId = groceries.id,
                note = "Initial item",
            ),
        )

        composeRule.setContent {
            MonearoTheme {
                MonearoApp(
                    startDestination = MonearoRoute.TransactionEditor(transactionId = txId),
                    appContainer = testContainer,
                    transactionEditorFactoryProvider = { id -> editorFactory(id) },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.transaction_editor_edit_title)).assertIsDisplayed()
        composeRule.onNodeWithText("25.50").assertIsDisplayed()

        // Cancel delete does not delete
        composeRule.onNodeWithContentDescription(context.getString(R.string.transaction_delete_cd)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_delete_dialog_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.transaction_delete_cancel)).performClick()
        assertTrue(testContainer.transactionRepository.getById(txId) != null)

        // Confirm delete removes transaction
        composeRule.onNodeWithContentDescription(context.getString(R.string.transaction_delete_cd)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_delete_confirm)).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            kotlinx.coroutines.runBlocking {
                testContainer.transactionRepository.getById(txId) == null
            }
        }
        assertNull(testContainer.transactionRepository.getById(txId))
    }

    @Test
    fun missingTransactionRouteDisplaysSafeNotFoundState() {
        composeRule.setContent {
            MonearoTheme {
                MonearoApp(
                    startDestination = MonearoRoute.TransactionEditor(transactionId = 9999L),
                    appContainer = testContainer,
                    transactionEditorFactoryProvider = { id -> editorFactory(id) },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.transaction_missing_title)).assertIsDisplayed()
    }

    private fun editorFactory(transactionId: Long?): ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TransactionEditorViewModel(
                    transactionId = transactionId,
                    transactionRepository = testContainer.transactionRepository,
                    categoryRepository = testContainer.categoryRepository,
                    preferencesRepository = testContainer.preferencesRepository,
                    currencyRegistry = testContainer.currencyRegistry,
                    clock = testContainer.clock,
                    localeProvider = { Locale.US },
                ) as T
        }

    private companion object {
        const val TEST_DB_NAME = "tx_editor_ui_test.db"
    }
}
