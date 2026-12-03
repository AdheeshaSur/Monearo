package io.github.adheeshasur.monearo.domain.repository

import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    fun observeTransactions(filter: TransactionFilter = TransactionFilter()): Flow<List<Transaction>>

    fun observeRecentTransactions(limit: Int = 5): Flow<List<Transaction>>

    fun observeTransactionCount(): Flow<Int>

    fun observeDistinctCurrencyCodes(): Flow<List<String>>

    fun observeById(id: Long): Flow<Transaction?>

    suspend fun getById(id: Long): Transaction?

    suspend fun addTransaction(draft: TransactionDraft): Long

    suspend fun updateTransaction(id: Long, draft: TransactionDraft)

    suspend fun deleteTransaction(id: Long)
}
