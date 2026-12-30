package com.monolith.finance.feature.imports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithDropdown
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.core.util.queryDisplayName
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.ImportPreviewRow
import com.monolith.finance.domain.model.ImportRecord
import com.monolith.finance.domain.model.ImportStatus

@Composable
fun ImportScreen(
    onBack: () -> Unit,
    onOpenAccounts: () -> Unit,
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingReverseId by remember { mutableStateOf<Long?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.chooseFile(uri, queryDisplayName(context, uri))
        }
    }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) viewModel.clearActionStatus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Import Centre", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Your data", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }

            if (state.accounts.isEmpty()) {
                MonolithCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Create an account first",
                        subtitle = "Imports need a destination account so every row can be validated against balances and earmarked goal funds.",
                        actionLabel = "Manage accounts",
                        onAction = onOpenAccounts,
                    )
                }
            } else {
                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Text("Step 1 · Select file", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Bring in past statements",
                        style = MaterialTheme.typography.titleMedium,
                        color = MonolithColors.PrimaryText,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "CSV · UTF-8, up to 15 MB. Include date, description, amount (signed) or separate debit/credit columns, and optional type and category columns. Every record is previewed and validated before it touches your ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                    )
                    Spacer(Modifier.height(14.dp))
                    SecondaryButton(
                        text = "Select CSV file",
                        onClick = { filePicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                        leadingIcon = Icons.Rounded.UploadFile,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    MonolithDropdown(
                        label = "Step 2 · Destination account",
                        selectedText = state.accounts.firstOrNull { it.id == state.draft.selectedAccountId }?.name ?: "Select account",
                        options = state.accounts.map { it.name },
                        onSelect = { index -> viewModel.selectAccount(state.accounts.getOrNull(index)?.id) },
                    )
                    Spacer(Modifier.height(12.dp))
                    val sourceTypes = listOf("Bank statement", "Wallet export", "Payment app", "Spreadsheet", "App backup")
                    MonolithDropdown(
                        label = "Import source",
                        selectedText = state.draft.sourceType,
                        options = sourceTypes,
                        onSelect = { index -> sourceTypes.getOrNull(index)?.let(viewModel::setSourceType) },
                    )
                }

                val draft = state.draft
                if (draft.previewError != null) {
                    ErrorBanner(draft.previewError)
                }
                if (draft.previewLoaded && draft.fileName != null) {
                    val readyRows = draft.preview.filter { it.error == null && !it.duplicate }
                    val duplicates = draft.preview.count { it.duplicate }
                    val errors = draft.preview.count { it.error != null }
                    val totalIncome = Money(readyRows.filter { it.kind == EntryKind.INCOME }.sumOf { it.amount.paise })
                    val totalExpense = Money(readyRows.filter { it.kind == EntryKind.EXPENSE }.sumOf { it.amount.paise })
                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Staging preview · Not imported yet", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                                Spacer(Modifier.height(3.dp))
                                Text(draft.fileName, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                            }
                            RoundIconButton(icon = Icons.Rounded.Description, contentDescription = "Clear preview", onClick = viewModel::clearPreview)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PreviewStat("In file", draft.preview.size.toString(), Modifier.weight(1f))
                            PreviewStat("Ready", readyRows.size.toString(), Modifier.weight(1f), MonolithColors.Income)
                            PreviewStat("Duplicates", duplicates.toString(), Modifier.weight(1f), MonolithColors.Warning)
                            PreviewStat("Errors", errors.toString(), Modifier.weight(1f), if (errors > 0) MonolithColors.Expense else MonolithColors.SecondaryText)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Total income", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                                AmountText(totalIncome, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Income)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Total expenditure", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                                AmountText(totalExpense, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Expense)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MonolithColors.OutlineVariant)
                        Spacer(Modifier.height(8.dp))
                        draft.preview.take(60).forEachIndexed { index, row ->
                            PreviewRow(row)
                            if (index < minOf(60, draft.preview.size) - 1) HorizontalDivider(color = MonolithColors.OutlineVariant)
                        }
                        if (draft.preview.size > 60) {
                            Text(
                                "Showing first 60 of ${draft.preview.size} staged rows.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.MutedText,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = "Confirm & import ${readyRows.size} record${if (readyRows.size == 1) "" else "s"}",
                            onClick = viewModel::confirmImport,
                            enabled = readyRows.isNotEmpty() && actionStatus != ActionStatus.Working,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Import history", actionLabel = "${state.imports.size} batches")
                    if (state.imports.isEmpty()) {
                        MonolithCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No imports yet. Imported batches are recorded with their source file and can be reversed safely.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                            )
                        }
                    } else {
                        state.imports.forEach { record ->
                            ImportHistoryCard(record = record, onReverse = { pendingReverseId = record.id })
                        }
                    }
                }
            }
        }
    }

    pendingReverseId?.let { importId ->
        ConfirmDialog(
            title = "Reverse this import?",
            message = "All transactions from this batch will be safely removed from the destination account ledger. Confirmed subscription payments and referenced records are never touched.",
            confirmLabel = "Reverse import",
            destructive = true,
            onConfirm = {
                pendingReverseId = null
                viewModel.reverseImport(importId)
            },
            onDismiss = { pendingReverseId = null },
        )
    }
}

@Composable
private fun PreviewStat(label: String, value: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = MonolithColors.PrimaryText) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
private fun PreviewRow(row: ImportPreviewRow) {
    val statusText = when {
        row.error != null -> "Needs attention"
        row.duplicate -> "Duplicate"
        else -> "Ready"
    }
    val statusColor = when {
        row.error != null -> MonolithColors.Expense
        row.duplicate -> MonolithColors.Warning
        else -> MonolithColors.Income
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.description.ifBlank { "Line ${row.lineNumber}" },
                style = MaterialTheme.typography.bodyMedium,
                color = MonolithColors.PrimaryText,
                maxLines = 1,
            )
            Text(
                text = row.error ?: listOfNotNull(
                    DateUtils.formatShortDate(row.dateEpochDay),
                    row.categoryName,
                    if (row.kind == EntryKind.EXPENSE) "Expense" else "Income",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = if (row.error != null) MonolithColors.Expense else MonolithColors.SecondaryText,
                maxLines = 2,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (row.amount.isPositive) {
                AmountText(
                    money = if (row.kind == EntryKind.EXPENSE) -row.amount else row.amount,
                    signed = true,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (row.kind == EntryKind.EXPENSE) MonolithColors.Expense else MonolithColors.Income,
                )
            } else {
                Text("—", style = MaterialTheme.typography.bodyMedium, color = MonolithColors.MutedText)
            }
            Spacer(Modifier.height(2.dp))
            SmallTag(statusText, statusColor)
        }
    }
}

@Composable
private fun ImportHistoryCard(record: ImportRecord, onReverse: () -> Unit) {
    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(record.fileName, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                Text(
                    text = listOfNotNull(
                        record.sourceType,
                        DateUtils.formatTimestamp(record.importedAt),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            SmallTag(
                text = record.status.label,
                color = if (record.status == ImportStatus.REVERSED) MonolithColors.MutedText else MonolithColors.Income,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Imported / skipped", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Text(
                    "${record.importedCount} / ${record.skippedCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MonolithColors.PrimaryText,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Income", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                AmountText(record.totalIncome, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.Income)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Expenditure", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                AmountText(record.totalExpense, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.Expense)
            }
        }
        record.notes?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
        }
        if (record.status == ImportStatus.COMPLETED) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onReverse, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text("Reverse import", style = MaterialTheme.typography.labelMedium, color = MonolithColors.Expense)
            }
        }
    }
}
