package io.github.adheeshasur.monearo.domain.money

import java.util.Currency
import java.util.Locale

/**
 * Runtime ISO 4217 currency registry backed by platform java.util.Currency data.
 *
 * Filters out pseudo-currencies and invalid fraction-digit definitions while supporting
 * circulating 0, 2, 3, and 4 decimal currencies.
 */
class CurrencyRegistry(
    availableCurrencies: Set<Currency> = Currency.getAvailableCurrencies(),
) {
    private val specsByCode: Map<String, CurrencySpec> = availableCurrencies
        .asSequence()
        .filter { currency ->
            val digits = currency.defaultFractionDigits
            digits in CurrencySpec.MIN_FRACTION_DIGITS..CurrencySpec.MAX_FRACTION_DIGITS &&
                currency.currencyCode !in EXCLUDED_PSEUDO_CODES
        }
        .map { currency ->
            CurrencySpec(
                code = currency.currencyCode,
                fractionDigits = currency.defaultFractionDigits,
                displayName = currency.getDisplayName(Locale.ENGLISH).ifBlank { currency.currencyCode },
            )
        }
        .sortedBy { it.code }
        .associateBy { it.code }

    fun allSupportedCurrencies(): List<CurrencySpec> = specsByCode.values.toList()

    fun findByCode(code: String): CurrencySpec? {
        val normalized = code.trim().uppercase(Locale.ROOT)
        if (!ISO_CODE_REGEX.matches(normalized)) return null
        return specsByCode[normalized]
    }

    fun requireByCode(code: String): CurrencySpec =
        findByCode(code) ?: throw IllegalArgumentException("Unsupported ISO 4217 currency code: $code")

    fun defaultCurrencyForLocale(locale: Locale = Locale.getDefault()): CurrencySpec {
        val localeCurrencyCode = runCatching { Currency.getInstance(locale)?.currencyCode }.getOrNull()
        val fromLocale = localeCurrencyCode?.let(::findByCode)
        return fromLocale ?: findByCode(FALLBACK_CURRENCY_CODE) ?: allSupportedCurrencies().first()
    }

    companion object {
        private const val FALLBACK_CURRENCY_CODE = "USD"
        private val ISO_CODE_REGEX = Regex("^[A-Z]{3}$")

        private val EXCLUDED_PSEUDO_CODES = setOf(
            "XXX", // No currency
            "XTS", // Testing code
            "XAU", // Gold
            "XAG", // Silver
            "XPD", // Palladium
            "XPT", // Platinum
            "XBA", // Bond Markets Unit European Composite Unit
            "XBB", // Bond Markets Unit European Monetary Unit
            "XBC", // Bond Markets Unit European Unit of Account 9
            "XBD", // Bond Markets Unit European Unit of Account 17
            "XDR", // IMF Special Drawing Rights
            "XSU", // SUCRE
            "XUA", // ADB Unit of Account
        )
    }
}
