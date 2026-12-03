package io.github.adheeshasur.monearo.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Time abstraction for deterministic date/period checks and testing.
 */
interface MonearoClock {
    fun today(): LocalDate
    fun currentYearMonth(): YearMonth
    fun nowEpochMillis(): Long
}

class SystemMonearoClock(
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
) : MonearoClock {
    override fun today(): LocalDate = LocalDate.now(zoneIdProvider())

    override fun currentYearMonth(): YearMonth = YearMonth.now(zoneIdProvider())

    override fun nowEpochMillis(): Long = Instant.now().toEpochMilli()
}

/**
 * Calendar-month boundary utilities based on java.time.YearMonth and LocalDate.
 */
object PeriodBoundaries {

    fun startOfMonth(month: YearMonth): LocalDate = month.atDay(1)

    fun endOfMonth(month: YearMonth): LocalDate = month.atEndOfMonth()

    fun contains(month: YearMonth, date: LocalDate): Boolean =
        !date.isBefore(month.atDay(1)) && !date.isAfter(month.atEndOfMonth())
}
