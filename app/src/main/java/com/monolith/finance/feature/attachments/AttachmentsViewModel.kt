package com.monolith.finance.feature.attachments

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.domain.model.Attachment
import com.monolith.finance.domain.repository.AttachmentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AttachmentsUiState(
    val loading: Boolean = true,
    val attachments: List<Attachment> = emptyList(),
)

@HiltViewModel
class AttachmentsViewModel @Inject constructor(
    private val attachmentRepository: AttachmentRepository,
) : MonolithViewModel() {
    val uiState = attachmentRepository.observeAll()
        .map { list -> AttachmentsUiState(loading = false, attachments = list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AttachmentsUiState())

    fun delete(attachmentId: Long) {
        launchAction { attachmentRepository.delete(attachmentId) }
    }

    fun cleanupOrphans() {
        launchAction { attachmentRepository.cleanupOrphans() }
    }
}
