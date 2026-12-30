package com.monolith.finance.feature.transactions

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.repository.TransactionRepository
import com.monolith.finance.domain.usecase.ReportingCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class HistoryTypeFilter(val label: String) {
    ALL("All"),
    INCOME("Income"),
    EXPENSE("Expense"),
    TRANSFER("Transfer"),
    REFUND("Refund"),
    LOAN("Loans"),
    ADJUSTMENT("Adjustment"),
}

enum class DateRangePreset(val label: String) {
    ALL("All dates"),
    TODAY("Today"),
    THIS_WEEK("This week"),
    THIS_MONTH("This month"),
    PREVIOUS_MONTH("Previous month"),
    THIS_YEAR("This year"),
    CUSTOM("Custom range"),
}

enum class TransactionSort(val label: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    HIGHEST("Highest amount"),
    LOWEST("Lowest amount"),
    ALPHABETICAL("Alphabetical"),
}

data class HistoryFilter(
    val query: String = "",
    val type: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val datePreset: DateRangePreset = DateRangePreset.ALL,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val sort: TransactionSort = TransactionSort.NEWEST,
    val customFromEpochDay: Long? = null,
    val customToEpochDay: Long? = null,
)

data class TransactionHistoryUiState(
    val loading: Boolean = true,
    val entries: List<LedgerEntryDetail> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val filter: HistoryFilter = HistoryFilter(),
    val totalIncome: Money = Money.ZERO,
    val totalExpenditure: Money = Money.ZERO,
    val net: Money = Money.ZERO,
)

@HiltViewModel
class TransactionHistoryViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
) : MonolithViewModel() {
    private val filterState = MutableStateFlow(HistoryFilter())

    val uiState = combine(
        transactionRepository.observeAllDetailed(),
        accountRepository.observeAll(),
        categoryRepository.observeAll(),
        filterState,
    ) { detailed, accounts, categories, filter ->
        val allEntries = detailed.map { it.entry }
        val (from, to) = rangeFor(filter)
        val income = ReportingCalculator.incomeTotal(allEntries, from, to)
        val spending = ReportingCalculator.netSpending(allEntries, from, to)
        val filtered = detailed.asSequence()
            .filter { matches(it, filter, from, to) }
            .sortedWith(comparatorFor(filter.sort))
            .toList()
        TransactionHistoryUiState(
            loading = false,
            entries = filtered,
            accounts = accounts,
            categories = categories,
            filter = filter,
            totalIncome = income,
            totalExpenditure = spending,
            net = income - spending,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionHistoryUiState())

    fun setQuery(query: String) {
        filterState.value = filterState.value.copy(query = query)
    }

    fun applyFilter(
        type: HistoryTypeFilter,
        datePreset: DateRangePreset,
        accountId: Long?,
        categoryId: Long?,
        sort: TransactionSort,
        customFromEpochDay: Long?,
        customToEpochDay: Long?,
    ) {
        filterState.value = filterState.value.copy(
            type = type,
            datePreset = datePreset,
            accountId = accountId,
            categoryId = categoryId,
            sort = sort,
            customFromEpochDay = if (datePreset == DateRangePreset.CUSTOM) customFromEpochDay else null,
            customToEpochDay = if (datePreset == DateRangePreset.CUSTOM) customToEpochDay else null,
        )
    }

    fun setDatePreset(preset: DateRangePreset) {
        filterState.value = filterState.value.copy(
            datePreset = preset,
            customFromEpochDay = null,
            customToEpochDay = null,
        )
    }

    fun clearFilters() {
        filterState.value = HistoryFilter()
    }

    private fun rangeFor(filter: HistoryFilter): Pair<Long, Long> {
        val today = LocalDate.now()
        return when (filter.datePreset) {
            DateRangePreset.ALL -> Long.MIN_VALUE to Long.MAX_VALUE
            DateRangePreset.TODAY -> today.toEpochDay() to today.toEpochDay()
            DateRangePreset.THIS_WEEK -> {
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                monday.toEpochDay() to monday.plusDays(6).toEpochDay()
            }
            DateRangePreset.THIS_MONTH -> {
                val ym = YearMonth.from(today)
                DateUtils.monthRange(ym).let { it.first to it.last }
            }
            DateRangePreset.PREVIOUS_MONTH -> {
                val ym = YearMonth.from(today).minusMonths(1)
                DateUtils.monthRange(ym).let { it.first to it.last }
            }
            DateRangePreset.THIS_YEAR -> {
                val year = today.year
                LocalDate.of(year, 1, 1).toEpochDay() to LocalDate.of(year, 12, 31).toEpochDay()
            }
            DateRangePreset.CUSTOM -> (filter.customFromEpochDay ?: Long.MIN_VALUE) to (filter.customToEpochDay ?: Long.MAX_VALUE)
        }
    }

    private fun matches(detail: LedgerEntryDetail, filter: HistoryFilter, from: Long, to: Long): Boolean {
        val entry = detail.entry
        if (entry.dateEpochDay !in from..to) return false
        val typeOk = when (filter.type) {
            HistoryTypeFilter.ALL -> true
            HistoryTypeFilter.INCOME -> entry.kind == EntryKind.INCOME
            HistoryTypeFilter.EXPENSE -> entry.kind == EntryKind.EXPENSE
            HistoryTypeFilter.TRANSFER -> entry.kind.isTransfer
            HistoryTypeFilter.REFUND -> entry.kind == EntryKind.REFUND
            HistoryTypeFilter.LOAN -> entry.kind.isLoan
            HistoryTypeFilter.ADJUSTMENT -> entry.kind == EntryKind.ADJUSTMENT
        }
        if (!typeOk) return false
        if (filter.accountId != null && entry.accountId != filter.accountId) return false
        if (filter.categoryId != null && entry.categoryId != filter.categoryId) return false
        if (filter.query.isNotBlank()) {
            val q = filter.query.trim().lowercase()
            val haystack = listOfNotNull(
                entry.description,
                entry.note,
                entry.kind.label,
                detail.categoryName,
                detail.accountName,
                detail.accountInstitution,
                detail.instrumentName,
            ).joinToString(" ").lowercase()
            if (!haystack.contains(q)) return false
        }
        return true
    }

    private fun comparatorFor(sort: TransactionSort): Comparator<LedgerEntryDetail> = when (sort) {
        TransactionSort.NEWEST -> compareByDescending<LedgerEntryDetail> { it.entry.dateEpochDay }
            .thenByDescending { it.entry.createdAt }
            .thenByDescending { it.entry.id }
        TransactionSort.OLDEST -> compareBy<LedgerEntryDetail> { it.entry.dateEpochDay }
            .thenBy { it.entry.createdAt }
            .thenBy { it.entry.id }
        TransactionSort.HIGHEST -> compareByDescending { kotlin.math.abs(it.entry.amount.paise) }
        TransactionSort.LOWEST -> compareBy { kotlin.math.abs(it.entry.amount.paise) }
        TransactionSort.ALPHABETICAL -> compareBy {
            it.entry.description?.takeIf { d -> d.isNotBlank() } ?: it.categoryName ?: it.entry.kind.label
        }
    }
}
