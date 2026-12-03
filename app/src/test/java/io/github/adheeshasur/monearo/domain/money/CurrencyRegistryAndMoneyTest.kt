package io.github.adheeshasur.monearo.domain.money

import java.math.BigDecimal
import java.util.Currency
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyRegistryAndMoneyTest {

    private val registry = CurrencyRegistry()

    @Test
    fun supportsRequiredZeroTwoThreeAndFourDecimalCurrencies() {
        val jpy = registry.findByCode("JPY")
        val usd = registry.findByCode("USD")
        val eur = registry.findByCode("EUR")
        val lkr = registry.findByCode("LKR")
        val inr = registry.findByCode("INR")
        val kwd = registry.findByCode("KWD")

        assertNotNull(jpy)
        assertNotNull(usd)
        assertNotNull(eur)
        assertNotNull(lkr)
        assertNotNull(inr)
        assertNotNull(kwd)

        assertEquals(0, jpy!!.fractionDigits)
        assertEquals(2, usd!!.fractionDigits)
        assertEquals(2, eur!!.fractionDigits)
        assertEquals(2, lkr!!.fractionDigits)
        assertEquals(2, inr!!.fractionDigits)
        assertEquals(3, kwd!!.fractionDigits)

        val fourDecimal = registry.allSupportedCurrencies().filter { it.fractionDigits == 4 }
        assertTrue("Expected at least one 4-decimal ISO currency (e.g. CLF/UYW)", fourDecimal.isNotEmpty())
    }

    @Test
    fun rejectsObsoleteInvalidAndPseudoCurrencyCodes() {
        val obsoleteCodes = listOf("DEM", "BEF", "ITL", "FRF", "ESP", "ATS", "NLG", "HRK", "SLL", "VEF", "ZWL")
        for (code in obsoleteCodes) {
            assertNull("Expected obsolete currency $code to be rejected", registry.findByCode(code))
            assertThrows(IllegalArgumentException::class.java) {
                registry.requireByCode(code)
            }
        }

        val invalidAndPseudoCodes = listOf("", "   ", "US", "USDD", "123", "XXX", "XTS", "XAU", "ZZZ")
        for (code in invalidAndPseudoCodes) {
            assertNull("Expected invalid/pseudo currency '$code' to be rejected", registry.findByCode(code))
        }

        assertThrows(IllegalArgumentException::class.java) {
            registry.requireByCode("XXX")
        }
    }

    @Test
    fun respectsInjectedAvailabilityFilterWithoutAndroidDependencies() {
        val customRegistry = CurrencyRegistry(
            availableCurrencies = setOf(
                Currency.getInstance("USD"),
                Currency.getInstance("DEM"),
                Currency.getInstance("JPY"),
            ),
            availabilityFilter = CurrencyAvailabilityFilter { code -> code != "DEM" },
        )

        assertNotNull(customRegistry.findByCode("USD"))
        assertNotNull(customRegistry.findByCode("JPY"))
        assertNull(customRegistry.findByCode("DEM"))
    }

    @Test
    fun normalizesLowercaseAndWhitespaceCodes() {
        val lkr = registry.findByCode(" lkr ")
        assertNotNull(lkr)
        assertEquals("LKR", lkr!!.code)
    }

    @Test
    fun defaultCurrencyForLocaleResolvesCleanlyWithFallback() {
        assertEquals("USD", registry.defaultCurrencyForLocale(Locale.US).code)
        assertEquals("JPY", registry.defaultCurrencyForLocale(Locale.JAPAN).code)
        assertEquals("USD", registry.defaultCurrencyForLocale(Locale.ROOT).code)
    }

    @Test
    fun moneyArithmeticProtectsCurrencyBoundariesAndOverflow() {
        val usdA = Money(1250L, "USD", 2)
        val usdB = Money(750L, "USD", 2)
        val eur = Money(750L, "EUR", 2)
        val usdWrongScale = Money(750L, "USD", 3)

        assertEquals(Money(2000L, "USD", 2), usdA + usdB)
        assertEquals(Money(500L, "USD", 2), usdA - usdB)
        assertEquals(Money(-1250L, "USD", 2), -usdA)
        assertEquals(BigDecimal("12.50"), usdA.toBigDecimal())

        assertThrows(CurrencyMismatchException::class.java) {
            usdA + eur
        }
        assertThrows(CurrencyMismatchException::class.java) {
            usdA - usdWrongScale
        }
        assertThrows(ArithmeticException::class.java) {
            Money(Long.MAX_VALUE, "JPY", 0) + Money(1L, "JPY", 0)
        }
        assertThrows(ArithmeticException::class.java) {
            Money(Long.MIN_VALUE, "JPY", 0) - Money(1L, "JPY", 0)
        }
    }
}
