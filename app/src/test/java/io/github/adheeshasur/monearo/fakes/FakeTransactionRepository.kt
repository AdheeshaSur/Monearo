package io.github.adheeshasur.monearo.fakes

import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeTransactionRepository(
    initialTransactions: List<Transaction> = emptyList(),
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : TransactionRepository {

    private val state = MutableStateFlow(initialTransactions)
    private var nextId = (initialTransactions.maxOfOrNull { it.id } ?: 0L) + 1L

    var saveError: Throwable? = null
    var deleteError: Throwable? = null
    var pendingSaveGate: CompletableDeferred<Unit>? = null
    var addCallCount: Int = 0
        private set
    var updateCallCount: Int = 0
        private set
    var deleteCallCount: Int = 0
        private set

    fun currentTransactions(): List<Transaction> = state.value

    override fun observeTransactions(filter: TransactionFilter): Flow<List<Transaction>> =
        state.map { it }

    override fun observeById(id: Long): Flow<Transaction?> =
        state.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun getById(id: Long): Transaction? =
        state.value.firstOrNull { it.id == id }

    override suspend fun addTransaction(draft: TransactionDraft): Long {
        addCallCount++
        pendingSaveGate?.await()
        saveError?.let { throw it }

        val now = nowProvider()
        val id = nextId++
        val created = Transaction(
            id = id,
            type = draft.type,
            money = draft.money,
            transactionDate = draft.transactionDate,
            categoryId = draft.categoryId,
            note = draft.note?.trim()?.takeIf { it.isNotEmpty() },
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )
        state.update { it + created }
        return id
    }

    override suspend fun updateTransaction(id: Long, draft: TransactionDraft) {
        updateCallCount++
        pendingSaveGate?.await()
        saveError?.let { throw it }

        val existing = requireNotNull(getById(id)) { "Transaction not found: $id" }
        val updated = existing.copy(
            type = draft.type,
            money = draft.money,
            transactionDate = draft.transactionDate,
            categoryId = draft.categoryId,
            note = draft.note?.trim()?.takeIf { it.isNotEmpty() },
            updatedAtEpochMillis = nowProvider(),
        )
        state.update { list -> list.map { if (it.id == id) updated else it } }
    }

    override suspend fun deleteTransaction(id: Long) {
        deleteCallCount++
        deleteError?.let { throw it }
        state.update { list -> list.filterNot { it.id == id } }
    }
}
