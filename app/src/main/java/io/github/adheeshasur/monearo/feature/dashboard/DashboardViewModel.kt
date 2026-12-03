package io.github.adheeshasur.monearo.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.core.time.PeriodBoundaries
import io.github.adheeshasur.monearo.domain.calculation.FinancialSummaryCalculator
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionFilter
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository
import io.github.adheeshasur.monearo.feature.transactions.TransactionListItem
import io.github.adheeshasur.monearo.feature.transactions.toTransactionListItem
import java.text.NumberFormat
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class NetBalanceSign {
    POSITIVE,
    NEGATIVE,
    ZERO,
}

data class DashboardCategorySpendingItem(
    val categoryId: Long,
    val categoryName: String,
    val isArchived: Boolean,
    val formattedAmount: String,
    val percentageText: String,
    val progressFraction: Float,
)

data class DashboardCurrencySection(
    val currencyCode: String,
    val currencyDisplayName: String,
    val formattedIncome: String,
    val formattedExpense: String,
    val formattedNetBalance: String,
    val netBalanceSign: NetBalanceSign,
    val transactionCount: Int,
    val categorySpending: List<DashboardCategorySpendingItem>,
)

sealed interface DashboardContentState {
    data object Loading : DashboardContentState
    data object EmptyLedger : DashboardContentState
    data class EmptyPeriod(
        val formattedMonth: String,
        val recentTransactions: List<TransactionListItem>,
    ) : DashboardContentState

    data class Data(
        val currencySections: List<DashboardCurrencySection>,
        val recentTransactions: List<TransactionListItem>,
    ) : DashboardContentState

    data object Error : DashboardContentState
}

data class DashboardUiState(
    val selectedMonth: YearMonth,
    val currentMonth: YearMonth,
    val formattedSelectedMonth: String,
    val contentState: DashboardContentState = DashboardContentState.Loading,
) {
    val canGoToNextMonth: Boolean
        get() = selectedMonth < currentMonth

    val isCurrentMonth: Boolean
        get() = selectedMonth == currentMonth
}

private data class DashboardSnapshot(
    val selectedMonth: YearMonth,
    val totalCount: Int,
    val categories: List<Category>,
    val monthTransactions: List<Transaction>,
    val recentTransactions: List<Transaction>,
)

private sealed interface DashboardSnapshotState {
    data object Loading : DashboardSnapshotState
    data class Loaded(val snapshot: DashboardSnapshot) : DashboardSnapshotState
    data object Failed : DashboardSnapshotState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val currencyRegistry: CurrencyRegistry,
    private val clock: MonearoClock,
    private val localeProvider: () -> Locale = { Locale.getDefault() },
) : ViewModel() {

    private val initialMonth = clock.currentYearMonth()
    private val selectedMonthState = MutableStateFlow(initialMonth)
    private val retryTrigger = MutableStateFlow(0)

    private val snapshotFlow: Flow<DashboardSnapshotState> = retryTrigger.flatMapLatest {
        combine(
            transactionRepository.observeTransactionCount(),
            categoryRepository.observeCategories(type = null, includeArchived = true),
            selectedMonthState.flatMapLatest { month ->
                val filter = TransactionFilter(
                    startDate = PeriodBoundaries.startOfMonth(month),
                    endDate = PeriodBoundaries.endOfMonth(month),
                )
                transactionRepository.observeTransactions(filter)
                    .map { txs -> month to txs }
            },
            transactionRepository.observeRecentTransactions(RECENT_TRANSACTIONS_LIMIT),
        ) { totalCount, categories, (month, monthTransactions), recentTransactions ->
            DashboardSnapshotState.Loaded(
                DashboardSnapshot(
                    selectedMonth = month,
                    totalCount = totalCount,
                    categories = categories,
                    monthTransactions = monthTransactions,
                    recentTransactions = recentTransactions,
                ),
            ) as DashboardSnapshotState
        }
            .onStart { emit(DashboardSnapshotState.Loading) }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                emit(DashboardSnapshotState.Failed)
            }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        selectedMonthState,
        snapshotFlow,
    ) { selectedMonth, snapshotState ->
        val locale = localeProvider()
        val currentMonth = clock.currentYearMonth()
        val formattedMonth = formatMonthTitle(selectedMonth, locale)

        when (snapshotState) {
            DashboardSnapshotState.Loading -> DashboardUiState(
                selectedMonth = selectedMonth,
                currentMonth = currentMonth,
                formattedSelectedMonth = formattedMonth,
                contentState = DashboardContentState.Loading,
            )

            DashboardSnapshotState.Failed -> DashboardUiState(
                selectedMonth = selectedMonth,
                currentMonth = currentMonth,
                formattedSelectedMonth = formattedMonth,
                contentState = DashboardContentState.Error,
            )

            is DashboardSnapshotState.Loaded -> buildUiState(
                currentMonth = currentMonth,
                snapshot = snapshotState.snapshot,
                locale = locale,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = DashboardUiState(
            selectedMonth = initialMonth,
            currentMonth = initialMonth,
            formattedSelectedMonth = formatMonthTitle(initialMonth, localeProvider()),
            contentState = DashboardContentState.Loading,
        ),
    )

    fun goToPreviousMonth() {
        selectedMonthState.update { it.minusMonths(1) }
    }

    fun goToNextMonth() {
        val currentMonth = clock.currentYearMonth()
        selectedMonthState.update { selected ->
            if (selected < currentMonth) selected.plusMonths(1) else selected
        }
    }

    fun goToCurrentMonth() {
        selectedMonthState.value = clock.currentYearMonth()
    }

    fun selectMonth(month: YearMonth) {
        val currentMonth = clock.currentYearMonth()
        if (month <= currentMonth) {
            selectedMonthState.value = month
        }
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    private fun buildUiState(
        currentMonth: YearMonth,
        snapshot: DashboardSnapshot,
        locale: Locale,
    ): DashboardUiState {
        val formattedMonth = formatMonthTitle(snapshot.selectedMonth, locale)
        val categoriesById = snapshot.categories.associateBy { it.id }

        val recentItems = snapshot.recentTransactions.map { transaction ->
            transaction.toTransactionListItem(
                category = categoriesById[transaction.categoryId],
                locale = locale,
            )
        }

        if (snapshot.totalCount == 0) {
            return DashboardUiState(
                selectedMonth = snapshot.selectedMonth,
                currentMonth = currentMonth,
                formattedSelectedMonth = formattedMonth,
                contentState = DashboardContentState.EmptyLedger,
            )
        }

        if (snapshot.monthTransactions.isEmpty()) {
            return DashboardUiState(
                selectedMonth = snapshot.selectedMonth,
                currentMonth = currentMonth,
                formattedSelectedMonth = formattedMonth,
                contentState = DashboardContentState.EmptyPeriod(
                    formattedMonth = formattedMonth,
                    recentTransactions = recentItems,
                ),
            )
        }

        val periodSummaries = FinancialSummaryCalculator.summarizePeriodByCurrency(
            transactions = snapshot.monthTransactions,
            period = snapshot.selectedMonth,
        )
        val categoriesByCurrency = FinancialSummaryCalculator.summarizeCategoriesByCurrency(
            transactions = snapshot.monthTransactions,
            categoriesById = categoriesById,
            type = TransactionType.EXPENSE,
        )

        val percentFormatter = NumberFormat.getPercentInstance(locale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }

        val sections = periodSummaries.map { summary ->
            val currencyDisplayName = currencyRegistry.findByCode(summary.currencyCode)?.displayName
                ?: summary.currencyCode
            val netSign = when {
                summary.netBalance.amountMinor > 0L -> NetBalanceSign.POSITIVE
                summary.netBalance.amountMinor < 0L -> NetBalanceSign.NEGATIVE
                else -> NetBalanceSign.ZERO
            }
            val formattedNet = when {
                summary.netBalance.amountMinor > 0L ->
                    "+${MoneyFormatter.format(summary.netBalance, locale)}"
                summary.netBalance.amountMinor < 0L && summary.netBalance.amountMinor != Long.MIN_VALUE ->
                    "-${MoneyFormatter.format(-summary.netBalance, locale)}"
                else -> MoneyFormatter.format(summary.netBalance, locale)
            }

            val categoryItems = categoriesByCurrency[summary.currencyCode]
                .orEmpty()
                .map { catSummary ->
                    val category = categoriesById[catSummary.categoryId]
                    val fraction = catSummary.percentageOfTotal.movePointLeft(2)
                    DashboardCategorySpendingItem(
                        categoryId = catSummary.categoryId,
                        categoryName = catSummary.categoryName,
                        isArchived = category?.isArchived == true,
                        formattedAmount = MoneyFormatter.format(catSummary.totalAmount, locale),
                        percentageText = percentFormatter.format(fraction),
                        progressFraction = fraction.toFloat().coerceIn(0f, 1f),
                    )
                }

            DashboardCurrencySection(
                currencyCode = summary.currencyCode,
                currencyDisplayName = currencyDisplayName,
                formattedIncome = MoneyFormatter.format(summary.totalIncome, locale),
                formattedExpense = MoneyFormatter.format(summary.totalExpense, locale),
                formattedNetBalance = formattedNet,
                netBalanceSign = netSign,
                transactionCount = summary.transactionCount,
                categorySpending = categoryItems,
            )
        }

        return DashboardUiState(
            selectedMonth = snapshot.selectedMonth,
            currentMonth = currentMonth,
            formattedSelectedMonth = formattedMonth,
            contentState = DashboardContentState.Data(
                currencySections = sections,
                recentTransactions = recentItems,
            ),
        )
    }

    private fun formatMonthTitle(
        yearMonth: YearMonth,
        locale: Locale,
    ): String {
        val monthName = yearMonth.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        return "$monthName ${yearMonth.year}"
    }

    companion object {
        const val RECENT_TRANSACTIONS_LIMIT = 5
    }
}
