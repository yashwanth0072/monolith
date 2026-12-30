package com.monolith.finance.feature.accounts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.AccountSummary
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.InstrumentRepository
import com.monolith.finance.domain.repository.TransactionRepository
import com.monolith.finance.domain.usecase.AccountCashFlow
import com.monolith.finance.domain.usecase.ReportingCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class AccountDetailUiState(
    val loading: Boolean = true,
    val summary: AccountSummary? = null,
    val instruments: List<PaymentInstrument> = emptyList(),
    val entries: List<LedgerEntryDetail> = emptyList(),
    val thisMonth: AccountCashFlow = AccountCashFlow(Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO),
    val lastMonth: AccountCashFlow = AccountCashFlow(Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO),
    val thisYear: AccountCashFlow = AccountCashFlow(Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO),
    val allTime: AccountCashFlow = AccountCashFlow(Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO),
    val activeAccounts: List<com.monolith.finance.domain.model.Account> = emptyList(),
    val period: String = "This month",
)

@HiltViewModel
class AccountDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val accountRepository: AccountRepository,
    private val instrumentRepository: InstrumentRepository,
    private val transactionRepository: TransactionRepository,
) : MonolithViewModel() {
    private val accountId: Long = savedStateHandle.get<Long>("accountId") ?: 0L

    val uiState = combine(
        accountRepository.observeSummary(accountId),
        instrumentRepository.observeByAccount(accountId),
        transactionRepository.observeByAccountDetailed(accountId),
        accountRepository.observeActive(),
    ) { summary, instruments, entries, activeAccounts ->
        val domainEntries = entries.map { it.entry }
        val today = LocalDate.now()
        val thisMonthRange = DateUtils.monthRange(YearMonth.from(today))
        val lastMonthRange = DateUtils.monthRange(YearMonth.from(today).minusMonths(1))
        val yearStart = LocalDate.of(today.year, 1, 1).toEpochDay()
        val yearEnd = LocalDate.of(today.year, 12, 31).toEpochDay()
        AccountDetailUiState(
            loading = false,
            summary = summary,
            instruments = instruments,
            entries = entries,
            thisMonth = ReportingCalculator.accountCashFlow(domainEntries, accountId, thisMonthRange.first, thisMonthRange.last),
            lastMonth = ReportingCalculator.accountCashFlow(domainEntries, accountId, lastMonthRange.first, lastMonthRange.last),
            thisYear = ReportingCalculator.accountCashFlow(domainEntries, accountId, yearStart, yearEnd),
            allTime = ReportingCalculator.accountCashFlow(domainEntries, accountId, Long.MIN_VALUE, Long.MAX_VALUE),
            activeAccounts = activeAccounts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountDetailUiState())

    private fun parsePositive(text: String, field: String): Money {
        val value = MoneyFormatter.parseInput(text) ?: throw DomainException("Enter a valid $field amount")
        if (!value.isPositive) throw DomainException("$field must be greater than zero")
        return value
    }

    fun updateDetails(name: String, institution: String, type: AccountType, last4: String?, creditLimitText: String?, dueDateEpochDay: Long?) {
        launchAction {
            val existing = accountRepository.getById(accountId) ?: throw DomainException("Account not found")
            val limit = if (type == AccountType.CREDIT_CARD && !creditLimitText.isNullOrBlank()) {
                val parsed = MoneyFormatter.parseInput(creditLimitText) ?: throw DomainException("Enter a valid credit limit")
                if (parsed.isNegative) throw DomainException("Credit limit cannot be negative")
                parsed
            } else if (type == AccountType.CREDIT_CARD) {
                existing.creditLimit
            } else {
                null
            }
            accountRepository.update(
                existing.copy(
                    name = name,
                    institution = institution,
                    type = type,
                    last4 = last4,
                    creditLimit = limit,
                    dueDateEpochDay = if (type == AccountType.CREDIT_CARD) dueDateEpochDay else null,
                ),
            )
        }
    }

    fun adjustBalance(inputText: String, note: String, isCreditCard: Boolean) {
        launchAction {
            val parsed = MoneyFormatter.parseInput(inputText) ?: throw DomainException("Enter a valid balance")
            val target = if (isCreditCard) {
                if (parsed.isNegative) throw DomainException("Outstanding amount cannot be negative")
                Money(-parsed.paise)
            } else {
                parsed
            }
            accountRepository.adjustBalance(accountId, target, DateUtils.todayEpochDay(), note)
        }
    }

    fun transferTo(toAccountId: Long?, amountText: String, note: String, dateEpochDay: Long) {
        launchAction {
            val to = toAccountId ?: throw DomainException("Choose a destination account")
            val amount = parsePositive(amountText, "transfer")
            transactionRepository.recordTransfer(accountId, to, amount, dateEpochDay, note.takeIf { it.isNotBlank() })
        }
    }

    fun linkInstrument(label: String, type: InstrumentType, last4: String?, network: String?) {
        launchAction { instrumentRepository.create(label, type, accountId, last4, network, null) }
    }

    fun deleteInstrument(id: Long) {
        launchAction { instrumentRepository.delete(id) }
    }

    fun archiveAccount() {
        launchAction { accountRepository.archive(accountId) }
    }

    fun unarchiveAccount() {
        launchAction { accountRepository.unarchive(accountId) }
    }

    fun deleteAccount() {
        launchAction { accountRepository.delete(accountId) }
    }
}
