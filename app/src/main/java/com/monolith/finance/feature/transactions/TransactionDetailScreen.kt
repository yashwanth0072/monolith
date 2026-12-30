package com.monolith.finance.feature.transactions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.common.ActionStatus
import com.monolith.finance.core.designsystem.AmountText
import com.monolith.finance.core.designsystem.ConfirmDialog
import com.monolith.finance.core.designsystem.EmptyState
import com.monolith.finance.core.designsystem.ErrorBanner
import com.monolith.finance.core.designsystem.IconActionRow
import com.monolith.finance.core.designsystem.InfoRow
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.entryIcon
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.money.PercentMath
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.core.util.formatFileSize
import com.monolith.finance.core.util.openAttachment
import com.monolith.finance.core.util.queryDisplayName
import com.monolith.finance.domain.model.Attachment
import com.monolith.finance.domain.model.EntryKind

@Composable
fun TransactionDetailScreen(
    onBack: () -> Unit,
    onOpenEntry: (Long) -> Unit,
    onEditEntry: (Long) -> Unit,
    viewModel: TransactionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    val duplicateId by viewModel.duplicateId.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDelete by remember { mutableStateOf(false) }

    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.addAttachment(uri, queryDisplayName(context, uri))
        }
    }

    LaunchedEffect(duplicateId) {
        duplicateId?.let { newId ->
            viewModel.clearDuplicateId()
            viewModel.clearActionStatus()
            onOpenEntry(newId)
        }
    }
    LaunchedEffect(deleted) {
        if (deleted) {
            viewModel.clearDeleted()
            viewModel.clearActionStatus()
            onBack()
        }
    }
    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) viewModel.clearActionStatus()
    }

    val detail = state.detail
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Transaction details", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Entry and attachments", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
        }

        when {
            state.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MonolithColors.PrimaryText)
            }
            detail == null -> EmptyState(
                icon = Icons.Rounded.ReceiptLong,
                title = "Transaction not found",
                subtitle = "This transaction may have been removed.",
                actionLabel = "Go back",
                onAction = onBack,
                modifier = Modifier.fillMaxSize(),
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val entry = detail.entry
                (actionStatus as? ActionStatus.Error)?.let { ErrorBanner(it.message) }

                MonolithCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(24.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MonolithColors.SurfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = entryIcon(entry.kind, detail.categoryName),
                                contentDescription = null,
                                tint = MonolithColors.SecondaryText,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = entry.kind.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.SecondaryText,
                        )
                        Spacer(Modifier.height(8.dp))
                        AmountText(
                            money = entry.amount,
                            signed = entry.kind == EntryKind.INCOME || entry.kind == EntryKind.EXPENSE || entry.kind == EntryKind.REFUND,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Medium),
                            color = when {
                                entry.kind.isTransfer || entry.kind.isLoan -> MonolithColors.PrimaryText
                                entry.amount.isPositive -> MonolithColors.Income
                                else -> MonolithColors.Expense
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = entry.description?.takeIf { it.isNotBlank() } ?: detail.categoryName ?: entry.kind.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MonolithColors.PrimaryText,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = DateUtils.formatDate(entry.dateEpochDay),
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.SecondaryText,
                        )
                    }
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Text("Details", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Type", entry.kind.label)
                    InfoRow(
                        "Account",
                        detail.accountName + (detail.accountLast4?.let { " · •• $it" }.orEmpty()),
                    )
                    detail.categoryName?.let { InfoRow("Category", it) }
                    detail.instrumentName?.let { InfoRow("Payment instrument", it) }
                    InfoRow("Date", DateUtils.formatDate(entry.dateEpochDay))
                    if (entry.kind.isTransfer && entry.groupId != null) {
                        val other = state.groupEntries.firstOrNull { it.id != entry.id }
                        val otherAccount = other?.let { state.accounts[it.accountId] }
                        if (otherAccount != null) {
                            val label = if (entry.kind == EntryKind.TRANSFER_OUT) "To account" else "From account"
                            InfoRow(label, otherAccount.name + (otherAccount.last4?.let { " · •• $it" }.orEmpty()))
                        }
                    }
                    if (entry.kind.isLoan && entry.loanId != null) {
                        InfoRow("Loan", "Loan record #${entry.loanId}")
                    }
                    if (entry.kind == EntryKind.EXPENSE && state.refunded.isPositive) {
                        InfoRow("Refunded", MoneyFormatter.format(state.refunded), valueColor = MonolithColors.Income)
                        val net = Money((-entry.amount.paise - state.refunded.paise).coerceAtLeast(0L))
                        InfoRow("Net spent", MoneyFormatter.format(net))
                    }
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Text("Notes & attachments", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    if (!entry.note.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(entry.note, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.SecondaryText)
                    }
                    Spacer(Modifier.height(12.dp))
                    if (state.attachments.isEmpty()) {
                        Text(
                            text = "Keep receipts and supporting documents with this entry. Files stay in private app storage and are excluded from Android cloud backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.SecondaryText,
                        )
                    } else {
                        state.attachments.forEachIndexed { index, attachment ->
                            AttachmentRow(
                                attachment = attachment,
                                onOpen = {
                                    if (!openAttachment(context, attachment)) {
                                        // Nothing else to do; the file may be missing from storage.
                                    }
                                },
                                onDelete = { viewModel.deleteAttachment(attachment.id) },
                            )
                            if (index < state.attachments.lastIndex) {
                                HorizontalDivider(color = MonolithColors.OutlineVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(
                        text = "Add attachment",
                        onClick = { attachmentPicker.launch(arrayOf("image/*", "application/pdf", "text/*")) },
                        leadingIcon = Icons.Rounded.AttachFile,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                    if (entry.kind.isEditableSimple) {
                        IconActionRow(
                            icon = Icons.Rounded.Edit,
                            title = "Edit transaction",
                            subtitle = "Update amount, account, category or notes",
                            onClick = { onEditEntry(entry.id) },
                        )
                    }
                    if (entry.kind == EntryKind.INCOME || entry.kind == EntryKind.EXPENSE) {
                        IconActionRow(
                            icon = Icons.Rounded.ContentCopy,
                            title = "Duplicate transaction",
                            subtitle = "Create another entry with the same details",
                            onClick = viewModel::duplicate,
                        )
                    }
                    if (!entry.kind.isTransfer && !entry.kind.isLoan) {
                        IconActionRow(
                            icon = Icons.Rounded.Delete,
                            title = "Delete transaction",
                            subtitle = "Only permitted when no refunds, attachments or history depend on it",
                            onClick = { showDelete = true },
                            tint = MonolithColors.Expense,
                        )
                    } else {
                        val hint = if (entry.kind.isTransfer) {
                            "Transfers are managed from their transfer record so both legs stay balanced."
                        } else {
                            "Loan entries are managed from the loan record so principal and interest stay consistent."
                        }
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.MutedText,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }

    if (showDelete) {
        ConfirmDialog(
            title = "Delete this transaction?",
            message = "This will remove the record and recalculate your summaries and account balance. This action cannot be undone unless you have a backup.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                showDelete = false
                viewModel.delete()
            },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun AttachmentRow(
    attachment: Attachment,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .padding(vertical = 2.dp),
        ) {
            Text(
                text = attachment.originalFileName ?: attachment.localFilePath.substringAfterLast('/'),
                style = MaterialTheme.typography.bodyMedium,
                color = MonolithColors.PrimaryText,
            )
            Text(
                text = "${attachment.mimeType} · ${formatFileSize(attachment.sizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        SecondaryButton(
            text = "Open",
            onClick = onOpen,
            modifier = Modifier.height(38.dp),
        )
        Spacer(Modifier.width(8.dp))
        RoundIconButton(
            icon = Icons.Rounded.Delete,
            contentDescription = "Delete attachment",
            onClick = onDelete,
            size = 36.dp,
            tint = MonolithColors.Expense,
        )
    }
}
