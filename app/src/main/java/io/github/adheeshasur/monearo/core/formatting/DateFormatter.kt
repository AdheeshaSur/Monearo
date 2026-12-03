package io.github.adheeshasur.monearo.core.formatting

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Locale-aware calendar date formatter using java.time FormatStyle.
 */
object DateFormatter {

    fun formatMedium(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(locale)
            .format(date)
}
