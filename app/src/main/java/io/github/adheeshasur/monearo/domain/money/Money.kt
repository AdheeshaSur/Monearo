package io.github.adheeshasur.monearo.domain.money

import java.math.BigDecimal

class CurrencyMismatchException(
    expectedCode: String,
    expectedScale: Int,
    actualCode: String,
    actualScale: Int,
) : IllegalArgumentException(
    "Cannot combine different currencies or scales: $expectedCode(scale=$expectedScale) vs $actualCode(scale=$actualScale)",
)

/**
 * Exact monetary amount represented in integer minor units (Long) with ISO 4217 currency code
 * and fraction-digit scale. Never uses Float or Double.
 */
data class Money(
    val amountMinor: Long,
    val currencyCode: String,
    val scale: Int,
) {
    init {
        require(CODE_REGEX.matches(currencyCode)) {
            "Currency code must be 3 uppercase letters, got: $currencyCode"
        }
        require(scale in CurrencySpec.MIN_FRACTION_DIGITS..CurrencySpec.MAX_FRACTION_DIGITS) {
            "Scale must be in ${CurrencySpec.MIN_FRACTION_DIGITS}..${CurrencySpec.MAX_FRACTION_DIGITS}, got: $scale"
        }
    }

    val isZero: Boolean get() = amountMinor == 0L
    val isPositive: Boolean get() = amountMinor > 0L
    val isNegative: Boolean get() = amountMinor < 0L

    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(amountMinor, scale)

    fun requireSameCurrency(other: Money) {
        if (currencyCode != other.currencyCode || scale != other.scale) {
            throw CurrencyMismatchException(
                expectedCode = currencyCode,
                expectedScale = scale,
                actualCode = other.currencyCode,
                actualScale = other.scale,
            )
        }
    }

    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return copy(amountMinor = Math.addExact(amountMinor, other.amountMinor))
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return copy(amountMinor = Math.subtractExact(amountMinor, other.amountMinor))
    }

    operator fun unaryMinus(): Money = copy(amountMinor = Math.negateExact(amountMinor))

    companion object {
        private val CODE_REGEX = Regex("^[A-Z]{3}$")

        fun zero(currency: CurrencySpec): Money =
            Money(amountMinor = 0L, currencyCode = currency.code, scale = currency.fractionDigits)

        fun zero(currencyCode: String, scale: Int): Money =
            Money(amountMinor = 0L, currencyCode = currencyCode, scale = scale)

        fun ofMinor(amountMinor: Long, currency: CurrencySpec): Money =
            Money(amountMinor = amountMinor, currencyCode = currency.code, scale = currency.fractionDigits)
    }
}
