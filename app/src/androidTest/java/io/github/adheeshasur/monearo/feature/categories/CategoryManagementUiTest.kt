package io.github.adheeshasur.monearo.feature.categories

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.database.DatabaseMigrations
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.data.repository.DataStorePreferencesRepository
import io.github.adheeshasur.monearo.data.repository.RoomBudgetRepository
import io.github.adheeshasur.monearo.data.repository.RoomCategoryRepository
import io.github.adheeshasur.monearo.data.repository.RoomTransactionRepository
import io.github.adheeshasur.monearo.di.AppContainer
import io.github.adheeshasur.monearo.domain.model.BudgetDraft
import io.github.adheeshasur.monearo.domain.model.BudgetScope
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.CategoryDeletionOutcome
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.Money
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.navigation.MonearoApp
import io.github.adheeshasur.monearo.navigation.MonearoRoute
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CategoryManagementUiTest {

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
        testPrefsFile = File(context.filesDir, "datastore/categories_ui_${System.nanoTime()}.preferences_pb")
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
            override val database = this@CategoryManagementUiTest.database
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

    private fun launchFromDashboard() {
        composeRule.setContent {
            MonearoTheme {
                MonearoApp(
                    startDestination = MonearoRoute.Dashboard,
                    appContainer = testContainer,
                )
            }
        }
    }

    @Test
    fun settingsToCategoryManagement_andBackNavigation_andTypeSwitching() {
        launchFromDashboard()

        composeRule.onNodeWithContentDescription(context.getString(R.string.cta_open_settings))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .performClick()

        composeRule.onNodeWithText(context.getString(R.string.categories_title)).assertIsDisplayed()
        composeRule.onNodeWithText("Groceries").assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.transaction_type_income))
            .performClick()
        composeRule.onNodeWithText("Salary").assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .assertIsDisplayed()
    }

    @Test
    fun createRename_validatesBlankAndDuplicate_andPersists() {
        launchFromDashboard()

        composeRule.onNodeWithContentDescription(context.getString(R.string.cta_open_settings))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .performClick()

        // Open create dialog -> test blank -> duplicate -> valid custom category
        composeRule.onNodeWithText(context.getString(R.string.categories_add)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.categories_create_confirm)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.categories_error_blank))
            .assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.categories_name_label))
            .performTextInput("Groceries")
        composeRule.onNodeWithText(context.getString(R.string.categories_create_confirm)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.categories_error_duplicate))
            .assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.categories_name_label))
            .performTextClearance()
        composeRule.onNodeWithText(context.getString(R.string.categories_name_label))
            .performTextInput("  Pets & Supplies  ")
        composeRule.onNodeWithText(context.getString(R.string.categories_create_confirm)).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(
                context.getString(R.string.categories_feedback_created, "Pets & Supplies"),
            ).fetchSemanticsNodes().isNotEmpty()
        }

        // Rename custom category -> validate duplicate -> valid rename
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Pets & Supplies"))
        composeRule.onNodeWithText("Pets & Supplies").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.categories_action_rename_cd, "Pets & Supplies"),
        ).performClick()

        composeRule.onNodeWithText(context.getString(R.string.categories_name_label))
            .performTextClearance()
        composeRule.onNodeWithText(context.getString(R.string.categories_name_label))
            .performTextInput("Groceries")
        composeRule.onNodeWithText(context.getString(R.string.categories_rename_confirm)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.categories_error_duplicate))
            .assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.categories_name_label))
            .performTextClearance()
        composeRule.onNodeWithText(context.getString(R.string.categories_name_label))
            .performTextInput("Veterinary & Pets")
        composeRule.onNodeWithText(context.getString(R.string.categories_rename_confirm)).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(
                context.getString(R.string.categories_feedback_renamed, "Veterinary & Pets"),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Veterinary & Pets"))
        composeRule.onNodeWithText("Veterinary & Pets").assertIsDisplayed()
    }

    @Test
    fun archiveAndRestore_preservesTransactionHistory_excludesFromNewEntry_andGuardsDuplicateRestore() = runTest {
        testContainer.preferencesRepository.completeOnboarding("USD")
        val custom = testContainer.categoryRepository.createCategory("Coffee Bar", TransactionType.EXPENSE)
        testContainer.transactionRepository.addTransaction(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                money = Money(750L, "USD", 2),
                transactionDate = fixedToday,
                categoryId = custom.id,
                note = "Espresso shot",
            ),
        )

        launchFromDashboard()

        // Navigate Settings -> Categories and archive "Coffee Bar"
        composeRule.onNodeWithContentDescription(context.getString(R.string.cta_open_settings))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .performClick()

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.categories_action_archive_cd, "Coffee Bar"),
        ).performClick()
        composeRule.onNode(
            hasAnyAncestor(isDialog()) and hasText(context.getString(R.string.categories_archive_confirm)),
        ).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(
                context.getString(R.string.categories_feedback_archived, "Coffee Bar"),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(
            hasText(context.getString(R.string.categories_section_archived, 1)),
        )
        composeRule.onNodeWithText(context.getString(R.string.categories_section_archived, 1))
            .assertIsDisplayed()

        // Go back to Dashboard -> existing transaction keeps "Coffee Bar" and shows Archived badges
        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()

        composeRule.onNodeWithText("Espresso shot").assertIsDisplayed()
        composeRule.onAllNodesWithText(context.getString(R.string.transaction_category_archived_badge))
            .assertCountEquals(2)

        // Open Add Transaction -> "Coffee Bar" is excluded from new transaction category picker
        composeRule.onNodeWithText(context.getString(R.string.cta_add_transaction)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.transaction_category_placeholder))
            .performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Coffee Bar").fetchSemanticsNodes().size)
        composeRule.onNodeWithText(context.getString(R.string.onboarding_currency_close))
            .performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()

        // Create active duplicate "Coffee Bar", then attempt restore -> verify warning feedback
        testContainer.categoryRepository.createCategory("Coffee Bar", TransactionType.EXPENSE)
        composeRule.onNodeWithContentDescription(context.getString(R.string.cta_open_settings))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .performClick()

        composeRule.onNode(hasScrollAction()).performScrollToNode(
            hasText(context.getString(R.string.categories_action_restore)),
        )
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.categories_action_restore_cd, "Coffee Bar"),
        ).performClick()

        composeRule.onNodeWithText(
            context.getString(R.string.categories_feedback_duplicate_restore, "Coffee Bar"),
        ).assertIsDisplayed()
    }

    @Test
    fun safeDelete_removesUnusedAndArchivesTransactionOrBudgetReferenced() = runTest {
        val unused = testContainer.categoryRepository.createCategory("Unused Custom", TransactionType.EXPENSE)
        val withBudget = testContainer.categoryRepository.createCategory("Budget Linked", TransactionType.EXPENSE)
        testContainer.budgetRepository.createOrUpdateBudget(
            BudgetDraft(
                limit = Money(25_000L, "USD", 2),
                scope = BudgetScope.CATEGORY,
                categoryId = withBudget.id,
                startYearMonth = YearMonth.of(2026, 5),
            ),
        )

        launchFromDashboard()
        composeRule.onNodeWithContentDescription(context.getString(R.string.cta_open_settings))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_manage_categories_title))
            .performClick()

        // Delete unused category -> permanently deleted
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Unused Custom"))
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.categories_action_delete_cd, "Unused Custom"),
        ).performClick()
        composeRule.onNode(
            hasAnyAncestor(isDialog()) and hasText(context.getString(R.string.categories_delete_confirm)),
        ).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(
                context.getString(R.string.categories_feedback_deleted, "Unused Custom"),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        assertNull(testContainer.categoryRepository.getById(unused.id))

        // Safe-delete category linked to a budget -> archived instead and budget preserved
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Budget Linked"))
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.categories_action_delete_cd, "Budget Linked"),
        ).performClick()
        composeRule.onNode(
            hasAnyAncestor(isDialog()) and hasText(context.getString(R.string.categories_delete_confirm)),
        ).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(
                context.getString(R.string.categories_feedback_archived_in_use, "Budget Linked"),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        val persisted = testContainer.categoryRepository.getById(withBudget.id)
        assertEquals(true, persisted?.isArchived)
    }

    @Test
    fun repositoryError_displaysErrorCardAndRetryRecovers() {
        var shouldFail = true
        val categoriesFlow = MutableStateFlow(
            listOf(Category(1L, "Groceries", TransactionType.EXPENSE, false, "expense_groceries", 1L, 1L)),
        )
        val flakyCategoryRepo = object : CategoryRepository {
            override fun observeCategories(
                type: TransactionType?,
                includeArchived: Boolean,
            ): Flow<List<Category>> = categoriesFlow.map { list ->
                if (shouldFail) throw IOException("Read error")
                list
            }

            override suspend fun getById(id: Long): Category? = categoriesFlow.value.firstOrNull { it.id == id }
            override suspend fun createCategory(name: String, type: TransactionType): Category = categoriesFlow.value.first()
            override suspend fun renameCategory(id: Long, newName: String) = Unit
            override suspend fun setArchived(id: Long, archived: Boolean) = Unit
            override suspend fun deleteSafely(id: Long): CategoryDeletionOutcome = CategoryDeletionOutcome.DELETED
        }

        val viewModel = CategoryManagementViewModel(categoryRepository = flakyCategoryRepo)

        composeRule.setContent {
            MonearoTheme {
                CategoryManagementScreen(
                    viewModel = viewModel,
                    onNavigateBack = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.categories_error_title))
            .assertIsDisplayed()

        shouldFail = false
        composeRule.onNodeWithText(context.getString(R.string.cta_retry)).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Groceries").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val TEST_DB_NAME = "monearo_category_ui_test.db"
    }
}
