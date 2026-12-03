package io.github.adheeshasur.monearo.core.formatting

import android.icu.util.Currency as IcuCurrency
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.domain.money.CurrencyAvailabilityFilter
import java.util.Date

/**
 * Android ICU currency availability filter (available natively on API 24+) that checks
 * whether an ISO 4217 currency code is currently active/legal tender at the current date.
 */
class AndroidIcuCurrencyAvailabilityFilter(
    private val clock: MonearoClock,
) : CurrencyAvailabilityFilter {

    override fun isAvailable(currencyCode: String): Boolean {
        val now = Date(clock.nowEpochMillis())
        return IcuCurrency.isAvailable(currencyCode, now, now)
    }
}
