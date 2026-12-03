package io.github.adheeshasur.monearo.domain.money

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmountParserTest {

    private val usd = CurrencySpec("USD", 2, "US Dollar")
    private val eur = CurrencySpec("EUR", 2, "Euro")
    private val lkr = CurrencySpec("LKR", 2, "Sri Lankan Rupee")
    private val inr = CurrencySpec("INR", 2, "Indian Rupee")
    private val jpy = CurrencySpec("JPY", 0, "Japanese Yen")
    private val kwd = CurrencySpec("KWD", 3, "Kuwaiti Dinar")
    private val clf = CurrencySpec("CLF", 4, "Chilean Unit of Account (UF)")

    @Test
    fun parsesExactAmountsForZeroTwoThreeAndFourDecimalCurrencies() {
        assertEquals(
            AmountParseResult.Success(Money(123456L, "USD", 2)),
            AmountParser.parse("1234.56", usd, Locale.US),
        )
        assertEquals(
            AmountParseResult.Success(Money(10050L, "LKR", 2)),
            AmountParser.parse("100.5", lkr, Locale.US),
        )
        assertEquals(
            AmountParseResult.Success(Money(1500L, "JPY", 0)),
            AmountParser.parse("1,500", jpy, Locale.JAPAN),
        )
        assertEquals(
            AmountParseResult.Success(Money(12345L, "KWD", 3)),
            AmountParser.parse("12.345", kwd, Locale.US),
        )
        assertEquals(
            AmountParseResult.Success(Money(123456L, "CLF", 4)),
            AmountParser.parse("12.3456", clf, Locale.US),
        )
    }

    @Test
    fun parsesLocaleSpecificDecimalAndGroupingSeparators() {
        assertEquals(
            AmountParseResult.Success(Money(123456L, "EUR", 2)),
            AmountParser.parse("1.234,56", eur, Locale.GERMANY),
        )
        assertEquals(
            AmountParseResult.Success(Money(123456L, "EUR", 2)),
            AmountParser.parse("1 234,56", eur, Locale.FRANCE),
        )
        assertEquals(
            AmountParseResult.Success(Money(10000050L, "INR", 2)),
            AmountParser.parse("1,00,000.50", inr, Locale.forLanguageTag("en-IN")),
        )
        assertEquals(
            AmountParseResult.Success(Money(50L, "USD", 2)),
            AmountParser.parse(".50", usd, Locale.US),
        )
    }

    @Test
    fun rejectsExcessPrecisionWithoutSilentRounding() {
        assertEquals(
            AmountParseResult.Error.ExcessPrecision(allowedScale = 2, actualScale = 3),
            AmountParser.parse("10.505", usd, Locale.US),
        )
        assertEquals(
            AmountParseResult.Error.ExcessPrecision(allowedScale = 2, actualScale = 3),
            AmountParser.parse("10.500", usd, Locale.US),
        )
        assertEquals(
            AmountParseResult.Error.ExcessPrecision(allowedScale = 0, actualScale = 1),
            AmountParser.parse("100.5", jpy, Locale.US),
        )
        assertEquals(
            AmountParseResult.Error.ExcessPrecision(allowedScale = 0, actualScale = 1),
            AmountParser.parse("100.0", jpy, Locale.US),
        )
        assertEquals(
            AmountParseResult.Error.ExcessPrecision(allowedScale = 3, actualScale = 4),
            AmountParser.parse("1.2345", kwd, Locale.US),
        )
        assertEquals(
            AmountParseResult.Error.ExcessPrecision(allowedScale = 4, actualScale = 5),
            AmountParser.parse("1.23456", clf, Locale.US),
        )
    }

    @Test
    fun rejectsEmptyNonPositiveMalformedAndAmbiguousInputs() {
        assertEquals(AmountParseResult.Error.EmptyInput, AmountParser.parse("", usd, Locale.US))
        assertEquals(AmountParseResult.Error.EmptyInput, AmountParser.parse("   ", usd, Locale.US))

        assertEquals(AmountParseResult.Error.NonPositiveAmount, AmountParser.parse("0", usd, Locale.US))
        assertEquals(AmountParseResult.Error.NonPositiveAmount, AmountParser.parse("0.00", usd, Locale.US))

        assertEquals(AmountParseResult.Error.InvalidFormat, AmountParser.parse("-10.00", usd, Locale.US))
        assertEquals(AmountParseResult.Error.InvalidFormat, AmountParser.parse("$10.00", usd, Locale.US))
        assertEquals(AmountParseResult.Error.InvalidFormat, AmountParser.parse("10.00.00", usd, Locale.US))
        assertEquals(AmountParseResult.Error.InvalidFormat, AmountParser.parse("10.", usd, Locale.US))
        assertEquals(AmountParseResult.Error.InvalidFormat, AmountParser.parse("12,34", usd, Locale.US))
        assertEquals(AmountParseResult.Error.InvalidFormat, AmountParser.parse("12.34", eur, Locale.GERMANY))
    }

    @Test
    fun handlesLargeAmountsAndRejectsLongOverflow() {
        val largeResult = AmountParser.parse("900000000000000.99", usd, Locale.US)
        assertTrue(largeResult is AmountParseResult.Success)
        assertEquals(90_000_000_000_000_099L, (largeResult as AmountParseResult.Success).money.amountMinor)

        assertEquals(
            AmountParseResult.Error.AmountOverflow,
            AmountParser.parse("99999999999999999.99", usd, Locale.US),
        )
    }
}
