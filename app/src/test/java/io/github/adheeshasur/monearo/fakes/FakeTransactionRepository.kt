package io.github.adheeshasur.monearo.fakes

import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository
import java.util.Locale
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

    var observeError: Throwable? = null

    fun currentTransactions(): List<Transaction> = state.value

    override fun observeTransactions(filter: TransactionFilter): Flow<List<Transaction>> =
        state.map { list ->
            observeError?.let { throw it }
            val normalizedCurrency = filter.currencyCode
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.uppercase(Locale.ROOT)
            val normalizedQuery = filter.searchQuery.trim().lowercase(Locale.ROOT)

            list.filter { tx ->
                (filter.type == null || tx.type == filter.type) &&
                    (filter.categoryId == null || tx.categoryId == filter.categoryId) &&
                    (normalizedCurrency == null || tx.money.currencyCode == normalizedCurrency) &&
                    (filter.startDate == null || !tx.transactionDate.isBefore(filter.startDate)) &&
                    (filter.endDate == null || !tx.transactionDate.isAfter(filter.endDate)) &&
                    (normalizedQuery.isEmpty() || tx.note.orEmpty().lowercase(Locale.ROOT).contains(normalizedQuery))
            }.sortedWith(
                compareByDescending<Transaction> { it.transactionDate }
                    .thenByDescending { it.createdAtEpochMillis }
                    .thenByDescending { it.id },
            )
        }

    override fun observeRecentTransactions(limit: Int): Flow<List<Transaction>> {
        require(limit > 0) { "Recent transactions limit must be positive, got: $limit" }
        return state.map { list ->
            observeError?.let { throw it }
            list.sortedWith(
                compareByDescending<Transaction> { it.transactionDate }
                    .thenByDescending { it.createdAtEpochMillis }
                    .thenByDescending { it.id },
            ).take(limit)
        }
    }

    override fun observeTransactionCount(): Flow<Int> =
        state.map { list ->
            observeError?.let { throw it }
            list.size
        }

    override fun observeDistinctCurrencyCodes(): Flow<List<String>> =
        state.map { list ->
            observeError?.let { throw it }
            list.map { it.money.currencyCode }.distinct().sorted()
        }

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
