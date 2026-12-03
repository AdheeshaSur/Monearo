package io.github.adheeshasur.monearo.data.repository

import androidx.room.withTransaction
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.dao.BudgetDao
import io.github.adheeshasur.monearo.data.local.dao.CategoryDao
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.entity.BudgetEntity
import io.github.adheeshasur.monearo.data.mapper.toDomain
import io.github.adheeshasur.monearo.domain.model.Budget
import io.github.adheeshasur.monearo.domain.model.BudgetDraft
import io.github.adheeshasur.monearo.domain.model.BudgetScope
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomBudgetRepository(
    private val database: MonearoDatabase,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val currencyRegistry: CurrencyRegistry,
    private val clock: MonearoClock,
) : BudgetRepository {

    override fun observeBudgets(activeOnly: Boolean): Flow<List<Budget>> =
        budgetDao.observeBudgets(activeOnly).map { entities -> entities.map(BudgetEntity::toDomain) }

    override suspend fun getById(id: Long): Budget? =
        budgetDao.getById(id)?.toDomain()

    override suspend fun createOrUpdateBudget(draft: BudgetDraft): Long = database.withTransaction {
        validateDraft(draft)
        val now = clock.nowEpochMillis()
        val existing = budgetDao.findMatchingTemplate(
            scope = draft.scope,
            categoryId = draft.categoryId,
            currencyCode = draft.limit.currencyCode,
            startYearMonth = draft.startYearMonth,
        )

        if (existing != null) {
            budgetDao.update(
                existing.copy(
                    amountMinor = draft.limit.amountMinor,
                    currencyScale = draft.limit.scale,
                    isActive = draft.isActive,
                    updatedAtEpochMillis = now,
                ),
            )
            existing.id
        } else {
            budgetDao.insert(
                BudgetEntity(
                    currencyCode = draft.limit.currencyCode,
                    currencyScale = draft.limit.scale,
                    amountMinor = draft.limit.amountMinor,
                    scope = draft.scope,
                    categoryId = draft.categoryId,
                    startYearMonth = draft.startYearMonth,
                    isActive = draft.isActive,
                    createdAtEpochMillis = now,
                    updatedAtEpochMillis = now,
                ),
            )
        }
    }

    override suspend fun setBudgetActive(id: Long, active: Boolean) {
        budgetDao.updateActive(
            id = id,
            active = active,
            updatedAtEpochMillis = clock.nowEpochMillis(),
        )
    }

    override suspend fun deleteBudget(id: Long) {
        budgetDao.deleteById(id)
    }

    private suspend fun validateDraft(draft: BudgetDraft) {
        require(draft.limit.isPositive) {
            "Budget limit must be strictly positive"
        }

        val currencySpec = currencyRegistry.requireByCode(draft.limit.currencyCode)
        require(draft.limit.scale == currencySpec.fractionDigits) {
            "Scale ${draft.limit.scale} does not match ${currencySpec.code} fraction digits (${currencySpec.fractionDigits})"
        }

        when (draft.scope) {
            BudgetScope.OVERALL -> {
                require(draft.categoryId == null) {
                    "Overall budget must not specify a categoryId"
                }
            }

            BudgetScope.CATEGORY -> {
                val categoryId = requireNotNull(draft.categoryId) {
                    "Category budget requires a categoryId"
                }
                val category = requireNotNull(categoryDao.getById(categoryId)) {
                    "Category not found: $categoryId"
                }
                require(category.type == TransactionType.EXPENSE) {
                    "Category budgets only support EXPENSE categories"
                }
                require(!category.isArchived) {
                    "Cannot create or update a budget for an archived category ($categoryId)"
                }
            }
        }
    }
}
