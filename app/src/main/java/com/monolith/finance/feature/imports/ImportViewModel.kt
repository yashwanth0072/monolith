package com.monolith.finance.feature.imports

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.storage.sha256Hex
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.ImportPreviewRow
import com.monolith.finance.domain.model.ImportRecord
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.ImportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import javax.inject.Inject

data class ImportDraft(
    val selectedAccountId: Long? = null,
    val fileName: String? = null,
    val sourceType: String = "Bank statement",
    val preview: List<ImportPreviewRow> = emptyList(),
    val fileHash: String? = null,
    val previewLoaded: Boolean = false,
    val previewError: String? = null,
)

data class ImportUiState(
    val loading: Boolean = true,
    val accounts: List<Account> = emptyList(),
    val imports: List<ImportRecord> = emptyList(),
    val draft: ImportDraft = ImportDraft(),
)

@HiltViewModel
class ImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val importRepository: ImportRepository,
    accountRepository: AccountRepository,
) : MonolithViewModel() {
    private val draftState = MutableStateFlow(ImportDraft())

    init {
        viewModelScope.launch {
            accountRepository.observeActive().collect { accounts ->
                val current = draftState.value
                val selected = current.selectedAccountId?.takeIf { id -> accounts.any { it.id == id } }
                    ?: accounts.firstOrNull()?.id
                if (selected != current.selectedAccountId) {
                    draftState.value = current.copy(selectedAccountId = selected)
                }
            }
        }
    }

    val uiState = combine(
        accountRepository.observeActive(),
        importRepository.observeImports(),
        draftState,
    ) { accounts, imports, draft ->
        ImportUiState(loading = false, accounts = accounts, imports = imports, draft = draft)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ImportUiState())

    fun selectAccount(accountId: Long?) {
        draftState.value = draftState.value.copy(selectedAccountId = accountId, previewLoaded = false, preview = emptyList(), previewError = null)
    }

    fun setSourceType(type: String) {
        draftState.value = draftState.value.copy(sourceType = type)
    }

    fun clearPreview() {
        draftState.value = draftState.value.copy(
            fileName = null,
            preview = emptyList(),
            fileHash = null,
            previewLoaded = false,
            previewError = null,
        )
    }

    fun chooseFile(uri: Uri, displayName: String?) {
        val accountId = draftState.value.selectedAccountId
        if (accountId == null) {
            draftState.value = draftState.value.copy(previewError = "Choose a destination account first")
            return
        }
        viewModelScope.launch {
            draftState.value = draftState.value.copy(previewLoaded = false, previewError = null, fileName = displayName ?: "import.csv")
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw DomainException("Unable to open the selected file")
                }
                if (bytes.size > 15 * 1024 * 1024) throw DomainException("CSV files must be 15 MB or smaller")
                if (bytes.isEmpty()) throw DomainException("The selected file is empty")
                val content = String(bytes, StandardCharsets.UTF_8)
                val rows = importRepository.parseCsv(content, accountId)
                draftState.value = draftState.value.copy(
                    fileName = displayName ?: "import.csv",
                    preview = rows,
                    fileHash = sha256Hex(bytes),
                    previewLoaded = true,
                    previewError = null,
                )
            } catch (e: DomainException) {
                draftState.value = draftState.value.copy(previewLoaded = false, preview = emptyList(), previewError = e.message)
            } catch (e: Exception) {
                draftState.value = draftState.value.copy(
                    previewLoaded = false,
                    preview = emptyList(),
                    previewError = e.message?.takeIf { it.isNotBlank() } ?: "Unable to read CSV file",
                )
            }
        }
    }

    fun confirmImport() {
        val draft = draftState.value
        val accountId = draft.selectedAccountId
        launchAction {
            if (accountId == null) throw DomainException("Choose a destination account")
            val fileName = draft.fileName ?: throw DomainException("Choose a CSV file first")
            if (!draft.previewLoaded || draft.preview.isEmpty()) throw DomainException("Load a CSV preview first")
            importRepository.importRows(
                rows = draft.preview,
                fileName = fileName,
                sourceType = draft.sourceType,
                accountId = accountId,
                fileHash = draft.fileHash,
            )
            draftState.value = draftState.value.copy(
                fileName = null,
                preview = emptyList(),
                fileHash = null,
                previewLoaded = false,
                previewError = null,
            )
        }
    }

    fun reverseImport(importId: Long) {
        launchAction { importRepository.reverseImport(importId) }
    }
}
