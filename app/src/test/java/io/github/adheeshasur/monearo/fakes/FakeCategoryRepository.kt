package io.github.adheeshasur.monearo.fakes

import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.CategoryDeletionOutcome
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeCategoryRepository(
    initialCategories: List<Category> = emptyList(),
) : CategoryRepository {

    private val state = MutableStateFlow(initialCategories)
    private var nextId = (initialCategories.maxOfOrNull { it.id } ?: 0L) + 1L

    fun setCategories(categories: List<Category>) {
        state.value = categories
    }

    override fun observeCategories(
        type: TransactionType?,
        includeArchived: Boolean,
    ): Flow<List<Category>> = state.map { list ->
        list.filter { category ->
            (type == null || category.type == type) &&
                (includeArchived || !category.isArchived)
        }
    }

    override suspend fun getById(id: Long): Category? =
        state.value.firstOrNull { it.id == id }

    override suspend fun createCategory(name: String, type: TransactionType): Category {
        val category = Category(
            id = nextId++,
            name = name.trim(),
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
        state.update { list ->
            list.map { if (it.id == id) it.copy(name = newName.trim()) else it }
        }
    }

    override suspend fun setArchived(id: Long, archived: Boolean) {
        state.update { list ->
            list.map { if (it.id == id) it.copy(isArchived = archived) else it }
        }
    }

    override suspend fun deleteSafely(id: Long): CategoryDeletionOutcome {
        state.update { list -> list.filterNot { it.id == id } }
        return CategoryDeletionOutcome.DELETED
    }
}
