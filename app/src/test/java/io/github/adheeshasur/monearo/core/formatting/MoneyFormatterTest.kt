package io.github.adheeshasur.monearo.core.formatting

import io.github.adheeshasur.monearo.domain.money.Money
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyFormatterTest {

    @Test
    fun formatsZeroTwoThreeAndFourDecimalCurrenciesWithLocaleSeparators() {
        val usdFormatted = MoneyFormatter.format(Money(123456L, "USD", 2), Locale.US)
        assertTrue(usdFormatted.contains("1,234.56"))

        val eurGerman = MoneyFormatter.format(Money(123456L, "EUR", 2), Locale.GERMANY)
        assertTrue(eurGerman.contains("1.234,56"))

        val jpyFormatted = MoneyFormatter.format(Money(1500L, "JPY", 0), Locale.JAPAN)
        assertTrue(jpyFormatted.contains("1,500"))
        assertFalse(jpyFormatted.contains("."))

        val kwdFormatted = MoneyFormatter.format(Money(12050L, "KWD", 3), Locale.US)
        assertTrue(kwdFormatted.contains("12.050"))

        val clfFormatted = MoneyFormatter.format(Money(123450L, "CLF", 4), Locale.US)
        assertTrue(clfFormatted.contains("12.3450"))
    }

    @Test
    fun formatsLkrInrAndNegativeAmountsUsingPlatformLocaleFormatting() {
        val lkrFormatted = MoneyFormatter.format(Money(500005L, "LKR", 2), Locale.US)
        assertTrue(lkrFormatted.contains("5,000.05"))

        val indiaLocale = Locale.forLanguageTag("en-IN")
        val inrFormatted = MoneyFormatter.format(Money(10000050L, "INR", 2), indiaLocale)
        val expectedPlatform = NumberFormat.getCurrencyInstance(indiaLocale).apply {
            currency = Currency.getInstance("INR")
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(BigDecimal("100000.50"))
        assertEquals(expectedPlatform, inrFormatted)
        assertTrue(inrFormatted.contains(".50"))

        val negativeUsd = MoneyFormatter.format(Money(-2550L, "USD", 2), Locale.US)
        assertTrue(negativeUsd.contains("25.50"))
        assertTrue(negativeUsd.contains("-") || negativeUsd.contains("("))
    }
}
