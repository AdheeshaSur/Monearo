package io.github.adheeshasur.monearo.domain.money

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.adheeshasur.monearo.MonearoApplication
import io.github.adheeshasur.monearo.core.formatting.AndroidIcuCurrencyAvailabilityFilter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidIcuCurrencyRegistryTest {

    private val fixedClock = object : MonearoClock {
        override fun today(): LocalDate = LocalDate.of(2026, 12, 3)
        override fun currentYearMonth(): YearMonth = YearMonth.of(2026, 12)
        override fun nowEpochMillis(): Long = 1_796_256_000_000L // 2026-12-03T00:00:00Z
    }

    @Test
    fun androidIcuFilterRejectsObsoleteCodesAndKeepsValidDecimals() {
        val registry = CurrencyRegistry(
            availabilityFilter = AndroidIcuCurrencyAvailabilityFilter(fixedClock),
        )

        assertEquals(2, registry.findByCode("USD")?.fractionDigits)
        assertEquals(2, registry.findByCode("EUR")?.fractionDigits)
        assertEquals(2, registry.findByCode("LKR")?.fractionDigits)
        assertEquals(2, registry.findByCode("INR")?.fractionDigits)
        assertEquals(0, registry.findByCode("JPY")?.fractionDigits)
        assertEquals(3, registry.findByCode("KWD")?.fractionDigits)

        val fourDecimal = registry.allSupportedCurrencies().filter { it.fractionDigits == 4 }
        assertTrue("Expected supported 4-decimal currency on Android ICU", fourDecimal.isNotEmpty())

        for (obsolete in listOf("DEM", "BEF", "ITL", "FRF", "ESP", "HRK", "SLL", "VEF")) {
            assertNull("Expected Android ICU filter to reject obsolete $obsolete", registry.findByCode(obsolete))
        }
        for (pseudo in listOf("XXX", "XTS", "XAU")) {
            assertNull("Expected pseudo currency $pseudo to be rejected", registry.findByCode(pseudo))
        }
    }

    @Test
    fun appContainerCurrencyRegistryUsesActiveCurrencyFiltering() {
        val app = ApplicationProvider.getApplicationContext<Context>().applicationContext as MonearoApplication
        val registry = app.appContainer.currencyRegistry

        assertNotNull(registry.findByCode("USD"))
        assertNull(registry.findByCode("DEM"))
        assertNull(registry.findByCode("BEF"))
        assertNull(registry.findByCode("ITL"))
    }
}
