package com.monolith.finance.domain.model

import com.monolith.finance.core.money.Money

data class MonthReportCard(
    val year: Int,
    val month: Int,
    val transactionCount: Int,
    val spent: Money,
    val income: Money,
    val net: Money,
)

data class DailySpend(
    val dateEpochDay: Long,
    val spent: Money,
)

data class MonthlyReportUi(
    val year: Int = 0,
    val month: Int = 0,
    val transactionCount: Int = 0,
    val income: Money = Money.ZERO,
    val expenditure: Money = Money.ZERO,
    val netSavings: Money = Money.ZERO,
    val previousIncome: Money = Money.ZERO,
    val previousExpenditure: Money = Money.ZERO,
    val previousNetSavings: Money = Money.ZERO,
    val spendingByCategory: List<com.monolith.finance.domain.usecase.CategorySpending> = emptyList(),
    val dailySpending: List<DailySpend> = emptyList(),
    val peakDayEpochDay: Long? = null,
    val peakAmount: Money = Money.ZERO,
    val peakTransactionCount: Int = 0,
    val averageDailySpend: Money = Money.ZERO,
    val biggestTransactions: List<LedgerEntry> = emptyList(),
    val monthEntries: List<LedgerEntry> = emptyList(),
    val categoryNames: Map<Long, String> = emptyMap(),
    val isCurrentMonth: Boolean = false,
)
