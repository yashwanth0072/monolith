package com.monolith.finance.core.datetime

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecurrenceCalculatorTest {
    @Test
    fun weeklyMonthlyQuarterlyHalfYearlyYearly() {
        val anchor = LocalDate.of(2026, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 7), RecurrenceCalculator.occurrenceDate(anchor, BillingInterval(IntervalUnit.WEEK, 1), 1))
        assertEquals(LocalDate.of(2026, 2, 28), RecurrenceCalculator.occurrenceDate(anchor, BillingInterval(IntervalUnit.MONTH, 1), 1))
        assertEquals(LocalDate.of(2026, 3, 31), RecurrenceCalculator.occurrenceDate(anchor, BillingInterval(IntervalUnit.MONTH, 1), 2))
        assertEquals(LocalDate.of(2026, 4, 30), RecurrenceCalculator.occurrenceDate(anchor, BillingInterval(IntervalUnit.MONTH, 3), 1))
        assertEquals(LocalDate.of(2026, 7, 31), RecurrenceCalculator.occurrenceDate(anchor, BillingInterval(IntervalUnit.MONTH, 6), 1))
        assertEquals(LocalDate.of(2027, 1, 31), RecurrenceCalculator.occurrenceDate(anchor, BillingInterval(IntervalUnit.MONTH, 12), 1))
    }

    @Test
    fun customIntervalsUseAnchorNotDrift() {
        val anchor = LocalDate.of(2026, 1, 31)
        val everyTwoMonths = BillingInterval(IntervalUnit.MONTH, 2)
        assertEquals(LocalDate.of(2026, 3, 31), RecurrenceCalculator.occurrenceDate(anchor, everyTwoMonths, 1))
        assertEquals(LocalDate.of(2026, 5, 31), RecurrenceCalculator.occurrenceDate(anchor, everyTwoMonths, 2))
        assertEquals(LocalDate.of(2026, 7, 31), RecurrenceCalculator.occurrenceDate(anchor, everyTwoMonths, 3))
        val everyTenDays = BillingInterval(IntervalUnit.DAY, 10)
        assertEquals(LocalDate.of(2026, 2, 10), RecurrenceCalculator.occurrenceDate(anchor, everyTenDays, 1))
    }

    @Test
    fun leapYearsClampAndRecover() {
        val leapAnchor = LocalDate.of(2024, 2, 29)
        assertEquals(LocalDate.of(2025, 2, 28), RecurrenceCalculator.occurrenceDate(leapAnchor, BillingInterval(IntervalUnit.YEAR, 1), 1))
        assertEquals(LocalDate.of(2028, 2, 29), RecurrenceCalculator.occurrenceDate(leapAnchor, BillingInterval(IntervalUnit.YEAR, 1), 4))
        val jan31 = LocalDate.of(2024, 1, 31)
        assertEquals(LocalDate.of(2024, 2, 29), RecurrenceCalculator.occurrenceDate(jan31, BillingInterval(IntervalUnit.MONTH, 1), 1))
        assertEquals(LocalDate.of(2024, 3, 31), RecurrenceCalculator.occurrenceDate(jan31, BillingInterval(IntervalUnit.MONTH, 1), 2))
    }

    @Test
    fun nextOccurrenceAndRange() {
        val anchor = LocalDate.of(2026, 1, 31)
        val interval = BillingInterval(IntervalUnit.MONTH, 1)
        assertEquals(LocalDate.of(2026, 2, 28), RecurrenceCalculator.nextOccurrenceOnOrAfter(anchor, interval, LocalDate.of(2026, 2, 1)))
        assertEquals(LocalDate.of(2026, 3, 31), RecurrenceCalculator.nextOccurrenceOnOrAfter(anchor, interval, LocalDate.of(2026, 3, 1)))
        val occurrences = RecurrenceCalculator.occurrencesBetween(
            anchor,
            interval,
            LocalDate.of(2026, 2, 1),
            LocalDate.of(2026, 4, 30),
        )
        assertEquals(listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30)), occurrences)
    }
}
