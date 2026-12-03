package io.github.adheeshasur.monearo.domain.repository

import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.CategoryDeletionOutcome
import io.github.adheeshasur.monearo.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

class DuplicateCategoryNameException(
    message: String,
) : IllegalArgumentException(message)

interface CategoryRepository {
    fun observeCategories(
        type: TransactionType? = null,
        includeArchived: Boolean = false,
    ): Flow<List<Category>>

    suspend fun getById(id: Long): Category?

    suspend fun createCategory(name: String, type: TransactionType): Category

    suspend fun renameCategory(id: Long, newName: String)

    suspend fun setArchived(id: Long, archived: Boolean)

    /**
     * Hard-deletes the category only when no transactions or budgets reference it;
     * otherwise archives it so transaction history is never lost.
     */
    suspend fun deleteSafely(id: Long): CategoryDeletionOutcome
}
