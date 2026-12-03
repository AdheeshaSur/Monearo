package io.github.adheeshasur.monearo.domain.money

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CurrencyAmountCalculatorTest {

    private val usd = CurrencySpec("USD", 2, "US Dollar")
    private val jpy = CurrencySpec("JPY", 0, "Japanese Yen")

    @Test
    fun sumsSingleCurrencyAndRejectsMixedCurrency() {
        val total = CurrencyAmountCalculator.sum(
            listOf(Money(1050L, "USD", 2), Money(250L, "USD", 2)),
            usd,
        )
        assertEquals(Money(1300L, "USD", 2), total)
        assertEquals(Money(0L, "JPY", 0), CurrencyAmountCalculator.sum(emptyList(), jpy))

        assertThrows(CurrencyMismatchException::class.java) {
            CurrencyAmountCalculator.sum(
                listOf(Money(100L, "USD", 2), Money(100L, "JPY", 0)),
                usd,
            )
        }
    }

    @Test
    fun groupsTotalsByCurrencyWithoutCombining() {
        val grouped = CurrencyAmountCalculator.groupAndSumByCurrency(
            listOf(
                Money(1000L, "USD", 2),
                Money(5000L, "LKR", 2),
                Money(250L, "USD", 2),
                Money(300L, "JPY", 0),
            ),
        )
        assertEquals(3, grouped.size)
        assertEquals(Money(1250L, "USD", 2), grouped["USD"])
        assertEquals(Money(5000L, "LKR", 2), grouped["LKR"])
        assertEquals(Money(300L, "JPY", 0), grouped["JPY"])
    }

    @Test
    fun computesExactPercentagesAndProtectsAgainstOverflow() {
        val percentage = CurrencyAmountCalculator.computePercentage(
            part = Money(250L, "USD", 2),
            whole = Money(1000L, "USD", 2),
        )
        assertEquals(BigDecimal("25.00"), percentage)

        val largeValue = Long.MAX_VALUE / 2
        val largePercentage = CurrencyAmountCalculator.computePercentage(
            part = Money(largeValue, "JPY", 0),
            whole = Money(largeValue, "JPY", 0),
        )
        assertEquals(BigDecimal("100.00"), largePercentage)

        assertThrows(ArithmeticException::class.java) {
            CurrencyAmountCalculator.sum(
                listOf(Money(Long.MAX_VALUE, "JPY", 0), Money(1L, "JPY", 0)),
                jpy,
            )
        }
    }
}
