package com.monolith.finance.domain.usecase

import com.monolith.finance.core.money.Money
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.Goal
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.model.LedgerEntry

data class CashFlowSummary(
    val income: Money,
    val refunds: Money,
    val expenditure: Money,
    val net: Money,
    val netSpending: Money,
)

data class AccountCashFlow(
    val income: Money,
    val expenses: Money,
    val refunds: Money,
    val transfersIn: Money,
    val transfersOut: Money,
    val netMovement: Money,
)

data class CategorySpending(
    val categoryId: Long?,
    val categoryName: String,
    val spent: Money,
)

object ReportingCalculator {
    fun inRange(entry: LedgerEntry, fromEpochDay: Long, toEpochDay: Long): Boolean =
        entry.dateEpochDay in fromEpochDay..toEpochDay

    /**
     * Positive net spending for an expense cohort:
     * SUM(-EXPENSE amounts) - SUM(REFUND amounts attributed to those expenses).
     * Refunds are attributed to the original expense's category and date period,
     * regardless of the date the refund hit the account.
     */
    fun netSpending(
        entries: List<LedgerEntry>,
        fromEpochDay: Long,
        toEpochDay: Long,
        categoryId: Long? = null,
        accountId: Long? = null,
    ): Money {
        val expenses = entries.filter { entry ->
            entry.kind == EntryKind.EXPENSE &&
                inRange(entry, fromEpochDay, toEpochDay) &&
                (categoryId == null || entry.categoryId == categoryId) &&
                (accountId == null || entry.accountId == accountId)
        }
        val expenseIds = expenses.map { it.id }.toHashSet()
        val gross = expenses.sumOf { -it.amount.paise }
        val refunds = entries.filter { it.kind == EntryKind.REFUND && it.refundOfEntryId in expenseIds }
            .sumOf { it.amount.paise }
        return Money((gross - refunds).coerceAtLeast(0L))
    }

    fun netSpendingForGoal(goal: Goal, entries: List<LedgerEntry>): Money {
        if (goal.type != GoalType.SPENDING) return Money.ZERO
        return netSpending(
            entries = entries,
            fromEpochDay = goal.startDateEpochDay,
            toEpochDay = goal.endDateEpochDay ?: Long.MAX_VALUE,
            categoryId = goal.categoryId,
        )
    }

    fun incomeTotal(
        entries: List<LedgerEntry>,
        fromEpochDay: Long,
        toEpochDay: Long,
        accountId: Long? = null,
    ): Money {
        val total = entries.filter {
            it.kind == EntryKind.INCOME && inRange(it, fromEpochDay, toEpochDay) &&
                (accountId == null || it.accountId == accountId)
        }.sumOf { it.amount.paise }
        return Money(total)
    }

    fun transactionCount(entries: List<LedgerEntry>, fromEpochDay: Long, toEpochDay: Long): Int =
        entries.count {
            inRange(it, fromEpochDay, toEpochDay) &&
                (it.kind == EntryKind.INCOME || it.kind == EntryKind.EXPENSE || it.kind == EntryKind.REFUND)
        }

    fun cashFlow(
        entries: List<LedgerEntry>,
        fromEpochDay: Long,
        toEpochDay: Long,
        accountId: Long? = null,
    ): CashFlowSummary {
        val scoped = entries.filter { accountId == null || it.accountId == accountId }
        val income = incomeTotal(scoped, fromEpochDay, toEpochDay)
        val refunds = Money(
            scoped.filter { it.kind == EntryKind.REFUND && inRange(it, fromEpochDay, toEpochDay) }
                .sumOf { it.amount.paise },
        )
        val expenditure = Money(
            scoped.filter { it.kind == EntryKind.EXPENSE && inRange(it, fromEpochDay, toEpochDay) }
                .sumOf { -it.amount.paise },
        )
        val net = income + refunds - expenditure
        val netSpending = netSpending(scoped, fromEpochDay, toEpochDay, accountId = accountId)
        return CashFlowSummary(income, refunds, expenditure, net, netSpending)
    }

    fun accountCashFlow(
        entries: List<LedgerEntry>,
        accountId: Long,
        fromEpochDay: Long,
        toEpochDay: Long,
    ): AccountCashFlow {
        val scoped = entries.filter { it.accountId == accountId && inRange(it, fromEpochDay, toEpochDay) }
        var income = 0L
        var expenses = 0L
        var refunds = 0L
        var transfersIn = 0L
        var transfersOut = 0L
        var netMovement = 0L
        scoped.forEach { entry ->
            netMovement += entry.amount.paise
            when (entry.kind) {
                EntryKind.INCOME -> income += entry.amount.paise
                EntryKind.EXPENSE -> expenses += -entry.amount.paise
                EntryKind.REFUND -> refunds += entry.amount.paise
                EntryKind.TRANSFER_IN -> transfersIn += entry.amount.paise
                EntryKind.TRANSFER_OUT -> transfersOut += -entry.amount.paise
                else -> Unit
            }
        }
        return AccountCashFlow(
            income = Money(income),
            expenses = Money(expenses),
            refunds = Money(refunds),
            transfersIn = Money(transfersIn),
            transfersOut = Money(transfersOut),
            netMovement = Money(netMovement),
        )
    }

    fun spendingByCategory(
        entries: List<LedgerEntry>,
        fromEpochDay: Long,
        toEpochDay: Long,
        categoryName: (Long?) -> String,
    ): List<CategorySpending> {
        val expenses = entries.filter {
            it.kind == EntryKind.EXPENSE && inRange(it, fromEpochDay, toEpochDay)
        }
        val refundsByExpense = entries.filter { it.kind == EntryKind.REFUND && it.refundOfEntryId != null }
            .groupBy { it.refundOfEntryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount.paise } }
        val byCategory = LinkedHashMap<Long?, Long>()
        expenses.forEach { expense ->
            val net = (-expense.amount.paise - (refundsByExpense[expense.id] ?: 0L)).coerceAtLeast(0L)
            byCategory[expense.categoryId] = (byCategory[expense.categoryId] ?: 0L) + net
        }
        return byCategory.map { (id, paise) -> CategorySpending(id, categoryName(id), Money(paise)) }
            .filter { it.spent.paise > 0L }
            .sortedByDescending { it.spent.paise }
    }

    /** Net spending attributed to the original expense's date (refunds do not shift dates). */
    fun dailySpending(
        entries: List<LedgerEntry>,
        fromEpochDay: Long,
        toEpochDay: Long,
    ): Map<Long, Money> {
        val expenses = entries.filter { it.kind == EntryKind.EXPENSE && inRange(it, fromEpochDay, toEpochDay) }
        val refundsByExpense = entries.filter { it.kind == EntryKind.REFUND && it.refundOfEntryId != null }
            .groupBy { it.refundOfEntryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount.paise } }
        val result = LinkedHashMap<Long, Long>()
        expenses.forEach { expense ->
            val net = (-expense.amount.paise - (refundsByExpense[expense.id] ?: 0L)).coerceAtLeast(0L)
            result[expense.dateEpochDay] = (result[expense.dateEpochDay] ?: 0L) + net
        }
        return result.mapValues { Money(it.value) }
    }
}
