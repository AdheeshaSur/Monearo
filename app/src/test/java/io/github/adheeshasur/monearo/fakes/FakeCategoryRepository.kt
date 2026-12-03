package io.github.adheeshasur.monearo.fakes

import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.CategoryDeletionOutcome
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.domain.repository.DuplicateCategoryNameException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeCategoryRepository(
    initialCategories: List<Category> = emptyList(),
) : CategoryRepository {

    private val state = MutableStateFlow(initialCategories)
    private var nextId = (initialCategories.maxOfOrNull { it.id } ?: 0L) + 1L

    val referencedByTransactionsOrBudgets: MutableSet<Long> = mutableSetOf()
    var observeError: Throwable? = null
    var mutationError: Throwable? = null

    fun setCategories(categories: List<Category>) {
        state.value = categories
    }

    override fun observeCategories(
        type: TransactionType?,
        includeArchived: Boolean,
    ): Flow<List<Category>> = state.map { list ->
        observeError?.let { throw it }
        list.filter { category ->
            (type == null || category.type == type) &&
                (includeArchived || !category.isArchived)
        }.sortedWith(compareBy<Category>({ it.isArchived }, { it.name.lowercase() }, { it.id }))
    }

    override suspend fun getById(id: Long): Category? =
        state.value.firstOrNull { it.id == id }

    override suspend fun createCategory(name: String, type: TransactionType): Category {
        mutationError?.let { throw it }
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Category name must not be blank" }
        val duplicate = state.value.any {
            it.type == type && !it.isArchived && it.name.trim().equals(trimmed, ignoreCase = true)
        }
        if (duplicate) {
            throw DuplicateCategoryNameException("An active $type category with this name already exists")
        }
        val category = Category(
            id = nextId++,
            name = trimmed,
            type = type,
            isArchived = false,
            defaultKey = null,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
        )
        state.update { it + category }
        return category
    }

    override suspend fun renameCategory(id: Long, newName: String) {
        mutationError?.let { throw it }
        val trimmed = newName.trim()
        require(trimmed.isNotEmpty()) { "Category name must not be blank" }
        val existing = requireNotNull(getById(id)) { "Category not found: $id" }
        if (!existing.isArchived) {
            val duplicate = state.value.any {
                it.id != id &&
                    it.type == existing.type &&
                    !it.isArchived &&
                    it.name.trim().equals(trimmed, ignoreCase = true)
            }
            if (duplicate) {
                throw DuplicateCategoryNameException(
                    "An active ${existing.type} category with this name already exists",
                )
            }
        }
        state.update { list ->
            list.map { if (it.id == id) it.copy(name = trimmed) else it }
        }
    }

    override suspend fun setArchived(id: Long, archived: Boolean) {
        mutationError?.let { throw it }
        val existing = requireNotNull(getById(id)) { "Category not found: $id" }
        if (!archived) {
            val duplicate = state.value.any {
                it.id != id &&
                    it.type == existing.type &&
                    !it.isArchived &&
                    it.name.trim().equals(existing.name.trim(), ignoreCase = true)
            }
            if (duplicate) {
                throw DuplicateCategoryNameException(
                    "An active ${existing.type} category with this name already exists",
                )
            }
        }
        state.update { list ->
            list.map { if (it.id == id) it.copy(isArchived = archived) else it }
        }
    }

    override suspend fun deleteSafely(id: Long): CategoryDeletionOutcome {
        mutationError?.let { throw it }
        requireNotNull(getById(id)) { "Category not found: $id" }
        return if (id in referencedByTransactionsOrBudgets) {
            setArchived(id, archived = true)
            CategoryDeletionOutcome.ARCHIVED_BECAUSE_IN_USE
        } else {
            state.update { list -> list.filterNot { it.id == id } }
            CategoryDeletionOutcome.DELETED
        }
    }
}
