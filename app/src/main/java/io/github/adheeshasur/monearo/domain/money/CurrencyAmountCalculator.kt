package io.github.adheeshasur.monearo.domain.money

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure Kotlin exact monetary calculations using integer minor units (Long) and BigDecimal.
 *
 * Never mixes currencies and guards against Long overflow via Math.addExact / Math.subtractExact.
 */
object CurrencyAmountCalculator {

    fun sum(amounts: Iterable<Money>, currency: CurrencySpec): Money {
        var total = 0L
        for (money in amounts) {
            if (money.currencyCode != currency.code || money.scale != currency.fractionDigits) {
                throw CurrencyMismatchException(
                    expectedCode = currency.code,
                    expectedScale = currency.fractionDigits,
                    actualCode = money.currencyCode,
                    actualScale = money.scale,
                )
            }
            total = Math.addExact(total, money.amountMinor)
        }
        return Money(amountMinor = total, currencyCode = currency.code, scale = currency.fractionDigits)
    }

    fun groupAndSumByCurrency(amounts: Iterable<Money>): Map<String, Money> {
        val grouped = linkedMapOf<String, Money>()
        for (money in amounts) {
            val existing = grouped[money.currencyCode]
            grouped[money.currencyCode] = if (existing == null) money else existing + money
        }
        return grouped
    }

    fun netBalance(income: Money, expense: Money): Money = income - expense

    fun computePercentage(part: Money, whole: Money): BigDecimal {
        part.requireSameCurrency(whole)
        require(whole.amountMinor > 0L) {
            "Whole amount must be positive to compute percentage, got: ${whole.amountMinor}"
        }
        return BigDecimal.valueOf(part.amountMinor)
            .multiply(ONE_HUNDRED)
            .divide(BigDecimal.valueOf(whole.amountMinor), PERCENTAGE_SCALE, RoundingMode.HALF_UP)
    }

    fun computeRatio(part: Money, whole: Money): BigDecimal {
        part.requireSameCurrency(whole)
        require(whole.amountMinor > 0L) {
            "Whole amount must be positive to compute ratio, got: ${whole.amountMinor}"
        }
        return BigDecimal.valueOf(part.amountMinor)
            .divide(BigDecimal.valueOf(whole.amountMinor), RATIO_SCALE, RoundingMode.DOWN)
    }

    private val ONE_HUNDRED = BigDecimal(100)
    private const val PERCENTAGE_SCALE = 2
    private const val RATIO_SCALE = 4
}
