package com.monolith.finance.domain.usecase

import com.monolith.finance.core.money.Money
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.Goal
import com.monolith.finance.domain.model.GoalStatus
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.model.LedgerEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportingCalculatorTest {
    private fun entry(
        id: Long,
        kind: EntryKind,
        amountPaise: Long,
        date: Long,
        categoryId: Long? = null,
        refundOf: Long? = null,
    ) = LedgerEntry(
        id = id,
        accountId = 1L,
        kind = kind,
        amount = Money(amountPaise),
        dateEpochDay = date,
        createdAt = 0L,
        categoryId = categoryId,
        groupId = null,
        loanId = null,
        refundOfEntryId = refundOf,
        instrumentId = null,
        importId = null,
        description = "test",
        note = null,
    )

    @Test
    fun partialAndFullRefundsReduceNetSpending() {
        val dec20 = 17800L
        val expense = entry(1, EntryKind.EXPENSE, -100_000, dec20, categoryId = 10)
        val partial = entry(2, EntryKind.REFUND, 30_000, dec20 + 5, refundOf = 1)
        val entries = listOf(expense, partial)
        assertEquals(Money(70_000), ReportingCalculator.netSpending(entries, dec20, dec20))
        val full = entry(3, EntryKind.REFUND, 70_000, dec20 + 6, refundOf = 1)
        assertEquals(Money(0), ReportingCalculator.netSpending(entries + full, dec20, dec20))
    }

    @Test
    fun multiplePartialRefundsCannotMakeNetNegative() {
        val expense = entry(1, EntryKind.EXPENSE, -50_000, 100, categoryId = 2)
        val refunds = listOf(
            entry(2, EntryKind.REFUND, 20_000, 100, refundOf = 1),
            entry(3, EntryKind.REFUND, 20_000, 101, refundOf = 1),
        )
        assertEquals(Money(10_000), ReportingCalculator.netSpending(listOf(expense) + refunds, 100, 100))
    }

    @Test
    fun refundInLaterPeriodUsesOriginalExpensePeriodForAttribution() {
        val dec = 100L
        val jan = 131L
        val entries = listOf(
            entry(1, EntryKind.EXPENSE, -100_000, dec, categoryId = 1),
            entry(2, EntryKind.REFUND, 40_000, jan, refundOf = 1),
            entry(3, EntryKind.INCOME, 200_000, jan, categoryId = 2),
        )
        assertEquals(Money(60_000), ReportingCalculator.netSpending(entries, dec, dec))
        assertEquals(Money(0), ReportingCalculator.netSpending(entries, jan, jan))
        val decFlow = ReportingCalculator.cashFlow(entries, dec, dec)
        assertEquals(Money(100_000), decFlow.expenditure)
        assertEquals(Money(0), decFlow.refunds)
        assertEquals(Money(-100_000), decFlow.net)
        val janFlow = ReportingCalculator.cashFlow(entries, jan, jan)
        assertEquals(Money(40_000), janFlow.refunds)
        assertEquals(Money(200_000), janFlow.income)
        assertEquals(Money(240_000), janFlow.net)
    }

    @Test
    fun transfersAndLoansAreExcludedFromOrdinaryReports() {
        val entries = listOf(
            entry(1, EntryKind.EXPENSE, -20_000, 50, categoryId = 1),
            entry(2, EntryKind.TRANSFER_OUT, -100_000, 50),
            entry(3, EntryKind.TRANSFER_IN, 100_000, 50),
            entry(4, EntryKind.LOAN_DISBURSEMENT, 500_000, 50),
            entry(5, EntryKind.LOAN_REPAYMENT_PRINCIPAL, -50_000, 50),
            entry(6, EntryKind.LOAN_REPAYMENT_INTEREST, -5_000, 50),
            entry(7, EntryKind.ADJUSTMENT, 10_000, 50),
        )
        assertEquals(Money(20_000), ReportingCalculator.netSpending(entries, 50, 50))
        val flow = ReportingCalculator.cashFlow(entries, 50, 50)
        assertEquals(Money(0), flow.income)
        assertEquals(Money(20_000), flow.expenditure)
        assertEquals(Money(-20_000), flow.net)
        assertEquals(1, ReportingCalculator.transactionCount(entries, 50, 50))
    }

    @Test
    fun spendingGoalProgressMatchesNetSpending() {
        val goal = Goal(
            id = 1,
            type = GoalType.SPENDING,
            name = "Dining cap",
            target = Money(50_000),
            startDateEpochDay = 100,
            endDateEpochDay = 130,
            categoryId = 5,
            linkedAccountId = null,
            status = GoalStatus.ACTIVE,
            description = null,
            createdAt = 0,
            archivedAt = null,
        )
        val entries = listOf(
            entry(1, EntryKind.EXPENSE, -30_000, 105, categoryId = 5),
            entry(2, EntryKind.EXPENSE, -10_000, 106, categoryId = 6),
            entry(3, EntryKind.REFUND, 5_000, 140, refundOf = 1),
        )
        assertEquals(Money(25_000), ReportingCalculator.netSpendingForGoal(goal, entries))
        val breakdown = ReportingCalculator.spendingByCategory(entries, 100, 130) { id -> "Cat-$id" }
        assertEquals(2, breakdown.size)
        assertEquals(Money(25_000), breakdown.first { it.categoryId == 5L }.spent)
        assertEquals(Money(10_000), breakdown.first { it.categoryId == 6L }.spent)
    }
}
