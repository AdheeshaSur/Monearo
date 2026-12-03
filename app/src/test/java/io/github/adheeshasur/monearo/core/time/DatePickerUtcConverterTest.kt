package io.github.adheeshasur.monearo.core.time

import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.domain.money.Money
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class DatePickerUtcConverterTest {

    @Test
    fun roundTripsLocalDateThroughUtcMillisAcrossNonUtcTimeZones() {
        val originalTz = TimeZone.getDefault()
        try {
            for (zoneId in listOf("America/Los_Angeles", "Asia/Colombo", "Pacific/Kiritimati")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zoneId))
                val dates = listOf(
                    LocalDate.of(2024, 2, 29),
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2026, 12, 31),
                )
                for (date in dates) {
                    val utcMillis = DatePickerUtcConverter.toUtcEpochMillis(date)
                    assertEquals(date, DatePickerUtcConverter.toLocalDate(utcMillis))
                }
            }
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun moneyFormatterToEditableStringPreservesExactScaleAndLocaleDecimal() {
        assertEquals("12.50", MoneyFormatter.toEditableString(Money(1250L, "USD", 2), Locale.US))
        assertEquals("12,50", MoneyFormatter.toEditableString(Money(1250L, "EUR", 2), Locale.GERMANY))
        assertEquals("1500", MoneyFormatter.toEditableString(Money(1500L, "JPY", 0), Locale.JAPAN))
        assertEquals("12.345", MoneyFormatter.toEditableString(Money(12345L, "KWD", 3), Locale.US))
        assertEquals("1.2345", MoneyFormatter.toEditableString(Money(12345L, "CLF", 4), Locale.US))
    }
}
