package io.github.adheeshasur.monearo.domain.money

/**
 * Metadata for an ISO 4217 currency supported by Monearo.
 */
data class CurrencySpec(
    val code: String,
    val fractionDigits: Int,
    val displayName: String,
) {
    init {
        require(CODE_REGEX.matches(code)) {
            "Currency code must be a 3-letter uppercase ISO 4217 code, got: $code"
        }
        require(fractionDigits in MIN_FRACTION_DIGITS..MAX_FRACTION_DIGITS) {
            "Supported fraction digits must be in $MIN_FRACTION_DIGITS..$MAX_FRACTION_DIGITS, got: $fractionDigits for $code"
        }
    }

    fun minorUnitsPerMajor(): Long {
        var factor = 1L
        repeat(fractionDigits) {
            factor *= 10L
        }
        return factor
    }

    companion object {
        const val MIN_FRACTION_DIGITS = 0
        const val MAX_FRACTION_DIGITS = 4
        private val CODE_REGEX = Regex("^[A-Z]{3}$")
    }
}
