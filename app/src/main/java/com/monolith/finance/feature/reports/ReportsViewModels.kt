package com.monolith.finance.feature.reports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.DailySpend
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.MonthReportCard
import com.monolith.finance.domain.model.MonthlyReportUi
import com.monolith.finance.domain.repository.TransactionRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.usecase.ReportingCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class ReportsUiState(
    val loading: Boolean = true,
    val selectedYear: Int = LocalDate.now().year,
    val years: List<Int> = listOf(LocalDate.now().year),
    val annualTransactions: Int = 0,
    val annualReports: Int = 0,
    val annualExpenditure: Money = Money.ZERO,
    val annualIncome: Money = Money.ZERO,
    val annualNet: Money = Money.ZERO,
    val months: List<MonthReportCard> = emptyList(),
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
) : com.monolith.finance.core.common.MonolithViewModel() {
    private val selectedYear = MutableStateFlow(LocalDate.now().year)

    val uiState = combine(
        transactionRepository.observeAllEntries(),
        categoryRepository.observeAll(),
        selectedYear,
    ) { entries, _, year ->
        val entryYears = entries.map { DateUtils.yearMonthOf(it.dateEpochDay).year }
        val years = (entryYears + year + LocalDate.now().year).distinct().sortedDescending()
        val yearStart = LocalDate.of(year, 1, 1).toEpochDay()
        val yearEnd = LocalDate.of(year, 12, 31).toEpochDay()
        val monthlyByMonth = entries.groupBy { DateUtils.yearMonthOf(it.dateEpochDay) }
            .filterKeys { it.year == year }
        val months = monthlyByMonth.keys.sortedDescending().map { ym ->
            val range = DateUtils.monthRange(ym)
            val income = ReportingCalculator.incomeTotal(entries, range.first, range.last)
            val spent = ReportingCalculator.netSpending(entries, range.first, range.last)
            MonthReportCard(
                year = ym.year,
                month = ym.monthValue,
                transactionCount = ReportingCalculator.transactionCount(entries, range.first, range.last),
                spent = spent,
                income = income,
                net = income - spent,
            )
        }
        val annualIncome = ReportingCalculator.incomeTotal(entries, yearStart, yearEnd)
        val annualExpenditure = ReportingCalculator.netSpending(entries, yearStart, yearEnd)
        ReportsUiState(
            loading = false,
            selectedYear = year,
            years = years,
            annualTransactions = ReportingCalculator.transactionCount(entries, yearStart, yearEnd),
            annualReports = months.size,
            annualExpenditure = annualExpenditure,
            annualIncome = annualIncome,
            annualNet = annualIncome - annualExpenditure,
            months = months,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportsUiState())

    fun setYear(year: Int) { selectedYear.value = year }
}

@HiltViewModel
class MonthlyReportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
) : com.monolith.finance.core.common.MonolithViewModel() {
    private val year: Int = savedStateHandle.get<Int>("year") ?: LocalDate.now().year
    private val month: Int = (savedStateHandle.get<Int>("month") ?: LocalDate.now().monthValue).coerceIn(1, 12)
    private val yearMonth = YearMonth.of(year, month)

    val uiState = combine(
        transactionRepository.observeAllEntries(),
        categoryRepository.observeAll(),
    ) { entries, categories ->
        val range = DateUtils.monthRange(yearMonth)
        val prevMonth = yearMonth.minusMonths(1)
        val prevRange = DateUtils.monthRange(prevMonth)
        val monthEntries = entries.filter { it.dateEpochDay in range.first..range.last }
            .sortedByDescending { it.dateEpochDay }
        val income = ReportingCalculator.incomeTotal(entries, range.first, range.last)
        val expenditure = ReportingCalculator.netSpending(entries, range.first, range.last)
        val prevIncome = ReportingCalculator.incomeTotal(entries, prevRange.first, prevRange.last)
        val prevExpenditure = ReportingCalculator.netSpending(entries, prevRange.first, prevRange.last)
        val categoryNames = categories.associate { it.id to it.name }
        val spendingByCategory = ReportingCalculator.spendingByCategory(entries, range.first, range.last) { id ->
            id?.let { categoryNames[it] } ?: "Uncategorized"
        }
        val dailyMap = ReportingCalculator.dailySpending(entries, range.first, range.last)
        val daily = dailyMap.entries.sortedBy { it.key }.map { DailySpend(it.key, it.value) }
        val peak = daily.maxByOrNull { it.spent.paise }
        val peakCount = if (peak != null) monthEntries.count {
            it.dateEpochDay == peak.dateEpochDay && (it.kind.name == "EXPENSE" || it.kind.name == "INCOME" || it.kind.name == "REFUND")
        } else 0
        val daysInMonth = yearMonth.lengthOfMonth()
        val average = if (daysInMonth > 0) Money(expenditure.paise / daysInMonth) else Money.ZERO
        val biggest = monthEntries.filter {
            it.kind.name == "EXPENSE" || it.kind.name == "INCOME" || it.kind.name == "REFUND"
        }.sortedByDescending { kotlin.math.abs(it.amount.paise) }.take(5)
        MonthlyReportUi(
            year = year,
            month = month,
            transactionCount = ReportingCalculator.transactionCount(entries, range.first, range.last),
            income = income,
            expenditure = expenditure,
            netSavings = income - expenditure,
            previousIncome = prevIncome,
            previousExpenditure = prevExpenditure,
            previousNetSavings = prevIncome - prevExpenditure,
            spendingByCategory = spendingByCategory,
            dailySpending = daily,
            peakDayEpochDay = peak?.dateEpochDay,
            peakAmount = peak?.spent ?: Money.ZERO,
            peakTransactionCount = peakCount,
            averageDailySpend = average,
            biggestTransactions = biggest,
            monthEntries = monthEntries,
            categoryNames = categoryNames,
            isCurrentMonth = YearMonth.now() == yearMonth,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlyReportUi())
}
