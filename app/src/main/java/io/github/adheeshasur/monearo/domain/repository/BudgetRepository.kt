package io.github.adheeshasur.monearo.domain.repository

import io.github.adheeshasur.monearo.domain.model.Budget
import io.github.adheeshasur.monearo.domain.model.BudgetDraft
import kotlinx.coroutines.flow.Flow

interface BudgetRepository {
    fun observeBudgets(activeOnly: Boolean = true): Flow<List<Budget>>

    suspend fun getById(id: Long): Budget?

    suspend fun createOrUpdateBudget(draft: BudgetDraft): Long

    suspend fun setBudgetActive(id: Long, active: Boolean)

    suspend fun deleteBudget(id: Long)
}
