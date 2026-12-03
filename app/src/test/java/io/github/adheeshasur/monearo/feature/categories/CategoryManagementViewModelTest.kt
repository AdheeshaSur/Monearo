package io.github.adheeshasur.monearo.feature.categories

import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.fakes.FakeCategoryRepository
import java.io.IOException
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryManagementViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val groceries = Category(1L, "Groceries", TransactionType.EXPENSE, false, "expense_groceries", 1L, 1L)
    private val dining = Category(2L, "Food & Dining", TransactionType.EXPENSE, false, "expense_food_dining", 1L, 1L)
    private val archivedExpense = Category(3L, "Old Club", TransactionType.EXPENSE, true, null, 1L, 1L)
    private val salary = Category(4L, "Salary", TransactionType.INCOME, false, "income_salary", 1L, 1L)
    private val archivedIncome = Category(5L, "Legacy Bonus", TransactionType.INCOME, true, null, 1L, 1L)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        categories: List<Category> = listOf(groceries, dining, archivedExpense, salary, archivedIncome),
        repo: FakeCategoryRepository = FakeCategoryRepository(categories),
    ): CategoryManagementViewModel = CategoryManagementViewModel(
        categoryRepository = repo,
        localeProvider = { Locale.US },
    )

    private fun TestScope.collectUiState(viewModel: CategoryManagementViewModel) {
        backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect()
        }
    }

    @Test
    fun expenseAndIncomeLists_switchCleanlyAndSeparateActiveFromArchived() = runTest {
        val viewModel = createViewModel()
        collectUiState(viewModel)
        runCurrent()

        val expenseState = viewModel.uiState.value
        assertEquals(TransactionType.EXPENSE, expenseState.selectedType)
        val expenseData = expenseState.contentState as CategoryManagementContentState.Data
        assertEquals(listOf("Food & Dining", "Groceries"), expenseData.activeCategories.map { it.name })
        assertEquals(listOf("Old Club"), expenseData.archivedCategories.map { it.name })

        viewModel.selectType(TransactionType.INCOME)
        runCurrent()

        val incomeState = viewModel.uiState.value
        assertEquals(TransactionType.INCOME, incomeState.selectedType)
        val incomeData = incomeState.contentState as CategoryManagementContentState.Data
        assertEquals(listOf("Salary"), incomeData.activeCategories.map { it.name })
        assertEquals(listOf("Legacy Bonus"), incomeData.archivedCategories.map { it.name })
    }

    @Test
    fun createCategory_trimsWhitespace_rejectsBlankAndDuplicates() = runTest {
        val repo = FakeCategoryRepository(listOf(groceries, archivedExpense, salary))
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        // Blank rejected
        viewModel.openCreateDialog()
        viewModel.onDialogNameChanged("   ")
        viewModel.submitDialogName()
        runCurrent()
        val blankDialog = viewModel.uiState.value.dialogState as CategoryDialogState.Create
        assertEquals(CategoryNameError.BLANK, blankDialog.error)

        // Duplicate active (case-insensitive) rejected
        viewModel.onDialogNameChanged(" groceries ")
        viewModel.submitDialogName()
        runCurrent()
        val dupDialog = viewModel.uiState.value.dialogState as CategoryDialogState.Create
        assertEquals(CategoryNameError.DUPLICATE_ACTIVE, dupDialog.error)

        // Valid custom category created cleanly
        viewModel.onDialogNameChanged("  Pets & Care  ")
        viewModel.submitDialogName()
        runCurrent()

        assertNull(viewModel.uiState.value.dialogState)
        assertEquals(CategoryFeedback.Created("Pets & Care"), viewModel.uiState.value.feedback)
        val data = viewModel.uiState.value.contentState as CategoryManagementContentState.Data
        assertTrue(data.activeCategories.any { it.name == "Pets & Care" })
    }

    @Test
    fun renameCategory_updatesName_rejectsBlankAndDuplicateActive() = runTest {
        val viewModel = createViewModel()
        collectUiState(viewModel)
        runCurrent()

        viewModel.openRenameDialog(groceries)
        val initialDialog = viewModel.uiState.value.dialogState as CategoryDialogState.Rename
        assertEquals("Groceries", initialDialog.nameInput)

        // Blank rejected
        viewModel.onDialogNameChanged("  ")
        viewModel.submitDialogName()
        assertEquals(
            CategoryNameError.BLANK,
            (viewModel.uiState.value.dialogState as CategoryDialogState.Rename).error,
        )

        // Duplicate active rejected
        viewModel.onDialogNameChanged("food & dining")
        viewModel.submitDialogName()
        assertEquals(
            CategoryNameError.DUPLICATE_ACTIVE,
            (viewModel.uiState.value.dialogState as CategoryDialogState.Rename).error,
        )

        // Valid rename succeeds and keeps same id & defaultKey
        viewModel.onDialogNameChanged("  Supermarket  ")
        viewModel.submitDialogName()
        runCurrent()

        assertNull(viewModel.uiState.value.dialogState)
        assertEquals(CategoryFeedback.Renamed("Supermarket"), viewModel.uiState.value.feedback)
        val data = viewModel.uiState.value.contentState as CategoryManagementContentState.Data
        val renamed = data.activeCategories.first { it.id == groceries.id }
        assertEquals("Supermarket", renamed.name)
        assertEquals(groceries.defaultKey, renamed.defaultKey)
    }

    @Test
    fun archiveAndRestoreCategory_handlesDuplicateNameOnRestore() = runTest {
        val repo = FakeCategoryRepository(listOf(groceries, dining))
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        // Archive Dining
        viewModel.openArchiveConfirmation(dining)
        viewModel.confirmArchive()
        runCurrent()
        assertEquals(CategoryFeedback.Archived("Food & Dining"), viewModel.uiState.value.feedback)
        val afterArchive = viewModel.uiState.value.contentState as CategoryManagementContentState.Data
        assertTrue(afterArchive.archivedCategories.any { it.id == dining.id })

        // Create a new active category with the same name "Food & Dining"
        repo.createCategory("Food & Dining", TransactionType.EXPENSE)
        runCurrent()

        // Restoring the archived one fails cleanly with clear DuplicateOnRestore feedback
        val archivedItem = (viewModel.uiState.value.contentState as CategoryManagementContentState.Data)
            .archivedCategories.first { it.id == dining.id }
        viewModel.restoreCategory(archivedItem)
        runCurrent()
        assertEquals(
            CategoryFeedback.DuplicateOnRestore("Food & Dining"),
            viewModel.uiState.value.feedback,
        )
        assertTrue(
            (viewModel.uiState.value.contentState as CategoryManagementContentState.Data)
                .archivedCategories.any { it.id == dining.id },
        )

        // Rename archived item and restore successfully
        viewModel.openRenameDialog(archivedItem)
        viewModel.onDialogNameChanged("Dining Legacy")
        viewModel.submitDialogName()
        runCurrent()
        val renamedArchived = (viewModel.uiState.value.contentState as CategoryManagementContentState.Data)
            .archivedCategories.first { it.id == dining.id }
        viewModel.restoreCategory(renamedArchived)
        runCurrent()

        assertEquals(CategoryFeedback.Restored("Dining Legacy"), viewModel.uiState.value.feedback)
        val finalData = viewModel.uiState.value.contentState as CategoryManagementContentState.Data
        assertTrue(finalData.activeCategories.any { it.id == dining.id && !it.isArchived })
        assertFalse(finalData.archivedCategories.any { it.id == dining.id })
    }

    @Test
    fun safeDelete_deletesUnusedCategory_andArchivesReferencedCategoryInstead() = runTest {
        val customUnused = Category(10L, "Temp Category", TransactionType.EXPENSE, false, null, 1L, 1L)
        val inUse = Category(11L, "Subscriptions", TransactionType.EXPENSE, false, null, 1L, 1L)
        val repo = FakeCategoryRepository(listOf(groceries, customUnused, inUse)).apply {
            referencedByTransactionsOrBudgets.add(inUse.id)
        }
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        // Unused category -> permanently deleted
        viewModel.openDeleteConfirmation(customUnused)
        viewModel.confirmSafeDelete()
        runCurrent()

        assertEquals(CategoryFeedback.Deleted("Temp Category"), viewModel.uiState.value.feedback)
        val afterDelete = viewModel.uiState.value.contentState as CategoryManagementContentState.Data
        assertFalse(afterDelete.activeCategories.any { it.id == customUnused.id })
        assertFalse(afterDelete.archivedCategories.any { it.id == customUnused.id })

        // Referenced category -> archived instead of deleted
        viewModel.openDeleteConfirmation(inUse)
        viewModel.confirmSafeDelete()
        runCurrent()

        assertEquals(
            CategoryFeedback.ArchivedBecauseInUse("Subscriptions"),
            viewModel.uiState.value.feedback,
        )
        val afterArchive = viewModel.uiState.value.contentState as CategoryManagementContentState.Data
        assertFalse(afterArchive.activeCategories.any { it.id == inUse.id })
        assertTrue(afterArchive.archivedCategories.any { it.id == inUse.id && it.isArchived })
    }

    @Test
    fun repositoryError_showsErrorState_andRetryRecovers() = runTest {
        val repo = FakeCategoryRepository(listOf(groceries, salary)).apply {
            observeError = IOException("Database unavailable")
        }
        val viewModel = createViewModel(repo = repo)
        collectUiState(viewModel)
        runCurrent()

        assertEquals(CategoryManagementContentState.Error, viewModel.uiState.value.contentState)

        repo.observeError = null
        viewModel.retry()
        runCurrent()

        val data = viewModel.uiState.value.contentState as CategoryManagementContentState.Data
        assertEquals(listOf("Groceries"), data.activeCategories.map { it.name })
    }
}
