package io.github.adheeshasur.monearo.feature.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.CategoryDeletionOutcome
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.domain.repository.DuplicateCategoryNameException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CategoryNameError {
    BLANK,
    DUPLICATE_ACTIVE,
    SAVE_FAILED,
}

sealed interface CategoryDialogState {
    val isSubmitting: Boolean

    data class Create(
        val type: TransactionType,
        val nameInput: String = "",
        val error: CategoryNameError? = null,
        override val isSubmitting: Boolean = false,
    ) : CategoryDialogState

    data class Rename(
        val category: Category,
        val nameInput: String,
        val error: CategoryNameError? = null,
        override val isSubmitting: Boolean = false,
    ) : CategoryDialogState

    data class ConfirmArchive(
        val category: Category,
        override val isSubmitting: Boolean = false,
    ) : CategoryDialogState

    data class ConfirmSafeDelete(
        val category: Category,
        override val isSubmitting: Boolean = false,
    ) : CategoryDialogState
}

sealed interface CategoryFeedback {
    val isWarningOrError: Boolean get() = false

    data class Created(val categoryName: String) : CategoryFeedback
    data class Renamed(val categoryName: String) : CategoryFeedback
    data class Archived(val categoryName: String) : CategoryFeedback
    data class Restored(val categoryName: String) : CategoryFeedback
    data class Deleted(val categoryName: String) : CategoryFeedback
    data class ArchivedBecauseInUse(val categoryName: String) : CategoryFeedback
    data class DuplicateOnRestore(val categoryName: String) : CategoryFeedback {
        override val isWarningOrError: Boolean = true
    }

    data object ActionFailed : CategoryFeedback {
        override val isWarningOrError: Boolean = true
    }
}

sealed interface CategoryManagementContentState {
    data object Loading : CategoryManagementContentState
    data class Data(
        val activeCategories: List<Category>,
        val archivedCategories: List<Category>,
    ) : CategoryManagementContentState

    data object Error : CategoryManagementContentState
}

data class CategoryManagementUiState(
    val selectedType: TransactionType = TransactionType.EXPENSE,
    val contentState: CategoryManagementContentState = CategoryManagementContentState.Loading,
    val dialogState: CategoryDialogState? = null,
    val feedback: CategoryFeedback? = null,
)

private sealed interface CategoriesSnapshotState {
    data object Loading : CategoriesSnapshotState
    data class Loaded(val categories: List<Category>) : CategoriesSnapshotState
    data object Failed : CategoriesSnapshotState
}

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryManagementViewModel(
    private val categoryRepository: CategoryRepository,
    private val localeProvider: () -> Locale = { Locale.getDefault() },
) : ViewModel() {

    private val selectedTypeState = MutableStateFlow(TransactionType.EXPENSE)
    private val dialogState = MutableStateFlow<CategoryDialogState?>(null)
    private val feedbackState = MutableStateFlow<CategoryFeedback?>(null)
    private val retryTrigger = MutableStateFlow(0)
    private val categoriesCache = MutableStateFlow<List<Category>>(emptyList())

    private val categoriesSnapshotFlow: Flow<CategoriesSnapshotState> = retryTrigger.flatMapLatest {
        categoryRepository.observeCategories(type = null, includeArchived = true)
            .map { list ->
                categoriesCache.value = list
                CategoriesSnapshotState.Loaded(list) as CategoriesSnapshotState
            }
            .onStart { emit(CategoriesSnapshotState.Loading) }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                emit(CategoriesSnapshotState.Failed)
            }
    }

    val uiState: StateFlow<CategoryManagementUiState> = combine(
        selectedTypeState,
        categoriesSnapshotFlow,
        dialogState,
        feedbackState,
    ) { selectedType, snapshotState, dialog, feedback ->
        val contentState = when (snapshotState) {
            CategoriesSnapshotState.Loading -> CategoryManagementContentState.Loading
            CategoriesSnapshotState.Failed -> CategoryManagementContentState.Error
            is CategoriesSnapshotState.Loaded -> {
                val locale = localeProvider()
                val forType = snapshotState.categories.filter { it.type == selectedType }
                CategoryManagementContentState.Data(
                    activeCategories = forType
                        .filter { !it.isArchived }
                        .sortedWith(compareBy({ it.name.lowercase(locale) }, { it.id })),
                    archivedCategories = forType
                        .filter { it.isArchived }
                        .sortedWith(compareBy({ it.name.lowercase(locale) }, { it.id })),
                )
            }
        }

        CategoryManagementUiState(
            selectedType = selectedType,
            contentState = contentState,
            dialogState = dialog,
            feedback = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = CategoryManagementUiState(),
    )

    fun selectType(type: TransactionType) {
        selectedTypeState.value = type
        feedbackState.value = null
    }

    fun openCreateDialog() {
        dialogState.value = CategoryDialogState.Create(type = selectedTypeState.value)
    }

    fun openRenameDialog(category: Category) {
        dialogState.value = CategoryDialogState.Rename(
            category = category,
            nameInput = category.name,
        )
    }

    fun onDialogNameChanged(input: String) {
        dialogState.update { current ->
            when (current) {
                is CategoryDialogState.Create ->
                    if (current.isSubmitting) current else current.copy(nameInput = input, error = null)
                is CategoryDialogState.Rename ->
                    if (current.isSubmitting) current else current.copy(nameInput = input, error = null)
                else -> current
            }
        }
    }

    fun submitDialogName() {
        when (val current = dialogState.value) {
            is CategoryDialogState.Create -> submitCreate(current)
            is CategoryDialogState.Rename -> submitRename(current)
            else -> Unit
        }
    }

    fun openArchiveConfirmation(category: Category) {
        dialogState.value = CategoryDialogState.ConfirmArchive(category = category)
    }

    fun confirmArchive() {
        val current = dialogState.value as? CategoryDialogState.ConfirmArchive ?: return
        if (current.isSubmitting) return

        dialogState.value = current.copy(isSubmitting = true)
        viewModelScope.launch {
            try {
                categoryRepository.setArchived(current.category.id, archived = true)
                dialogState.value = null
                feedbackState.value = CategoryFeedback.Archived(current.category.name)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                dialogState.value = null
                feedbackState.value = CategoryFeedback.ActionFailed
            }
        }
    }

    fun restoreCategory(category: Category) {
        viewModelScope.launch {
            try {
                categoryRepository.setArchived(category.id, archived = false)
                feedbackState.value = CategoryFeedback.Restored(category.name)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: DuplicateCategoryNameException) {
                feedbackState.value = CategoryFeedback.DuplicateOnRestore(category.name)
            } catch (_: IllegalArgumentException) {
                feedbackState.value = CategoryFeedback.DuplicateOnRestore(category.name)
            } catch (_: Exception) {
                feedbackState.value = CategoryFeedback.ActionFailed
            }
        }
    }

    fun openDeleteConfirmation(category: Category) {
        dialogState.value = CategoryDialogState.ConfirmSafeDelete(category = category)
    }

    fun confirmSafeDelete() {
        val current = dialogState.value as? CategoryDialogState.ConfirmSafeDelete ?: return
        if (current.isSubmitting) return

        dialogState.value = current.copy(isSubmitting = true)
        viewModelScope.launch {
            try {
                val outcome = categoryRepository.deleteSafely(current.category.id)
                dialogState.value = null
                feedbackState.value = when (outcome) {
                    CategoryDeletionOutcome.DELETED ->
                        CategoryFeedback.Deleted(current.category.name)
                    CategoryDeletionOutcome.ARCHIVED_BECAUSE_IN_USE ->
                        CategoryFeedback.ArchivedBecauseInUse(current.category.name)
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                dialogState.value = null
                feedbackState.value = CategoryFeedback.ActionFailed
            }
        }
    }

    fun dismissDialog() {
        val current = dialogState.value ?: return
        if (!current.isSubmitting) {
            dialogState.value = null
        }
    }

    fun dismissFeedback() {
        feedbackState.value = null
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    private fun submitCreate(current: CategoryDialogState.Create) {
        if (current.isSubmitting) return
        val trimmed = current.nameInput.trim()
        if (trimmed.isEmpty()) {
            dialogState.value = current.copy(error = CategoryNameError.BLANK)
            return
        }
        val duplicateInCache = categoriesCache.value.any {
            it.type == current.type && !it.isArchived && it.name.trim().equals(trimmed, ignoreCase = true)
        }
        if (duplicateInCache) {
            dialogState.value = current.copy(error = CategoryNameError.DUPLICATE_ACTIVE)
            return
        }

        dialogState.value = current.copy(isSubmitting = true, error = null)
        viewModelScope.launch {
            try {
                val created = categoryRepository.createCategory(name = trimmed, type = current.type)
                dialogState.value = null
                feedbackState.value = CategoryFeedback.Created(created.name)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: DuplicateCategoryNameException) {
                dialogState.value = current.copy(
                    isSubmitting = false,
                    error = CategoryNameError.DUPLICATE_ACTIVE,
                )
            } catch (_: IllegalArgumentException) {
                dialogState.value = current.copy(
                    isSubmitting = false,
                    error = CategoryNameError.BLANK,
                )
            } catch (_: Exception) {
                dialogState.value = current.copy(
                    isSubmitting = false,
                    error = CategoryNameError.SAVE_FAILED,
                )
            }
        }
    }

    private fun submitRename(current: CategoryDialogState.Rename) {
        if (current.isSubmitting) return
        val trimmed = current.nameInput.trim()
        if (trimmed.isEmpty()) {
            dialogState.value = current.copy(error = CategoryNameError.BLANK)
            return
        }
        if (!current.category.isArchived) {
            val duplicateInCache = categoriesCache.value.any {
                it.id != current.category.id &&
                    it.type == current.category.type &&
                    !it.isArchived &&
                    it.name.trim().equals(trimmed, ignoreCase = true)
            }
            if (duplicateInCache) {
                dialogState.value = current.copy(error = CategoryNameError.DUPLICATE_ACTIVE)
                return
            }
        }

        dialogState.value = current.copy(isSubmitting = true, error = null)
        viewModelScope.launch {
            try {
                categoryRepository.renameCategory(id = current.category.id, newName = trimmed)
                dialogState.value = null
                feedbackState.value = CategoryFeedback.Renamed(trimmed)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: DuplicateCategoryNameException) {
                dialogState.value = current.copy(
                    isSubmitting = false,
                    error = CategoryNameError.DUPLICATE_ACTIVE,
                )
            } catch (_: IllegalArgumentException) {
                dialogState.value = current.copy(
                    isSubmitting = false,
                    error = CategoryNameError.BLANK,
                )
            } catch (_: Exception) {
                dialogState.value = current.copy(
                    isSubmitting = false,
                    error = CategoryNameError.SAVE_FAILED,
                )
            }
        }
    }
}
