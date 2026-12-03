package io.github.adheeshasur.monearo.data.repository

import androidx.room.withTransaction
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.dao.CategoryDao
import io.github.adheeshasur.monearo.data.local.dao.TransactionDao
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.entity.TransactionEntity
import io.github.adheeshasur.monearo.data.mapper.toDomain
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomTransactionRepository(
    private val database: MonearoDatabase,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val currencyRegistry: CurrencyRegistry,
    private val clock: MonearoClock,
) : TransactionRepository {

    override fun observeTransactions(filter: TransactionFilter): Flow<List<Transaction>> {
        val normalizedCurrency = filter.currencyCode
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.uppercase(Locale.ROOT)
        val searchPattern = buildLikePattern(filter.searchQuery)

        return transactionDao.observeTransactions(
            type = filter.type,
            categoryId = filter.categoryId,
            currencyCode = normalizedCurrency,
            startDate = filter.startDate,
            endDate = filter.endDate,
            searchPattern = searchPattern,
        ).map { entities -> entities.map(TransactionEntity::toDomain) }
    }

    override fun observeRecentTransactions(limit: Int): Flow<List<Transaction>> {
        require(limit > 0) { "Recent transactions limit must be positive, got: $limit" }
        return transactionDao.observeRecentTransactions(limit)
            .map { entities -> entities.map(TransactionEntity::toDomain) }
    }

    override fun observeTransactionCount(): Flow<Int> =
        transactionDao.observeTransactionCount()

    override fun observeDistinctCurrencyCodes(): Flow<List<String>> =
        transactionDao.observeDistinctCurrencyCodes()

    override fun observeById(id: Long): Flow<Transaction?> =
        transactionDao.observeById(id).map { it?.toDomain() }

    override suspend fun getById(id: Long): Transaction? =
        transactionDao.getById(id)?.toDomain()

    override suspend fun addTransaction(draft: TransactionDraft): Long = database.withTransaction {
        validateDraft(draft = draft, existingCategoryId = null)
        val now = clock.nowEpochMillis()
        val entity = TransactionEntity(
            type = draft.type,
            amountMinor = draft.money.amountMinor,
            currencyCode = draft.money.currencyCode,
            currencyScale = draft.money.scale,
            transactionDate = draft.transactionDate,
            categoryId = draft.categoryId,
            note = normalizeNote(draft.note),
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )
        transactionDao.insert(entity)
    }

    override suspend fun updateTransaction(id: Long, draft: TransactionDraft) {
        database.withTransaction {
            val existing = requireNotNull(transactionDao.getById(id)) {
                "Transaction not found: $id"
            }
            validateDraft(draft = draft, existingCategoryId = existing.categoryId)
            transactionDao.update(
                existing.copy(
                    type = draft.type,
                    amountMinor = draft.money.amountMinor,
                    currencyCode = draft.money.currencyCode,
                    currencyScale = draft.money.scale,
                    transactionDate = draft.transactionDate,
                    categoryId = draft.categoryId,
                    note = normalizeNote(draft.note),
                    updatedAtEpochMillis = clock.nowEpochMillis(),
                ),
            )
        }
    }

    override suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    private suspend fun validateDraft(
        draft: TransactionDraft,
        existingCategoryId: Long?,
    ) {
        require(draft.money.isPositive) {
            "Transaction amount must be strictly positive"
        }

        val currencySpec = currencyRegistry.requireByCode(draft.money.currencyCode)
        require(draft.money.scale == currencySpec.fractionDigits) {
            "Scale ${draft.money.scale} does not match ${currencySpec.code} fraction digits (${currencySpec.fractionDigits})"
        }

        val today = clock.today()
        require(!draft.transactionDate.isAfter(today)) {
            "Future-dated transactions are not allowed (${draft.transactionDate} > $today)"
        }

        val category = requireNotNull(categoryDao.getById(draft.categoryId)) {
            "Category not found: ${draft.categoryId}"
        }
        require(category.type == draft.type) {
            "Category type ${category.type} does not match transaction type ${draft.type}"
        }
        if (category.isArchived) {
            require(existingCategoryId == draft.categoryId) {
                "Cannot assign an archived category (${draft.categoryId}) to a transaction"
            }
        }
    }

    private fun normalizeNote(note: String?): String? =
        note?.trim()?.takeIf { it.isNotEmpty() }

    private fun buildLikePattern(query: String): String {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return ""
        val escaped = trimmed
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }
}
