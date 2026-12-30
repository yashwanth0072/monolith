package com.monolith.finance.feature.transactions

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.Attachment
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.AttachmentRepository
import com.monolith.finance.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TransactionDetailUiState(
    val loading: Boolean = true,
    val detail: LedgerEntryDetail? = null,
    val attachments: List<Attachment> = emptyList(),
    val refunded: Money = Money.ZERO,
    val groupEntries: List<LedgerEntry> = emptyList(),
    val accounts: Map<Long, Account> = emptyMap(),
)

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactionRepository: TransactionRepository,
    private val attachmentRepository: AttachmentRepository,
    private val accountRepository: AccountRepository,
) : MonolithViewModel() {
    private val entryId: Long = savedStateHandle.get<Long>("entryId") ?: 0L

    val uiState: StateFlow<TransactionDetailUiState> = combine(
        transactionRepository.observeEntryDetail(entryId),
        attachmentRepository.observeByEntry(entryId),
        transactionRepository.observeAllEntries(),
        accountRepository.observeAll(),
    ) { detail, attachments, allEntries, accounts ->
        val entry = detail?.entry
        val refundedPaise = if (entry != null && entry.kind == EntryKind.EXPENSE) {
            allEntries.filter { it.kind == EntryKind.REFUND && it.refundOfEntryId == entryId }.sumOf { it.amount.paise }
        } else {
            0L
        }
        val groupEntries = if (entry?.groupId != null) allEntries.filter { it.groupId == entry.groupId } else emptyList()
        TransactionDetailUiState(
            loading = false,
            detail = detail,
            attachments = attachments,
            refunded = Money(refundedPaise),
            groupEntries = groupEntries,
            accounts = accounts.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionDetailUiState())

    private val _duplicateId = MutableStateFlow<Long?>(null)
    val duplicateId: StateFlow<Long?> = _duplicateId.asStateFlow()

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    fun clearDuplicateId() { _duplicateId.value = null }
    fun clearDeleted() { _deleted.value = false }

    fun duplicate() {
        launchAction {
            val newId = transactionRepository.duplicateEntry(entryId)
            _duplicateId.value = newId
        }
    }

    fun delete() {
        launchAction {
            transactionRepository.deleteEntry(entryId)
            _deleted.value = true
        }
    }

    fun addAttachment(uri: Uri, originalFileName: String?) {
        launchAction {
            attachmentRepository.saveFromUri(
                uri = uri,
                originalFileName = originalFileName,
                mimeType = null,
                linkedEntryId = entryId,
                linkedImportId = null,
            )
        }
    }

    fun deleteAttachment(attachmentId: Long) {
        launchAction { attachmentRepository.delete(attachmentId) }
    }
}
