package io.github.adheeshasur.monearo.core.formatting

import io.github.adheeshasur.monearo.domain.money.Money
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Locale-aware currency formatter using platform NumberFormat and ISO 4217 Currency metadata.
 *
 * Never hard-codes currency symbols, decimal separators, or fraction-digit counts.
 */
object MoneyFormatter {

    fun format(money: Money, locale: Locale = Locale.getDefault()): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        val currency = runCatching { Currency.getInstance(money.currencyCode) }.getOrNull()
        if (currency != null) {
            formatter.currency = currency
        }
        formatter.minimumFractionDigits = money.scale
        formatter.maximumFractionDigits = money.scale
        return formatter.format(money.toBigDecimal())
    }

    /**
     * Converts a stored [Money] value into an ungrouped, locale-decimal editable input string
     * that round-trips cleanly through [io.github.adheeshasur.monearo.domain.money.AmountParser].
     */
    fun toEditableString(money: Money, locale: Locale = Locale.getDefault()): String {
        val plain = money.toBigDecimal().toPlainString()
        val decimalSeparator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        return if (decimalSeparator == '.') plain else plain.replace('.', decimalSeparator)
    }
}
