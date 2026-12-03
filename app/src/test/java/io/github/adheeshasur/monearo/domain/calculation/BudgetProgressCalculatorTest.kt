package io.github.adheeshasur.monearo.domain.calculation

import io.github.adheeshasur.monearo.domain.model.Budget
import io.github.adheeshasur.monearo.domain.model.BudgetScope
import io.github.adheeshasur.monearo.domain.model.BudgetWarningLevel
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.Money
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetProgressCalculatorTest {

    private val categories = mapOf(
        1L to Category(1L, "Food & Dining", TransactionType.EXPENSE, false, "expense_food_dining", 1L, 1L),
        12L to Category(12L, "Salary", TransactionType.INCOME, false, "income_salary", 1L, 1L),
    )

    @Test
    fun classifies79_99And80And100PercentThresholdsWithLargeValueSafety() {
        assertEquals(BudgetWarningLevel.NONE, BudgetProgressCalculator.classifyWarning(79_99L, 100_00L))
        assertEquals(BudgetWarningLevel.APPROACHING_80, BudgetProgressCalculator.classifyWarning(80_00L, 100_00L))
        assertEquals(BudgetWarningLevel.APPROACHING_80, BudgetProgressCalculator.classifyWarning(99_99L, 100_00L))
        assertEquals(BudgetWarningLevel.REACHED_100, BudgetProgressCalculator.classifyWarning(100_00L, 100_00L))
        assertEquals(BudgetWarningLevel.REACHED_100, BudgetProgressCalculator.classifyWarning(150_00L, 100_00L))

        val hugeLimit = Long.MAX_VALUE / 10
        val huge80 = (hugeLimit / 10) * 8
        assertEquals(BudgetWarningLevel.APPROACHING_80, BudgetProgressCalculator.classifyWarning(huge80, hugeLimit))
    }

    @Test
    fun evaluatesRepeatingTemplatesWithoutCarryOverAndIsolatesCurrencies() {
        val janTemplate = Budget(
            id = 1L,
            limit = Money(100_00L, "USD", 2),
            scope = BudgetScope.OVERALL,
            categoryId = null,
            startYearMonth = YearMonth.of(2026, 1),
            isActive = true,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
        )
        val foodCategoryTemplate = Budget(
            id = 2L,
            limit = Money(50_00L, "USD", 2),
            scope = BudgetScope.CATEGORY,
            categoryId = 1L,
            startYearMonth = YearMonth.of(2026, 1),
            isActive = true,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
        )

        val transactions = listOf(
            // January underspent ($10 spent of $100 -> must NOT carry over $90 into February)
            tx(1L, TransactionType.EXPENSE, Money(10_00L, "USD", 2), LocalDate.of(2026, 1, 15), 1L),
            // February spending: $60 on Food, $20 on Food in different currency (JPY), plus $100 income
            tx(2L, TransactionType.EXPENSE, Money(60_00L, "USD", 2), LocalDate.of(2026, 2, 10), 1L),
            tx(3L, TransactionType.EXPENSE, Money(20_00L, "USD", 2), LocalDate.of(2026, 2, 20), 1L),
            tx(4L, TransactionType.EXPENSE, Money(50_000L, "JPY", 0), LocalDate.of(2026, 2, 20), 1L),
            tx(5L, TransactionType.INCOME, Money(500_00L, "USD", 2), LocalDate.of(2026, 2, 5), 12L),
        )

        val febProgress = BudgetProgressCalculator.evaluateMonth(
            month = YearMonth.of(2026, 2),
            budgets = listOf(janTemplate, foodCategoryTemplate),
            transactions = transactions,
            categoriesById = categories,
        )

        assertEquals(2, febProgress.size)
        val overall = febProgress[0]
        assertEquals(Money(80_00L, "USD", 2), overall.spent)
        assertEquals(Money(20_00L, "USD", 2), overall.remaining)
        assertEquals(BigDecimal("80.00"), overall.percentUsed)
        assertEquals(BudgetWarningLevel.APPROACHING_80, overall.warningLevel)

        val food = febProgress[1]
        assertEquals("Food & Dining", food.categoryName)
        assertEquals(Money(80_00L, "USD", 2), food.spent)
        assertEquals(Money(-30_00L, "USD", 2), food.remaining)
        assertEquals(BigDecimal("160.00"), food.percentUsed)
        assertEquals(BudgetWarningLevel.REACHED_100, food.warningLevel)
    }

    @Test
    fun newerStartMonthTemplateSupersedesOlderTemplateForSameScopeAndCurrency() {
        val janBudget = Budget(
            id = 1L,
            limit = Money(100_00L, "USD", 2),
            scope = BudgetScope.OVERALL,
            categoryId = null,
            startYearMonth = YearMonth.of(2026, 1),
            isActive = true,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
        )
        val marBudget = Budget(
            id = 2L,
            limit = Money(200_00L, "USD", 2),
            scope = BudgetScope.OVERALL,
            categoryId = null,
            startYearMonth = YearMonth.of(2026, 3),
            isActive = true,
            createdAtEpochMillis = 2L,
            updatedAtEpochMillis = 2L,
        )

        val feb = BudgetProgressCalculator.evaluateMonth(
            month = YearMonth.of(2026, 2),
            budgets = listOf(janBudget, marBudget),
            transactions = emptyList(),
            categoriesById = categories,
        )
        assertEquals(Money(100_00L, "USD", 2), feb.single().budget.limit)

        val apr = BudgetProgressCalculator.evaluateMonth(
            month = YearMonth.of(2026, 4),
            budgets = listOf(janBudget, marBudget),
            transactions = emptyList(),
            categoriesById = categories,
        )
        assertEquals(Money(200_00L, "USD", 2), apr.single().budget.limit)
    }

    private fun tx(
        id: Long,
        type: TransactionType,
        money: Money,
        date: LocalDate,
        categoryId: Long,
    ): Transaction = Transaction(
        id = id,
        type = type,
        money = money,
        transactionDate = date,
        categoryId = categoryId,
        note = null,
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L,
    )
}
