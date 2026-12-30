package com.monolith.finance.feature.home

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.AccountSummary
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.model.OccurrenceStatus
import com.monolith.finance.domain.model.SubscriptionSummary
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.GoalRepository
import com.monolith.finance.domain.repository.SettingsRepository
import com.monolith.finance.domain.repository.SubscriptionRepository
import com.monolith.finance.domain.repository.TransactionRepository
import com.monolith.finance.domain.usecase.ReportingCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject

data class UpcomingPaymentUi(
    val occurrenceId: Long,
    val subscriptionId: Long,
    val name: String,
    val amount: Money,
    val dueEpochDay: Long,
    val accountName: String?,
)

data class HomeUiState(
    val loading: Boolean = true,
    val accounts: List<AccountSummary> = emptyList(),
    val totalBalance: Money = Money.ZERO,
    val monthLabel: String = "",
    val income: Money = Money.ZERO,
    val expenditure: Money = Money.ZERO,
    val net: Money = Money.ZERO,
    val goals: List<GoalSummary> = emptyList(),
    val recentEntries: List<LedgerEntryDetail> = emptyList(),
    val upcoming: List<UpcomingPaymentUi> = emptyList(),
    val hideBalances: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val goalRepository: GoalRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val settingsRepository: SettingsRepository,
) : MonolithViewModel() {
    init {
        viewModelScope.launch {
            try {
                subscriptionRepository.ensureOccurrences()
            } catch (_: Exception) {
                // Background worker will retry; Home remains usable on cached data.
            }
        }
    }

    private data class CoreData(
        val accounts: List<AccountSummary>,
        val entries: List<com.monolith.finance.domain.model.LedgerEntry>,
        val detailed: List<LedgerEntryDetail>,
    )

    private data class LifestyleData(
        val goals: List<GoalSummary>,
        val subscriptions: List<SubscriptionSummary>,
        val occurrences: List<com.monolith.finance.domain.model.SubscriptionOccurrence>,
    )

    val uiState = combine(
        combine(
            accountRepository.observeSummaries(),
            transactionRepository.observeAllEntries(),
            transactionRepository.observeAllDetailed(),
        ) { accounts, entries, detailed -> CoreData(accounts, entries, detailed) },
        combine(
            goalRepository.observeSummaries(),
            subscriptionRepository.observeSummaries(),
            subscriptionRepository.observeAllOccurrences(),
        ) { goals, subs, occurrences -> LifestyleData(goals, subs, occurrences) },
        settingsRepository.settings,
    ) { core, lifestyle, settings ->
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val range = DateUtils.monthRange(month)
        val income = ReportingCalculator.incomeTotal(core.entries, range.first, range.last)
        val expenditure = ReportingCalculator.netSpending(core.entries, range.first, range.last)
        val activeAccounts = core.accounts.filter { it.account.archivedAt == null }
        val totalBalance = Money(activeAccounts.sumOf { it.balance.paise })
        val activeGoals = lifestyle.goals.filter { it.goal.archivedAt == null }.take(4)
        val recent = core.detailed.filter {
            it.entry.kind != com.monolith.finance.domain.model.EntryKind.TRANSFER_IN &&
                it.entry.kind != com.monolith.finance.domain.model.EntryKind.TRANSFER_OUT &&
                !it.entry.kind.isLoan
        }.take(5)
        val subsById = lifestyle.subscriptions.associateBy { it.subscription.id }
        val upcoming = lifestyle.occurrences.asSequence()
            .filter { it.status == OccurrenceStatus.PENDING }
            .filter { it.dueDateEpochDay in today.toEpochDay()..today.plusDays(7).toEpochDay() }
            .mapNotNull { occurrence ->
                val sub = subsById[occurrence.subscriptionId] ?: return@mapNotNull null
                if (sub.subscription.archivedAt != null || sub.subscription.status != com.monolith.finance.domain.model.SubscriptionStatus.ACTIVE) {
                    return@mapNotNull null
                }
                UpcomingPaymentUi(
                    occurrenceId = occurrence.id,
                    subscriptionId = sub.subscription.id,
                    name = sub.subscription.name,
                    amount = occurrence.amount,
                    dueEpochDay = occurrence.dueDateEpochDay,
                    accountName = sub.accountName,
                )
            }
            .sortedBy { it.dueEpochDay }
            .toList()
        HomeUiState(
            loading = false,
            accounts = activeAccounts,
            totalBalance = totalBalance,
            monthLabel = DateUtils.formatMonthName(month.monthValue),
            income = income,
            expenditure = expenditure,
            net = income - expenditure,
            goals = activeGoals,
            recentEntries = recent,
            upcoming = upcoming,
            hideBalances = settings.hideBalances,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun setHideBalances(hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setHideBalances(hidden) }
    }

    companion object {
        fun greeting(hour: Int = LocalTime.now().hour): String = when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }
}
