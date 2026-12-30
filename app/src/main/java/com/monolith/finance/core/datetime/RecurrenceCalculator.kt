package com.monolith.finance.core.datetime

import java.time.LocalDate

enum class IntervalUnit { DAY, WEEK, MONTH, YEAR }

data class BillingInterval(val unit: IntervalUnit, val count: Int) {
    init {
        require(count >= 1) { "Interval count must be at least 1" }
    }
}

object RecurrenceCalculator {
    /**
     * Deterministic occurrence date computed from the original anchor (never iteratively),
     * so month-end and leap-year dates do not drift.
     */
    fun occurrenceDate(anchor: LocalDate, interval: BillingInterval, occurrenceIndex: Int): LocalDate {
        require(occurrenceIndex >= 0) { "Occurrence index must be non-negative" }
        val steps = Math.multiplyExact(interval.count.toLong(), occurrenceIndex.toLong())
        return when (interval.unit) {
            IntervalUnit.DAY -> anchor.plusDays(steps)
            IntervalUnit.WEEK -> anchor.plusWeeks(steps)
            IntervalUnit.MONTH -> anchor.plusMonths(steps)
            IntervalUnit.YEAR -> anchor.plusYears(steps)
        }
    }

    fun nextOccurrenceOnOrAfter(anchor: LocalDate, interval: BillingInterval, date: LocalDate): LocalDate {
        require(!date.isBefore(anchor)) { "Date is before anchor" }
        var index = 0
        var candidate = anchor
        while (candidate.isBefore(date)) {
            index++
            candidate = occurrenceDate(anchor, interval, index)
        }
        return candidate
    }

    fun occurrencesBetween(
        anchor: LocalDate,
        interval: BillingInterval,
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
    ): List<LocalDate> {
        if (toInclusive.isBefore(anchor) || toInclusive.isBefore(fromInclusive)) return emptyList()
        val result = mutableListOf<LocalDate>()
        var index = 0
        var candidate = anchor
        while (!candidate.isAfter(toInclusive)) {
            if (!candidate.isBefore(fromInclusive)) result.add(candidate)
            index++
            candidate = occurrenceDate(anchor, interval, index)
        }
        return result
    }
}
