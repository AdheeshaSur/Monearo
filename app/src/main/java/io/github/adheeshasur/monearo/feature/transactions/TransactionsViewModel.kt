package io.github.adheeshasur.monearo.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.adheeshasur.monearo.core.formatting.DateFormatter
import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.core.time.PeriodBoundaries
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.CurrencySpec
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class TransactionListItem(
    val id: Long,
    val type: TransactionType,
    val categoryName: String,
    val isCategoryArchived: Boolean,
    val transactionDate: LocalDate,
    val formattedDate: String,
    val note: String?,
    val currencyCode: String,
    val formattedAmount: String,
)

sealed interface TransactionsContentState {
    data object Loading : TransactionsContentState
    data object EmptyLedger : TransactionsContentState
    data object NoFilterMatches : TransactionsContentState
    data class Data(val items: List<TransactionListItem>) : TransactionsContentState
    data object Error : TransactionsContentState
}

data class TransactionsUiState(
    val searchQuery: String = "",
    val selectedType: TransactionType? = null,
    val selectedCategoryId: Long? = null,
    val selectedCurrencyCode: String? = null,
    val selectedMonth: YearMonth? = null,
    val currentYearMonth: YearMonth,
    val availableCategories: List<Category> = emptyList(),
    val usedCurrencies: List<CurrencySpec> = emptyList(),
    val contentState: TransactionsContentState = TransactionsContentState.Loading,
) {
    val selectedCategory: Category?
        get() = availableCategories.firstOrNull { it.id == selectedCategoryId }

    val selectedCurrency: CurrencySpec?
        get() = selectedCurrencyCode?.let { code ->
            usedCurrencies.firstOrNull { it.code == code }
        }

    val hasActiveFilters: Boolean
        get() = selectedType != null ||
            selectedCategoryId != null ||
            selectedCurrencyCode != null ||
            selectedMonth != null ||
            searchQuery.isNotBlank()

    val showSearchAndFilters: Boolean
        get() = hasActiveFilters ||
            contentState is TransactionsContentState.Data ||
            contentState is TransactionsContentState.NoFilterMatches
}

private data class FilterCriteria(
    val selectedType: TransactionType? = null,
    val selectedCategoryId: Long? = null,
    val selectedCurrencyCode: String? = null,
    val selectedMonth: YearMonth? = null,
)

private data class RepositorySnapshot(
    val totalCount: Int,
    val categories: List<Category>,
    val currencyCodes: List<String>,
    val transactions: List<Transaction>,
    val hasActiveQueryFilter: Boolean,
)

private sealed interface SnapshotState {
    data object Loading : SnapshotState
    data class Loaded(val snapshot: RepositorySnapshot) : SnapshotState
    data object Failed : SnapshotState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class TransactionsViewModel(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val currencyRegistry: CurrencyRegistry,
    private val clock: MonearoClock,
    private val localeProvider: () -> Locale = { Locale.getDefault() },
    searchDebounceMillis: Long = DEFAULT_SEARCH_DEBOUNCE_MILLIS,
) : ViewModel() {

    private val searchQueryState = MutableStateFlow("")
    private val filterCriteriaState = MutableStateFlow(FilterCriteria())
    private val allCategoriesCache = MutableStateFlow<List<Category>>(emptyList())
    private val retryTrigger = MutableStateFlow(0)

    private val debouncedSearchQuery: Flow<String> = searchQueryState
        .map { it.trim() }
        .distinctUntilChanged()
        .debounce { query ->
            if (query.isEmpty() || searchDebounceMillis <= 0L) 0L else searchDebounceMillis
        }

    private val repositoryFilterFlow: Flow<TransactionFilter> = combine(
        filterCriteriaState,
        debouncedSearchQuery,
    ) { criteria, debouncedQuery ->
        TransactionFilter(
            type = criteria.selectedType,
            categoryId = criteria.selectedCategoryId,
            currencyCode = criteria.selectedCurrencyCode,
            startDate = criteria.selectedMonth?.let(PeriodBoundaries::startOfMonth),
            endDate = criteria.selectedMonth?.let(PeriodBoundaries::endOfMonth),
            searchQuery = debouncedQuery,
        )
    }.distinctUntilChanged()

    private val snapshotFlow: Flow<SnapshotState> = retryTrigger.flatMapLatest {
        combine(
            transactionRepository.observeTransactionCount(),
            categoryRepository.observeCategories(type = null, includeArchived = true),
            transactionRepository.observeDistinctCurrencyCodes(),
            repositoryFilterFlow.flatMapLatest { filter ->
                transactionRepository.observeTransactions(filter)
                    .map { transactions -> filter to transactions }
            },
        ) { totalCount, categories, currencyCodes, (activeFilter, transactions) ->
            allCategoriesCache.value = categories
            SnapshotState.Loaded(
                RepositorySnapshot(
                    totalCount = totalCount,
                    categories = categories,
                    currencyCodes = currencyCodes,
                    transactions = transactions,
                    hasActiveQueryFilter = activeFilter.hasAnyConstraint(),
                ),
            ) as SnapshotState
        }
            .onStart { emit(SnapshotState.Loading) }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                emit(SnapshotState.Failed)
            }
    }

    val uiState: StateFlow<TransactionsUiState> = combine(
        searchQueryState,
        filterCriteriaState,
        snapshotFlow,
    ) { searchQuery, criteria, snapshotState ->
        when (snapshotState) {
            SnapshotState.Loading -> TransactionsUiState(
                searchQuery = searchQuery,
                selectedType = criteria.selectedType,
                selectedCategoryId = criteria.selectedCategoryId,
                selectedCurrencyCode = criteria.selectedCurrencyCode,
                selectedMonth = criteria.selectedMonth,
                currentYearMonth = clock.currentYearMonth(),
                contentState = TransactionsContentState.Loading,
            )

            SnapshotState.Failed -> TransactionsUiState(
                searchQuery = searchQuery,
                selectedType = criteria.selectedType,
                selectedCategoryId = criteria.selectedCategoryId,
                selectedCurrencyCode = criteria.selectedCurrencyCode,
                selectedMonth = criteria.selectedMonth,
                currentYearMonth = clock.currentYearMonth(),
                contentState = TransactionsContentState.Error,
            )

            is SnapshotState.Loaded -> buildUiState(
                searchQuery = searchQuery,
                criteria = criteria,
                snapshot = snapshotState.snapshot,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = TransactionsUiState(
            currentYearMonth = clock.currentYearMonth(),
            contentState = TransactionsContentState.Loading,
        ),
    )

    fun onSearchQueryChanged(query: String) {
        searchQueryState.value = query
    }

    fun clearSearch() {
        searchQueryState.value = ""
    }

    fun selectType(type: TransactionType?) {
        val currentCategories = allCategoriesCache.value
        filterCriteriaState.update { current ->
            val keepSelectedCategory = current.selectedCategoryId?.let { selectedId ->
                if (type == null) {
                    true
                } else {
                    val category = currentCategories.firstOrNull { it.id == selectedId }
                    category?.type == type
                }
            } ?: false

            current.copy(
                selectedType = type,
                selectedCategoryId = if (keepSelectedCategory) current.selectedCategoryId else null,
            )
        }
    }

    fun selectCategory(categoryId: Long?) {
        filterCriteriaState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun selectCurrency(currencyCode: String?) {
        filterCriteriaState.update { it.copy(selectedCurrencyCode = currencyCode) }
    }

    fun selectMonth(month: YearMonth?) {
        filterCriteriaState.update { it.copy(selectedMonth = month) }
    }

    fun clearAllFilters() {
        searchQueryState.value = ""
        filterCriteriaState.value = FilterCriteria()
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    private fun buildUiState(
        searchQuery: String,
        criteria: FilterCriteria,
        snapshot: RepositorySnapshot,
    ): TransactionsUiState {
        val locale = localeProvider()
        val categoriesById = snapshot.categories.associateBy { it.id }

        val visibleCategories = snapshot.categories
            .filter { category ->
                criteria.selectedType == null || category.type == criteria.selectedType
            }
            .sortedWith(compareBy<Category>({ it.isArchived }, { it.name.lowercase(locale) }))

        val usedCurrencySpecs = snapshot.currencyCodes
            .map { code ->
                currencyRegistry.findByCode(code)
                    ?: CurrencySpec(
                        code = code,
                        fractionDigits = 2,
                        displayName = code,
                    )
            }

        val items = snapshot.transactions.map { transaction ->
            val category = categoriesById[transaction.categoryId]
            val signPrefix = when (transaction.type) {
                TransactionType.EXPENSE -> "-"
                TransactionType.INCOME -> "+"
            }
            TransactionListItem(
                id = transaction.id,
                type = transaction.type,
                categoryName = category?.name.orEmpty(),
                isCategoryArchived = category?.isArchived == true,
                transactionDate = transaction.transactionDate,
                formattedDate = DateFormatter.formatMedium(transaction.transactionDate, locale),
                note = transaction.note?.takeIf { it.isNotBlank() },
                currencyCode = transaction.money.currencyCode,
                formattedAmount = "$signPrefix${MoneyFormatter.format(transaction.money, locale)}",
            )
        }

        val contentState = when {
            items.isNotEmpty() -> TransactionsContentState.Data(items)
            snapshot.totalCount == 0 && !snapshot.hasActiveQueryFilter ->
                TransactionsContentState.EmptyLedger
            else -> TransactionsContentState.NoFilterMatches
        }

        return TransactionsUiState(
            searchQuery = searchQuery,
            selectedType = criteria.selectedType,
            selectedCategoryId = criteria.selectedCategoryId,
            selectedCurrencyCode = criteria.selectedCurrencyCode,
            selectedMonth = criteria.selectedMonth,
            currentYearMonth = clock.currentYearMonth(),
            availableCategories = visibleCategories,
            usedCurrencies = usedCurrencySpecs,
            contentState = contentState,
        )
    }

    private fun TransactionFilter.hasAnyConstraint(): Boolean =
        type != null ||
            categoryId != null ||
            currencyCode != null ||
            startDate != null ||
            endDate != null ||
            searchQuery.isNotBlank()

    companion object {
        const val DEFAULT_SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
