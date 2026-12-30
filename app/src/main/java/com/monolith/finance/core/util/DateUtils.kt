package com.monolith.finance.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateUtils {
    private val fullDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
    private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
    private val weekdayDate = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val monthShort = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)

    fun today(): LocalDate = LocalDate.now()
    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()
    fun toLocalDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)
    fun toEpochDay(date: LocalDate): Long = date.toEpochDay()

    fun formatDate(epochDay: Long): String = toLocalDate(epochDay).format(fullDate)
    fun formatDate(date: LocalDate): String = date.format(fullDate)
    fun formatShortDate(epochDay: Long): String = toLocalDate(epochDay).format(shortDate)
    fun formatWeekdayDate(date: LocalDate): String = date.format(weekdayDate)
    fun formatMonthYear(yearMonth: YearMonth): String = yearMonth.atDay(1).format(monthYear)
    fun formatMonthName(month: Int): String = LocalDate.of(2026, month, 1).format(monthShort)
    fun formatTimestamp(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fullDate)

    fun monthRange(yearMonth: YearMonth): LongRange {
        val start = yearMonth.atDay(1).toEpochDay()
        val end = yearMonth.atEndOfMonth().toEpochDay()
        return start..end
    }

    fun yearMonthOf(epochDay: Long): YearMonth = YearMonth.from(toLocalDate(epochDay))
    fun currentYearMonth(): YearMonth = YearMonth.now()

    fun monthStartEpochDay(yearMonth: YearMonth): Long = yearMonth.atDay(1).toEpochDay()
    fun monthEndEpochDay(yearMonth: YearMonth): Long = yearMonth.atEndOfMonth().toEpochDay()

    fun weekdayShort(epochDay: Long): String =
        toLocalDate(epochDay).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH)

    fun isMonday(date: LocalDate): Boolean = date.dayOfWeek == DayOfWeek.MONDAY
}
