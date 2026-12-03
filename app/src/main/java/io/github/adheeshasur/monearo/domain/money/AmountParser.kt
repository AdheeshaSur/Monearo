package io.github.adheeshasur.monearo.domain.money

import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.util.Locale

sealed interface AmountParseResult {
    data class Success(val money: Money) : AmountParseResult

    sealed interface Error : AmountParseResult {
        data object EmptyInput : Error
        data object InvalidFormat : Error
        data object NonPositiveAmount : Error
        data class ExcessPrecision(val allowedScale: Int, val actualScale: Int) : Error
        data object AmountOverflow : Error
    }
}

/**
 * Exact BigDecimal-based user amount parser.
 *
 * Respects locale decimal and grouping separators, rejects ambiguous grouping, rejects
 * excess fractional digits without silent rounding, rejects non-positive inputs, and
 * guards against Long minor-unit overflow.
 */
object AmountParser {

    fun parse(
        rawInput: String,
        currency: CurrencySpec,
        locale: Locale = Locale.getDefault(),
    ): AmountParseResult {
        val trimmed = rawInput.trim { it.isWhitespace() || it == '\u00A0' || it == '\u202F' }
        if (trimmed.isEmpty()) return AmountParseResult.Error.EmptyInput

        val symbols = DecimalFormatSymbols.getInstance(locale)
        val decSep = symbols.decimalSeparator
        val grpSep = symbols.groupingSeparator

        val normalized = normalizeInput(trimmed, decSep, grpSep)
            ?: return AmountParseResult.Error.InvalidFormat

        val parsed = runCatching { BigDecimal(normalized) }.getOrNull()
            ?: return AmountParseResult.Error.InvalidFormat

        if (parsed.scale() > currency.fractionDigits) {
            return AmountParseResult.Error.ExcessPrecision(
                allowedScale = currency.fractionDigits,
                actualScale = parsed.scale(),
            )
        }

        if (parsed.compareTo(BigDecimal.ZERO) <= 0) {
            return AmountParseResult.Error.NonPositiveAmount
        }

        val minorUnits = try {
            parsed.movePointRight(currency.fractionDigits).longValueExact()
        } catch (_: ArithmeticException) {
            return AmountParseResult.Error.AmountOverflow
        }

        return AmountParseResult.Success(
            Money(
                amountMinor = minorUnits,
                currencyCode = currency.code,
                scale = currency.fractionDigits,
            ),
        )
    }

    private fun normalizeInput(
        input: String,
        decSep: Char,
        grpSep: Char,
    ): String? {
        // Reject explicit signs or currency/alphabetic symbols
        val unified = buildString(input.length) {
            for (ch in input) {
                when {
                    ch == decSep -> append(ch)
                    isGroupingMatch(ch, grpSep) -> append(grpSep)
                    Character.isDigit(ch) -> {
                        val digit = Character.digit(ch, 10)
                        if (digit < 0) return null
                        append(('0'.code + digit).toChar())
                    }
                    else -> return null
                }
            }
        }

        val decCount = unified.count { it == decSep }
        if (decCount > 1) return null

        val parts = if (decCount == 1) unified.split(decSep, limit = 2) else listOf(unified)
        val rawInt = parts[0]
        val rawFrac = if (parts.size == 2) parts[1] else null

        if (rawFrac != null && (rawFrac.isEmpty() || rawFrac.any { !it.isDigit() })) {
            return null
        }

        val cleanInt = validateAndStripGrouping(rawInt, grpSep) ?: return null
        if (cleanInt.isEmpty() && rawFrac.isNullOrEmpty()) return null

        val safeInt = cleanInt.ifEmpty { "0" }
        return if (rawFrac != null) "$safeInt.$rawFrac" else safeInt
    }

    private fun isGroupingMatch(ch: Char, grpSep: Char): Boolean {
        if (ch == grpSep) return true
        // Treat ASCII space, NBSP, and narrow NBSP interchangeably when locale groups with whitespace
        return isSpaceSeparator(grpSep) && isSpaceSeparator(ch)
    }

    private fun isSpaceSeparator(ch: Char): Boolean =
        ch == ' ' || ch == '\u00A0' || ch == '\u202F'

    private fun validateAndStripGrouping(rawInt: String, grpSep: Char): String? {
        if (rawInt.isEmpty()) return ""
        if (grpSep !in rawInt) {
            return if (rawInt.all { it.isDigit() }) rawInt else null
        }

        val groups = rawInt.split(grpSep)
        if (groups.any { it.isEmpty() || it.any { ch -> !ch.isDigit() } }) {
            return null
        }
        if (groups.size < 2) return null

        // Last integer group must be 3 digits; preceding non-leading groups must be 3 (standard)
        // or 2 (South Asian lakh/crore grouping such as en_IN: 1,00,000).
        val lastGroup = groups.last()
        if (lastGroup.length != 3) return null

        val leadingGroup = groups.first()
        if (leadingGroup.length !in 1..3) return null

        val middleGroups = groups.subList(1, groups.size - 1)
        val allThree = middleGroups.all { it.length == 3 }
        val allTwo = middleGroups.all { it.length == 2 } && leadingGroup.length in 1..2
        if (!allThree && !allTwo) return null

        return groups.joinToString(separator = "")
    }
}
