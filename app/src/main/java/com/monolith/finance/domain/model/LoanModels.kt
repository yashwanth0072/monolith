package com.monolith.finance.domain.model

import com.monolith.finance.core.money.Money

data class Loan(
    val id: Long = 0L,
    val personName: String,
    val direction: LoanDirection,
    val principal: Money,
    val interestRateBps: Int?,
    val startDateEpochDay: Long,
    val dueDateEpochDay: Long?,
    val status: LoanStatus,
    val notes: String?,
    val archivedAt: Long?,
    val createdAt: Long,
)

data class LoanSummary(
    val loan: Loan,
    val disbursed: Money,
    val repaidPrincipal: Money,
    val repaidInterest: Money,
    val outstanding: Money,
) {
    val repaidTotal: Money get() = repaidPrincipal + repaidInterest
    val percent: Int
        get() = com.monolith.finance.core.money.PercentMath.percentCapped(repaidPrincipal.paise, disbursed.paise, 100)
    val isOverdue: Boolean get() = loan.status != LoanStatus.CLOSED && loan.dueDateEpochDay != null && loan.dueDateEpochDay < todayEpochDayApprox && outstanding.isPositive
    private val todayEpochDayApprox: Long get() = java.time.LocalDate.now().toEpochDay()
}
