package com.monolith.finance.feature.loans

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.People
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
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.ProgressBar
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanStatus
import com.monolith.finance.domain.model.LoanSummary

private sealed interface LoanDetailDialog {
    data object Edit : LoanDetailDialog
    data object Repay : LoanDetailDialog
    data object Archive : LoanDetailDialog
    data object Delete : LoanDetailDialog
}

@Composable
fun LoanDetailScreen(
    onBack: () -> Unit,
    viewModel: LoanDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<LoanDetailDialog?>(null) }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            dialog = null
            viewModel.clearActionStatus()
        }
    }
    LaunchedEffect(deleted) {
        if (deleted) {
            viewModel.clearDeleted()
            viewModel.clearActionStatus()
            onBack()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MonolithColors.Background)) {
        val summary = state.summary
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Loan record", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text(
                    text = summary?.let {
                        if (it.loan.direction == LoanDirection.LENT) "Money lent · Owed to you" else "Money borrowed · You owe"
                    } ?: "Loan details",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
        }

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MonolithColors.PrimaryText)
            }
            summary == null -> EmptyState(
                icon = Icons.Rounded.People,
                title = "Loan not found",
                subtitle = "This loan record may have been removed.",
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
                (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }
                LoanHero(summary)

                if (summary.loan.archivedAt == null && summary.loan.status != LoanStatus.CLOSED && summary.outstanding.isPositive) {
                    PrimaryButton(
                        text = "Record repayment",
                        onClick = { dialog = LoanDetailDialog.Repay },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (summary.loan.archivedAt == null && summary.loan.status != LoanStatus.CLOSED) {
                    SecondaryButton(
                        text = "Edit loan",
                        onClick = { dialog = LoanDetailDialog.Edit },
                        leadingIcon = Icons.Rounded.Edit,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                val disbursementEntry = state.entries.firstOrNull { it.kind == EntryKind.LOAN_DISBURSEMENT }
                val disbursementAccount = state.accounts.firstOrNull { it.id == disbursementEntry?.accountId }
                val statusLabel = when {
                    summary.loan.archivedAt != null -> "Archived"
                    summary.loan.status == LoanStatus.CLOSED -> "Settled"
                    summary.isOverdue -> "Overdue"
                    summary.repaidPrincipal.isPositive -> "Partially repaid"
                    else -> "Active"
                }
                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Text("Loan information", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Created on", DateUtils.formatDate(summary.loan.startDateEpochDay))
                    InfoRow("Due date", summary.loan.dueDateEpochDay?.let { DateUtils.formatDate(it) } ?: "Flexible")
                    InfoRow("Disbursement account", disbursementAccount?.name ?: "—")
                    InfoRow("Interest rate", bpsLabel(summary.loan.interestRateBps))
                    InfoRow("Repayment terms", "Flexible installments")
                    InfoRow("Status", statusLabel, valueColor = if (summary.isOverdue) MonolithColors.Expense else MonolithColors.PrimaryText)
                    summary.loan.notes?.takeIf { it.isNotBlank() }?.let { InfoRow("Notes", it) }
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    val repayments = state.entries.filter {
                        it.kind == EntryKind.LOAN_REPAYMENT_PRINCIPAL || it.kind == EntryKind.LOAN_REPAYMENT_INTEREST
                    }.sortedByDescending { it.createdAt }
                    Text(
                        "Repayment history · ${repayments.size} entr${if (repayments.size == 1) "y" else "ies"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MonolithColors.PrimaryText,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (repayments.isEmpty()) {
                        Text(
                            "No repayments recorded yet. Principal reduces the outstanding balance; interest is tracked separately and never reduces principal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.SecondaryText,
                        )
                    } else {
                        repayments.forEachIndexed { index, entry ->
                            val accountName = state.accounts.firstOrNull { it.id == entry.accountId }?.name
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (entry.kind == EntryKind.LOAN_REPAYMENT_PRINCIPAL) "Principal repayment" else "Interest repayment",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MonolithColors.PrimaryText,
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            DateUtils.formatShortDate(entry.dateEpochDay),
                                            accountName,
                                            entry.note,
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MonolithColors.SecondaryText,
                                    )
                                }
                                AmountText(
                                    money = entry.amount,
                                    signed = false,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (entry.amount.isNegative) MonolithColors.Expense else MonolithColors.Income,
                                )
                            }
                            if (index < repayments.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                        }
                    }
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                    IconActionRow(
                        icon = Icons.Rounded.Edit,
                        title = "Edit loan details",
                        subtitle = "Person, due date, interest rate and notes",
                        onClick = { dialog = LoanDetailDialog.Edit },
                    )
                    if (summary.loan.archivedAt == null) {
                        IconActionRow(
                            icon = Icons.Rounded.People,
                            title = "Archive loan",
                            subtitle = "Keep repayment history and hide from active ledger",
                            onClick = { dialog = LoanDetailDialog.Archive },
                        )
                    }
                    IconActionRow(
                        icon = Icons.Rounded.Delete,
                        title = "Delete loan",
                        subtitle = "Only permitted when no disbursement or repayment history exists",
                        onClick = { dialog = LoanDetailDialog.Delete },
                        tint = MonolithColors.Expense,
                    )
                }
            }
        }
    }

    val error = (actionStatus as? ActionStatus.Error)?.message
    val loanSummary = state.summary
    when (val active = dialog) {
        LoanDetailDialog.Edit -> if (loanSummary != null) {
            LoanFormDialog(
                existing = loanSummary.loan,
                accounts = state.accounts,
                errorMessage = error,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                onSave = { person, _, _, _, _, due, interest, notes ->
                    viewModel.updateLoan(person, due, interest, notes)
                },
            )
        }
        LoanDetailDialog.Repay -> if (loanSummary != null) {
            RepaymentDialog(
                summary = loanSummary,
                accounts = state.accounts,
                errorMessage = error,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                onSave = { principal, interest, accountId, date, note ->
                    viewModel.recordRepayment(principal, interest, accountId, date, note)
                },
            )
        }
        LoanDetailDialog.Archive -> ConfirmDialog(
            title = "Archive loan?",
            message = "Keeps every disbursement and repayment entry intact while moving this loan to the settled & archived section.",
            confirmLabel = "Archive",
            onConfirm = { dialog = null; viewModel.archiveLoan() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        LoanDetailDialog.Delete -> ConfirmDialog(
            title = "Delete this loan?",
            message = "A loan with any disbursement or repayment history cannot be deleted; archive it instead so financial records never disappear.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { dialog = null; viewModel.deleteLoan() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun LoanHero(summary: LoanSummary) {
    val loan = summary.loan
    val lent = loan.direction == LoanDirection.LENT
    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    loan.personName.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "·" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MonolithColors.SecondaryText,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(if (lent) "Money lent · Owed to you" else "Money borrowed · You owe", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(2.dp))
                Text(loan.personName, style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
            }
            val statusText = when {
                loan.archivedAt != null -> "Archived"
                loan.status == LoanStatus.CLOSED -> "Settled"
                summary.isOverdue -> "Overdue"
                summary.repaidPrincipal.isPositive -> "Partially repaid"
                else -> "Active"
            }
            SmallTag(
                text = statusText,
                color = when {
                    statusText == "Overdue" -> MonolithColors.Expense
                    statusText == "Settled" -> MonolithColors.Income
                    statusText == "Partially repaid" -> MonolithColors.Warning
                    else -> MonolithColors.SecondaryText
                },
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            if (lent) "Outstanding owed to you" else "Outstanding you owe",
            style = MaterialTheme.typography.labelMedium,
            color = MonolithColors.SecondaryText,
        )
        Spacer(Modifier.height(6.dp))
        AmountText(summary.outstanding, style = MaterialTheme.typography.displayMedium, color = MonolithColors.PrimaryText)
        Spacer(Modifier.height(4.dp))
        Text("of ${com.monolith.finance.core.money.MoneyFormatter.format(summary.disbursed)}", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
        Spacer(Modifier.height(12.dp))
        Text("Repayment progress · ${summary.percent}%", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
        Spacer(Modifier.height(6.dp))
        ProgressBar(percent = summary.percent, color = if (lent) MonolithColors.Income else MonolithColors.PrimaryText)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Original", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(4.dp))
                AmountText(summary.disbursed, style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Repaid", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(4.dp))
                AmountText(summary.repaidPrincipal, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Income)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(4.dp))
                AmountText(summary.outstanding, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
            }
        }
        val due = loan.dueDateEpochDay
        if (due != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (summary.isOverdue) "Overdue since ${DateUtils.formatDate(due)}" else "Due ${DateUtils.formatDate(due)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (summary.isOverdue) MonolithColors.Expense else MonolithColors.SecondaryText,
            )
        }
    }
}
