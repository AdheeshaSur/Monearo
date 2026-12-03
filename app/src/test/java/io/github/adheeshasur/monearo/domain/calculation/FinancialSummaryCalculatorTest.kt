package io.github.adheeshasur.monearo.domain.calculation

import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.Money
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class FinancialSummaryCalculatorTest {

    private val categories = mapOf(
        1L to Category(1L, "Food & Dining", TransactionType.EXPENSE, false, "expense_food_dining", 1L, 1L),
        2L to Category(2L, "Transport", TransactionType.EXPENSE, false, "expense_transport", 1L, 1L),
        12L to Category(12L, "Salary", TransactionType.INCOME, false, "income_salary", 1L, 1L),
    )

    @Test
    fun summarizesMultiCurrencyPeriodTotalsWithoutMixingCurrencies() {
        val transactions = listOf(
            tx(1L, TransactionType.INCOME, Money(500_000L, "USD", 2), LocalDate.of(2026, 2, 1), 12L),
            tx(2L, TransactionType.EXPENSE, Money(125_00L, "USD", 2), LocalDate.of(2026, 2, 14), 1L),
            tx(3L, TransactionType.EXPENSE, Money(250_000L, "LKR", 2), LocalDate.of(2026, 2, 20), 2L),
            tx(4L, TransactionType.EXPENSE, Money(1_500L, "JPY", 0), LocalDate.of(2026, 2, 28), 1L),
            tx(5L, TransactionType.EXPENSE, Money(99_00L, "USD", 2), LocalDate.of(2026, 3, 1), 1L),
        )

        val summaries = FinancialSummaryCalculator.summarizePeriodByCurrency(
            transactions = transactions,
            period = YearMonth.of(2026, 2),
        )

        assertEquals(3, summaries.size)
        val jpy = summaries[0]
        val lkr = summaries[1]
        val usd = summaries[2]

        assertEquals("JPY", jpy.currencyCode)
        assertEquals(Money(0L, "JPY", 0), jpy.totalIncome)
        assertEquals(Money(1_500L, "JPY", 0), jpy.totalExpense)
        assertEquals(Money(-1_500L, "JPY", 0), jpy.netBalance)

        assertEquals("LKR", lkr.currencyCode)
        assertEquals(Money(-250_000L, "LKR", 2), lkr.netBalance)

        assertEquals("USD", usd.currencyCode)
        assertEquals(Money(500_000L, "USD", 2), usd.totalIncome)
        assertEquals(Money(125_00L, "USD", 2), usd.totalExpense)
        assertEquals(Money(487_500L, "USD", 2), usd.netBalance)
    }

    @Test
    fun respectsLeapYearFebruaryBoundariesAndCategoryPercentagesPerCurrency() {
        val transactions = listOf(
            tx(1L, TransactionType.EXPENSE, Money(3000L, "USD", 2), LocalDate.of(2024, 2, 29), 1L),
            tx(2L, TransactionType.EXPENSE, Money(1000L, "USD", 2), LocalDate.of(2024, 2, 1), 2L),
            tx(3L, TransactionType.EXPENSE, Money(9999L, "USD", 2), LocalDate.of(2024, 3, 1), 1L),
            tx(4L, TransactionType.EXPENSE, Money(5000L, "KWD", 3), LocalDate.of(2024, 2, 29), 1L),
        )

        val leapFeb = transactions.filter {
            it.transactionDate >= LocalDate.of(2024, 2, 1) && it.transactionDate <= LocalDate.of(2024, 2, 29)
        }
        val periodSummary = FinancialSummaryCalculator.summarizePeriodByCurrency(
            transactions = transactions,
            period = YearMonth.of(2024, 2),
        )
        assertEquals(Money(4000L, "USD", 2), periodSummary.first { it.currencyCode == "USD" }.totalExpense)

        val byCategory = FinancialSummaryCalculator.summarizeCategoriesByCurrency(
            transactions = leapFeb,
            categoriesById = categories,
        )
        val usdBreakdown = byCategory.getValue("USD")
        assertEquals(2, usdBreakdown.size)
        assertEquals(1L, usdBreakdown[0].categoryId)
        assertEquals(BigDecimal("75.00"), usdBreakdown[0].percentageOfTotal)
        assertEquals(2L, usdBreakdown[1].categoryId)
        assertEquals(BigDecimal("25.00"), usdBreakdown[1].percentageOfTotal)

        val kwdBreakdown = byCategory.getValue("KWD")
        assertEquals(BigDecimal("100.00"), kwdBreakdown.single().percentageOfTotal)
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
