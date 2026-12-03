package io.github.adheeshasur.monearo.domain.calculation

import io.github.adheeshasur.monearo.core.time.PeriodBoundaries
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.CategorySpendingSummary
import io.github.adheeshasur.monearo.domain.model.CurrencyPeriodSummary
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyAmountCalculator
import io.github.adheeshasur.monearo.domain.money.Money
import java.time.YearMonth

/**
 * Pure Kotlin summary and category breakdown calculator.
 *
 * Strictly groups all totals by ISO 4217 currency code and never mixes currencies.
 */
object FinancialSummaryCalculator {

    fun summarizePeriodByCurrency(
        transactions: List<Transaction>,
        period: YearMonth,
    ): List<CurrencyPeriodSummary> {
        val periodTransactions = transactions.filter { PeriodBoundaries.contains(period, it.transactionDate) }
        return summarizeByCurrency(periodTransactions)
    }

    fun summarizeByCurrency(transactions: List<Transaction>): List<CurrencyPeriodSummary> {
        if (transactions.isEmpty()) return emptyList()

        return transactions
            .groupBy { it.money.currencyCode }
            .toSortedMap()
            .map { (currencyCode, items) ->
                val scale = items.first().money.scale
                var income = Money.zero(currencyCode, scale)
                var expense = Money.zero(currencyCode, scale)

                for (tx in items) {
                    when (tx.type) {
                        TransactionType.INCOME -> income += tx.money
                        TransactionType.EXPENSE -> expense += tx.money
                    }
                }

                CurrencyPeriodSummary(
                    currencyCode = currencyCode,
                    currencyScale = scale,
                    totalIncome = income,
                    totalExpense = expense,
                    netBalance = CurrencyAmountCalculator.netBalance(income, expense),
                    transactionCount = items.size,
                )
            }
    }

    fun summarizeCategoriesByCurrency(
        transactions: List<Transaction>,
        categoriesById: Map<Long, Category>,
        type: TransactionType = TransactionType.EXPENSE,
    ): Map<String, List<CategorySpendingSummary>> {
        val filtered = transactions.filter { it.type == type }
        if (filtered.isEmpty()) return emptyMap()

        val result = linkedMapOf<String, List<CategorySpendingSummary>>()

        filtered
            .groupBy { it.money.currencyCode }
            .toSortedMap()
            .forEach { (currencyCode, currencyTransactions) ->
                val scale = currencyTransactions.first().money.scale
                var grandTotal = Money.zero(currencyCode, scale)
                val totalsByCategory = linkedMapOf<Long, Money>()

                for (tx in currencyTransactions) {
                    grandTotal += tx.money
                    val existing = totalsByCategory[tx.categoryId] ?: Money.zero(currencyCode, scale)
                    totalsByCategory[tx.categoryId] = existing + tx.money
                }

                val categorySummaries = totalsByCategory.entries
                    .map { (categoryId, totalAmount) ->
                        val categoryName = categoriesById[categoryId]?.name ?: ""
                        val percentage = if (grandTotal.amountMinor > 0L) {
                            CurrencyAmountCalculator.computePercentage(totalAmount, grandTotal)
                        } else {
                            java.math.BigDecimal.ZERO
                        }
                        CategorySpendingSummary(
                            currencyCode = currencyCode,
                            currencyScale = scale,
                            categoryId = categoryId,
                            categoryName = categoryName,
                            totalAmount = totalAmount,
                            percentageOfTotal = percentage,
                        )
                    }
                    .sortedWith(
                        compareByDescending<CategorySpendingSummary> { it.totalAmount.amountMinor }
                            .thenBy { it.categoryName },
                    )

                result[currencyCode] = categorySummaries
            }

        return result
    }
}
