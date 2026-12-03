package io.github.adheeshasur.monearo.navigation

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonearoRoutesTest {

    @Test
    fun topLevelDestinationsAreOrderedAndUnique() {
        val routes = TopLevelDestination.entries.map { it.route }
        assertEquals(4, routes.size)
        assertEquals(routes.distinct().size, routes.size)
        assertEquals(
            listOf(
                MonearoRoute.Dashboard,
                MonearoRoute.Transactions,
                MonearoRoute.Budgets,
                MonearoRoute.Reports,
            ),
            routes,
        )
    }

    @Test
    fun javaTimeCalendarApisWorkOnJvm() {
        val leapYearMonth = YearMonth.of(2024, 2)
        assertEquals(LocalDate.of(2024, 2, 29), leapYearMonth.atEndOfMonth())
        assertTrue(leapYearMonth.isLeapYear)
    }
}
