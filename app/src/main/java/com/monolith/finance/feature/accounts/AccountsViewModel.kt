package com.monolith.finance.feature.accounts

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.AccountSummary
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.InstrumentRepository
import com.monolith.finance.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TransferUi(
    val groupId: String,
    val fromName: String,
    val toName: String,
    val amount: Money,
    val dateEpochDay: Long,
    val note: String?,
)

data class AccountsUiState(
    val loading: Boolean = true,
    val summaries: List<AccountSummary> = emptyList(),
    val activeSummaries: List<AccountSummary> = emptyList(),
    val archivedSummaries: List<AccountSummary> = emptyList(),
    val instrumentsByAccount: Map<Long, List<PaymentInstrument>> = emptyMap(),
    val allInstruments: List<PaymentInstrument> = emptyList(),
    val netPosition: Money = Money.ZERO,
    val totalAssets: Money = Money.ZERO,
    val totalLiabilities: Money = Money.ZERO,
    val recentTransfers: List<TransferUi> = emptyList(),
    val accounts: List<Account> = emptyList(),
)

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val instrumentRepository: InstrumentRepository,
    private val transactionRepository: TransactionRepository,
) : MonolithViewModel() {
    val uiState = combine(
        accountRepository.observeSummaries(),
        instrumentRepository.observeAll(),
        transactionRepository.observeAllEntries(),
    ) { summaries, instruments, entries ->
        val active = summaries.filter { it.account.archivedAt == null }
        val archived = summaries.filter { it.account.archivedAt != null }
        val accountMap = summaries.associate { it.account.id to it.account }
        val groupedInstruments = instruments.groupBy { it.linkedAccountId }
        val transfers = entries.filter { it.kind.isTransfer && it.groupId != null }
            .groupBy { it.groupId!! }
            .mapNotNull { (groupId, legs) ->
                val out = legs.firstOrNull { it.kind == com.monolith.finance.domain.model.EntryKind.TRANSFER_OUT } ?: return@mapNotNull null
                val incoming = legs.firstOrNull { it.kind == com.monolith.finance.domain.model.EntryKind.TRANSFER_IN } ?: return@mapNotNull null
                TransferUi(
                    groupId = groupId,
                    fromName = accountMap[out.accountId]?.name ?: "Account",
                    toName = accountMap[incoming.accountId]?.name ?: "Account",
                    amount = Money(-out.amount.paise),
                    dateEpochDay = out.dateEpochDay,
                    note = out.note,
                )
            }
            .sortedByDescending { it.dateEpochDay }
            .take(5)
        val net = Money(active.sumOf { it.balance.paise })
        val assets = Money(active.filter { it.balance.isPositive }.sumOf { it.balance.paise })
        val liabilities = Money(active.filter { it.balance.isNegative }.sumOf { -it.balance.paise })
        AccountsUiState(
            loading = false,
            summaries = summaries,
            activeSummaries = active,
            archivedSummaries = archived,
            instrumentsByAccount = groupedInstruments,
            allInstruments = instruments,
            netPosition = net,
            totalAssets = assets,
            totalLiabilities = liabilities,
            recentTransfers = transfers,
            accounts = summaries.map { it.account },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountsUiState())

    private fun parsePositive(text: String, field: String): Money {
        val value = MoneyFormatter.parseInput(text)
            ?: throw DomainException("Enter a valid $field amount")
        if (!value.isPositive) throw DomainException("$field must be greater than zero")
        return value
    }

    fun createAccount(
        name: String,
        institution: String,
        type: AccountType,
        openingText: String,
        last4: String?,
        creditLimitText: String?,
        dueDateEpochDay: Long?,
    ) {
        launchAction {
            val opening = if (openingText.isBlank()) Money.ZERO else {
                MoneyFormatter.parseInput(openingText) ?: throw DomainException("Enter a valid opening balance")
            }
            val limit = if (type == AccountType.CREDIT_CARD && !creditLimitText.isNullOrBlank()) {
                val parsed = MoneyFormatter.parseInput(creditLimitText) ?: throw DomainException("Enter a valid credit limit")
                if (parsed.isNegative) throw DomainException("Credit limit cannot be negative")
                parsed
            } else {
                null
            }
            accountRepository.create(
                name = name,
                institution = institution,
                type = type,
                openingBalance = opening,
                last4 = last4,
                creditLimit = limit,
                dueDateEpochDay = if (type == AccountType.CREDIT_CARD) dueDateEpochDay else null,
            )
        }
    }

    fun transfer(fromId: Long?, toId: Long?, amountText: String, note: String, dateEpochDay: Long) {
        launchAction {
            if (fromId == null || toId == null) throw DomainException("Choose both accounts")
            if (fromId == toId) throw DomainException("Choose two different accounts")
            val amount = parsePositive(amountText, "transfer")
            transactionRepository.recordTransfer(fromId, toId, amount, dateEpochDay, note.takeIf { it.isNotBlank() })
        }
    }

    fun linkInstrument(accountId: Long?, label: String, type: InstrumentType, last4: String?, network: String?) {
        launchAction {
            val id = accountId ?: throw DomainException("Choose the linked account")
            instrumentRepository.create(label, type, id, last4, network, null)
        }
    }

    fun archiveAccount(accountId: Long) {
        launchAction { accountRepository.archive(accountId) }
    }

    fun unarchiveAccount(accountId: Long) {
        launchAction { accountRepository.unarchive(accountId) }
    }

    fun deleteAccount(accountId: Long) {
        launchAction { accountRepository.delete(accountId) }
    }

    fun adjustBalance(accountId: Long, inputText: String, note: String, isCreditCard: Boolean) {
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
}
