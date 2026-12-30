package com.monolith.finance.feature.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.model.TransactionTypeOption
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.repository.InstrumentRepository
import com.monolith.finance.domain.repository.LoanRepository
import com.monolith.finance.domain.repository.SettingsRepository
import com.monolith.finance.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RefundableExpense(
    val entryId: Long,
    val label: String,
    val remaining: Money,
    val accountId: Long,
)

data class EditorLookup(
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val instruments: List<PaymentInstrument> = emptyList(),
    val defaultAccountId: Long? = null,
    val defaultType: TransactionTypeOption = TransactionTypeOption.EXPENSE,
    val refundableExpenses: List<RefundableExpense> = emptyList(),
    val existingDetail: LedgerEntryDetail? = null,
    val loaded: Boolean = false,
)

data class TransactionFormState(
    val type: TransactionTypeOption = TransactionTypeOption.EXPENSE,
    val amountText: String = "",
    val accountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val dateEpochDay: Long = DateUtils.todayEpochDay(),
    val description: String = "",
    val note: String = "",
    val instrumentId: Long? = null,
    val refundOriginalId: Long? = null,
    val adjustmentIncrease: Boolean = true,
    val loanPersonName: String = "",
    val loanDueDateEpochDay: Long? = null,
    val loanHasDueDate: Boolean = false,
    val editingEntryId: Long = 0L,
    val errorMessage: String? = null,
)

@HiltViewModel
class TransactionEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val instrumentRepository: InstrumentRepository,
    private val loanRepository: LoanRepository,
    private val settingsRepository: SettingsRepository,
) : MonolithViewModel() {
    private val editId: Long = savedStateHandle.get<Long>("editId") ?: -1L

    private val _form = MutableStateFlow(TransactionFormState())
    val form: StateFlow<TransactionFormState> = _form.asStateFlow()

    private val lookupFlow = combine(
        combine(
            accountRepository.observeActive(),
            categoryRepository.observeActive(),
            instrumentRepository.observeActive(),
        ) { accounts, categories, instruments -> Triple(accounts, categories, instruments) },
        combine(
            transactionRepository.observeAllDetailed(),
            settingsRepository.settings,
            if (editId > 0L) transactionRepository.observeEntryDetail(editId) else flowOf(null),
        ) { detailed, settings, existing -> Pair(detailed, Pair(settings, existing)) },
    ) { base, second ->
        val (accounts, categories, instruments) = base
        val (detailed, settingsAndExisting) = second
        val (settings, existing) = settingsAndExisting
        val allEntries = detailed.map { it.entry }
        val refundsByExpense = allEntries.filter { it.kind == EntryKind.REFUND && it.refundOfEntryId != null }
            .groupBy { it.refundOfEntryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount.paise } }
        val refundable = allEntries
            .filter { it.kind == EntryKind.EXPENSE }
            .mapNotNull { expense ->
                val magnitude = if (expense.amount.paise < 0L) -expense.amount.paise else expense.amount.paise
                val remainingPaise = magnitude - (refundsByExpense[expense.id] ?: 0L)
                if (remainingPaise <= 0L) return@mapNotNull null
                val categoryName = detailed.firstOrNull { it.entry.id == expense.id }?.categoryName
                val title = expense.description?.takeIf { it.isNotBlank() } ?: categoryName ?: "Expense"
                val remaining = Money(remainingPaise)
                RefundableExpense(
                    entryId = expense.id,
                    label = "$title · ${DateUtils.formatShortDate(expense.dateEpochDay)} · ${MoneyFormatter.format(remaining)} refundable",
                    remaining = remaining,
                    accountId = expense.accountId,
                )
            }
            .sortedByDescending { it.entryId }
        val defaultType = TransactionTypeOption.entries.firstOrNull { it.name == settings.defaultTransactionType }
            ?: TransactionTypeOption.EXPENSE
        EditorLookup(
            accounts = accounts,
            categories = categories,
            instruments = instruments,
            defaultAccountId = settings.defaultAccountId,
            defaultType = defaultType,
            refundableExpenses = refundable,
            existingDetail = existing,
            loaded = true,
        )
    }

    val lookup: StateFlow<EditorLookup> = lookupFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EditorLookup())

    private var initializedNew = false
    private var initializedEdit = false

    init {
        viewModelScope.launch {
            lookupFlow.collect { lookup ->
                val current = _form.value
                if (!lookup.loaded) return@collect
                if (editId > 0L) {
                    val existing = lookup.existingDetail
                    if (existing != null && !initializedEdit) {
                        initializedEdit = true
                        val entry = existing.entry
                        val type = when (entry.kind) {
                            EntryKind.INCOME -> TransactionTypeOption.INCOME
                            EntryKind.EXPENSE -> TransactionTypeOption.EXPENSE
                            EntryKind.ADJUSTMENT -> TransactionTypeOption.ADJUSTMENT
                            else -> TransactionTypeOption.EXPENSE
                        }
                        val amountAbs = if (entry.amount.paise < 0L) -entry.amount.paise else entry.amount.paise
                        _form.value = current.copy(
                            type = type,
                            editingEntryId = entry.id,
                            amountText = MoneyFormatter.format(Money(amountAbs), showSymbol = false, trimZeroPaise = true).replace(",", ""),
                            accountId = entry.accountId,
                            categoryId = entry.categoryId ?: lookup.categories.firstOrNull { it.kind == CategoryKind.EXPENSE }?.id,
                            dateEpochDay = entry.dateEpochDay,
                            description = entry.description.orEmpty(),
                            note = entry.note.orEmpty(),
                            instrumentId = entry.instrumentId,
                            adjustmentIncrease = entry.amount.isPositive,
                            errorMessage = if (entry.kind.isEditableSimple) null else "This entry type cannot be edited directly",
                        )
                    }
                } else if (!initializedNew) {
                    initializedNew = true
                    val type = lookup.defaultType
                    val accountId = lookup.defaultAccountId?.takeIf { id -> lookup.accounts.any { it.id == id } }
                        ?: lookup.accounts.firstOrNull()?.id
                    val kind = if (type == TransactionTypeOption.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                    val categoryId = lookup.categories.firstOrNull { it.kind == kind }?.id
                    _form.value = current.copy(
                        type = type,
                        accountId = accountId,
                        toAccountId = lookup.accounts.firstOrNull { it.id != accountId }?.id,
                        categoryId = categoryId,
                        refundOriginalId = lookup.refundableExpenses.firstOrNull()?.entryId,
                    )
                } else {
                    // Keep selections valid as lookup data updates.
                    val type = current.type
                    val accountId = current.accountId?.takeIf { id -> lookup.accounts.any { it.id == id } }
                        ?: lookup.accounts.firstOrNull()?.id
                    val toAccountId = current.toAccountId?.takeIf { id -> lookup.accounts.any { it.id == id && it.id != accountId } }
                        ?: lookup.accounts.firstOrNull { it.id != accountId }?.id
                    val kind = if (type == TransactionTypeOption.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                    val categoryId = current.categoryId?.takeIf { id -> lookup.categories.any { it.id == id && it.kind == kind } }
                        ?: lookup.categories.firstOrNull { it.kind == kind }?.id
                    val refundOriginalId = current.refundOriginalId?.takeIf { id -> lookup.refundableExpenses.any { it.entryId == id } }
                        ?: lookup.refundableExpenses.firstOrNull()?.entryId
                    _form.value = current.copy(
                        accountId = accountId,
                        toAccountId = toAccountId,
                        categoryId = categoryId,
                        refundOriginalId = refundOriginalId,
                    )
                }
            }
        }
    }

    fun selectType(type: TransactionTypeOption) {
        if (_form.value.editingEntryId > 0L) return
        val lookup = lookup.value
        val current = _form.value
        val kind = if (type == TransactionTypeOption.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        val needsCategory = type == TransactionTypeOption.INCOME || type == TransactionTypeOption.EXPENSE
        val categoryId = if (needsCategory) {
            current.categoryId?.takeIf { id -> lookup.categories.any { it.id == id && it.kind == kind } }
                ?: lookup.categories.firstOrNull { it.kind == kind }?.id
        } else {
            null
        }
        _form.value = current.copy(
            type = type,
            categoryId = categoryId,
            toAccountId = if (type == TransactionTypeOption.TRANSFER) {
                lookup.accounts.firstOrNull { it.id != current.accountId }?.id
            } else {
                current.toAccountId
            },
            refundOriginalId = if (type == TransactionTypeOption.REFUND) {
                current.refundOriginalId ?: lookup.refundableExpenses.firstOrNull()?.entryId
            } else {
                current.refundOriginalId
            },
            errorMessage = null,
        )
    }

    fun inputKey(key: String) {
        val current = _form.value.amountText
        val updated = when (key) {
            "BACKSPACE" -> current.dropLast(1)
            "." -> when {
                current.contains('.') -> current
                current.isEmpty() -> "0."
                else -> "$current."
            }
            else -> {
                if (key.length != 1 || !key[0].isDigit()) return
                val decimals = current.substringAfter('.', "")
                when {
                    current.length >= 12 -> current
                    current.contains('.') && decimals.length >= 2 -> current
                    current == "0" -> key
                    else -> current + key
                }
            }
        }
        _form.value = _form.value.copy(amountText = updated, errorMessage = null)
    }

    fun setAccountId(id: Long?) {
        val lookup = lookup.value
        val newTo = if (_form.value.toAccountId == id) lookup.accounts.firstOrNull { it.id != id }?.id else _form.value.toAccountId
        _form.value = _form.value.copy(accountId = id, toAccountId = newTo, errorMessage = null)
    }

    fun setToAccountId(id: Long?) { _form.value = _form.value.copy(toAccountId = id, errorMessage = null) }
    fun setCategoryId(id: Long?) { _form.value = _form.value.copy(categoryId = id, errorMessage = null) }
    fun setDate(epochDay: Long) { _form.value = _form.value.copy(dateEpochDay = epochDay, errorMessage = null) }
    fun setDescription(value: String) { _form.value = _form.value.copy(description = value) }
    fun setNote(value: String) { _form.value = _form.value.copy(note = value) }
    fun setInstrumentId(id: Long?) { _form.value = _form.value.copy(instrumentId = id) }
    fun setRefundOriginal(id: Long?) {
        val original = lookup.value.refundableExpenses.firstOrNull { it.entryId == id }
        _form.value = _form.value.copy(
            refundOriginalId = id,
            accountId = if (_form.value.type == TransactionTypeOption.REFUND) (original?.accountId ?: _form.value.accountId) else _form.value.accountId,
            errorMessage = null,
        )
    }
    fun setAdjustmentIncrease(increase: Boolean) { _form.value = _form.value.copy(adjustmentIncrease = increase, errorMessage = null) }
    fun setLoanPerson(value: String) { _form.value = _form.value.copy(loanPersonName = value, errorMessage = null) }
    fun setLoanHasDueDate(has: Boolean) {
        _form.value = _form.value.copy(
            loanHasDueDate = has,
            loanDueDateEpochDay = if (has) _form.value.loanDueDateEpochDay ?: (_form.value.dateEpochDay + 30) else _form.value.loanDueDateEpochDay,
        )
    }
    fun setLoanDueDate(epochDay: Long) { _form.value = _form.value.copy(loanDueDateEpochDay = epochDay, loanHasDueDate = true) }
    fun clearError() { _form.value = _form.value.copy(errorMessage = null) }

    private fun fail(message: String) {
        _form.value = _form.value.copy(errorMessage = message)
    }

    fun save() {
        val f = _form.value
        val amount = MoneyFormatter.parseInput(f.amountText)
        if (amount == null || !amount.isPositive) {
            fail("Enter a valid amount greater than zero")
            return
        }
        val lookup = lookup.value
        when (f.type) {
            TransactionTypeOption.EXPENSE, TransactionTypeOption.INCOME -> {
                val accountId = f.accountId ?: run { fail("Choose an account"); return }
                val categoryId = f.categoryId ?: run { fail("Choose a category"); return }
                launchAction {
                    if (f.editingEntryId > 0L) {
                        val kind = if (f.type == TransactionTypeOption.EXPENSE) EntryKind.EXPENSE else EntryKind.INCOME
                        val signed = if (f.type == TransactionTypeOption.EXPENSE) -amount else amount
                        transactionRepository.updateSimpleEntry(
                            entryId = f.editingEntryId,
                            accountId = accountId,
                            kind = kind,
                            amountSigned = signed,
                            dateEpochDay = f.dateEpochDay,
                            categoryId = categoryId,
                            description = f.description,
                            note = f.note,
                            instrumentId = f.instrumentId,
                        )
                    } else if (f.type == TransactionTypeOption.EXPENSE) {
                        transactionRepository.recordExpense(
                            accountId = accountId,
                            amount = amount,
                            dateEpochDay = f.dateEpochDay,
                            categoryId = categoryId,
                            description = f.description,
                            note = f.note,
                            instrumentId = f.instrumentId,
                        )
                    } else {
                        transactionRepository.recordIncome(
                            accountId = accountId,
                            amount = amount,
                            dateEpochDay = f.dateEpochDay,
                            categoryId = categoryId,
                            description = f.description,
                            note = f.note,
                            instrumentId = f.instrumentId,
                        )
                    }
                }
            }
            TransactionTypeOption.TRANSFER -> {
                if (f.editingEntryId > 0L) { fail("Transfers cannot be edited from this screen"); return }
                val from = f.accountId ?: run { fail("Choose a source account"); return }
                val to = f.toAccountId ?: run { fail("Choose a destination account"); return }
                if (from == to) { fail("Choose two different accounts for a transfer"); return }
                launchAction {
                    transactionRepository.recordTransfer(from, to, amount, f.dateEpochDay, f.note.takeIf { it.isNotBlank() })
                }
            }
            TransactionTypeOption.REFUND -> {
                if (f.editingEntryId > 0L) { fail("Refunds cannot be edited from this screen"); return }
                val originalId = f.refundOriginalId ?: run { fail("Choose the original expense"); return }
                val original = lookup.refundableExpenses.firstOrNull { it.entryId == originalId }
                if (original != null && amount > original.remaining) {
                    fail("Refund cannot exceed the remaining refundable amount")
                    return
                }
                launchAction {
                    transactionRepository.recordRefund(
                        originalEntryId = originalId,
                        amount = amount,
                        accountId = f.accountId,
                        dateEpochDay = f.dateEpochDay,
                        note = f.note.takeIf { it.isNotBlank() },
                        instrumentId = f.instrumentId,
                    )
                }
            }
            TransactionTypeOption.ADJUSTMENT -> {
                val accountId = f.accountId ?: run { fail("Choose an account"); return }
                if (f.note.isBlank()) { fail("An audit note is required for adjustments"); return }
                val delta = if (f.adjustmentIncrease) amount else -amount
                launchAction {
                    if (f.editingEntryId > 0L) {
                        transactionRepository.updateSimpleEntry(
                            entryId = f.editingEntryId,
                            accountId = accountId,
                            kind = EntryKind.ADJUSTMENT,
                            amountSigned = delta,
                            dateEpochDay = f.dateEpochDay,
                            categoryId = null,
                            description = f.description.takeIf { it.isNotBlank() } ?: "Balance adjustment",
                            note = f.note,
                            instrumentId = null,
                        )
                    } else {
                        transactionRepository.recordAdjustment(accountId, delta, f.dateEpochDay, f.note)
                    }
                }
            }
            TransactionTypeOption.LOAN_LEND, TransactionTypeOption.LOAN_BORROW -> {
                if (f.editingEntryId > 0L) { fail("Loans are edited from the loan record"); return }
                if (f.loanPersonName.isBlank()) { fail("Enter the person or lender name"); return }
                val accountId = f.accountId ?: run { fail("Choose an account"); return }
                val direction = if (f.type == TransactionTypeOption.LOAN_LEND) LoanDirection.LENT else LoanDirection.BORROWED
                launchAction {
                    loanRepository.createLoan(
                        personName = f.loanPersonName,
                        direction = direction,
                        principal = amount,
                        accountId = accountId,
                        startDateEpochDay = f.dateEpochDay,
                        dueDateEpochDay = if (f.loanHasDueDate) f.loanDueDateEpochDay else null,
                        interestRateBps = null,
                        notes = f.note.takeIf { it.isNotBlank() },
                    )
                }
            }
        }
    }
}
