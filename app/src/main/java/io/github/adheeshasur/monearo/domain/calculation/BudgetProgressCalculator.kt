package io.github.adheeshasur.monearo.domain.calculation

import io.github.adheeshasur.monearo.core.time.PeriodBoundaries
import io.github.adheeshasur.monearo.domain.model.Budget
import io.github.adheeshasur.monearo.domain.model.BudgetProgress
import io.github.adheeshasur.monearo.domain.model.BudgetScope
import io.github.adheeshasur.monearo.domain.model.BudgetWarningLevel
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencyAmountCalculator
import io.github.adheeshasur.monearo.domain.money.Money
import java.math.BigDecimal
import java.time.YearMonth

/**
 * Pure Kotlin calendar-month budget calculator.
 *
 * Monthly budget templates repeat for each month on or after startYearMonth with zero carry-over
 * between months and strict currency isolation. In-app warning thresholds trigger at 80% and 100%.
 */
object BudgetProgressCalculator {

    private val EIGHTY = BigDecimal(80)
    private val ONE_HUNDRED = BigDecimal(100)

    fun evaluateMonth(
        month: YearMonth,
        budgets: List<Budget>,
        transactions: List<Transaction>,
        categoriesById: Map<Long, Category>,
    ): List<BudgetProgress> {
        val applicableTemplates = resolveActiveTemplatesForMonth(month, budgets)
        if (applicableTemplates.isEmpty()) return emptyList()

        val monthExpenses = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE && PeriodBoundaries.contains(month, tx.transactionDate)
        }

        return applicableTemplates
            .map { budget ->
                var spent = Money.zero(budget.limit.currencyCode, budget.limit.scale)

                for (tx in monthExpenses) {
                    if (tx.money.currencyCode != budget.limit.currencyCode) continue
                    val matchesScope = when (budget.scope) {
                        BudgetScope.OVERALL -> true
                        BudgetScope.CATEGORY -> tx.categoryId == budget.categoryId
                    }
                    if (matchesScope) {
                        spent += tx.money
                    }
                }

                val remaining = budget.limit - spent
                val percentUsed = CurrencyAmountCalculator.computePercentage(spent, budget.limit)
                val progressRatio = CurrencyAmountCalculator.computeRatio(spent, budget.limit)
                val warningLevel = classifyWarning(spentMinor = spent.amountMinor, limitMinor = budget.limit.amountMinor)
                val categoryName = budget.categoryId?.let { categoriesById[it]?.name }

                BudgetProgress(
                    budget = budget,
                    month = month,
                    categoryName = categoryName,
                    spent = spent,
                    remaining = remaining,
                    percentUsed = percentUsed,
                    progressRatio = progressRatio,
                    warningLevel = warningLevel,
                )
            }
            .sortedWith(
                compareBy<BudgetProgress> { it.budget.scope != BudgetScope.OVERALL }
                    .thenBy { it.budget.limit.currencyCode }
                    .thenBy { it.categoryName ?: "" },
            )
    }

    fun resolveActiveTemplatesForMonth(
        month: YearMonth,
        budgets: List<Budget>,
    ): List<Budget> = budgets
        .asSequence()
        .filter { it.isActive && !it.startYearMonth.isAfter(month) }
        .groupBy { TemplateKey(it.scope, it.categoryId, it.limit.currencyCode) }
        .values
        .map { candidates ->
            candidates.maxWith(
                compareBy<Budget> { it.startYearMonth }.thenBy { it.updatedAtEpochMillis }.thenBy { it.id },
            )
        }

    fun classifyWarning(spentMinor: Long, limitMinor: Long): BudgetWarningLevel {
        if (limitMinor <= 0L) return BudgetWarningLevel.NONE
        if (spentMinor >= limitMinor) return BudgetWarningLevel.REACHED_100
        val spentTimes100 = BigDecimal.valueOf(spentMinor).multiply(ONE_HUNDRED)
        val limitTimes80 = BigDecimal.valueOf(limitMinor).multiply(EIGHTY)
        return if (spentTimes100 >= limitTimes80) {
            BudgetWarningLevel.APPROACHING_80
        } else {
            BudgetWarningLevel.NONE
        }
    }

    private data class TemplateKey(
        val scope: BudgetScope,
        val categoryId: Long?,
        val currencyCode: String,
    )
}
