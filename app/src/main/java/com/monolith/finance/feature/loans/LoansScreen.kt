package com.monolith.finance.feature.loans

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.People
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.common.ActionStatus
import com.monolith.finance.core.designsystem.AmountText
import com.monolith.finance.core.designsystem.EmptyState
import com.monolith.finance.core.designsystem.ErrorBanner
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.ProgressBar
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanStatus
import com.monolith.finance.domain.model.LoanSummary

@Composable
fun LoansScreen(
    onOpenLoan: (Long) -> Unit,
    viewModel: LoansViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("All") }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            showAdd = false
            viewModel.clearActionStatus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Personal ledger", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(4.dp))
                Text("People & Money", style = MaterialTheme.typography.headlineLarge, color = MonolithColors.PrimaryText)
            }
            RoundIconButton(icon = Icons.Rounded.Add, contentDescription = "Add loan", onClick = { showAdd = true })
        }

        (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }

        if (state.summaries.isEmpty()) {
            MonolithCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState(
                    icon = Icons.Rounded.People,
                    title = "No loans yet",
                    subtitle = "Track money you lent or borrowed. Loans are not income or spending; principal and interest stay separately identifiable.",
                    actionLabel = "Add loan",
                    onAction = { showAdd = true },
                )
            }
        } else {
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(22.dp)) {
                Text("Net outstanding", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(8.dp))
                AmountText(
                    money = state.netOutstanding,
                    signed = true,
                    style = MaterialTheme.typography.displayMedium,
                    color = if (state.netOutstanding.isNegative) MonolithColors.Expense else MonolithColors.Income,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${state.activeCount} active · ${state.settledCount} settled",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Owed to you (Lent)", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        Spacer(Modifier.height(4.dp))
                        AmountText(state.totalReceivable, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Income)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("You owe (Borrowed)", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        Spacer(Modifier.height(4.dp))
                        AmountText(state.totalPayable, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Expense)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("All", "Lent", "Borrowed", "Overdue", "Settled").forEach { option ->
                    LoanFilterPill(option, filter == option) { filter = option }
                }
            }

            val active = state.summaries.filter { it.loan.archivedAt == null && it.loan.status != LoanStatus.CLOSED }
            val settled = state.summaries.filter { it.loan.status == LoanStatus.CLOSED || it.loan.archivedAt != null }
            val filteredActive = when (filter) {
                "Lent" -> active.filter { it.loan.direction == LoanDirection.LENT }
                "Borrowed" -> active.filter { it.loan.direction == LoanDirection.BORROWED }
                "Overdue" -> active.filter { it.isOverdue }
                "Settled" -> emptyList()
                else -> active
            }
            val filteredSettled = if (filter == "Settled") settled else emptyList()

            if (filter != "Settled") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = if (filter == "All") "Active ledger" else filter)
                    if (filteredActive.isEmpty()) {
                        MonolithCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No loans match this view.", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
                        }
                    } else {
                        filteredActive.forEach { summary ->
                            LoanCard(summary = summary, onClick = { onOpenLoan(summary.loan.id) })
                        }
                    }
                }
                if (filter == "All" && settled.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Settled & archived (${settled.size})")
                        settled.forEach { summary ->
                            LoanCard(summary = summary, inactive = true, onClick = { onOpenLoan(summary.loan.id) })
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Settled & archived")
                    if (filteredSettled.isEmpty()) {
                        MonolithCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No settled or archived loans.", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
                        }
                    } else {
                        filteredSettled.forEach { summary ->
                            LoanCard(summary = summary, inactive = true, onClick = { onOpenLoan(summary.loan.id) })
                        }
                    }
                }
            }

            PrimaryButton(
                text = "New loan entry",
                onClick = { showAdd = true },
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showAdd) {
        LoanFormDialog(
            existing = null,
            accounts = state.accounts,
            errorMessage = (actionStatus as? ActionStatus.Error)?.message,
            onDismiss = { viewModel.clearActionStatus(); showAdd = false },
            onSave = { person, direction, principal, accountId, start, due, interest, notes ->
                viewModel.createLoan(person, direction, principal, accountId, start, due, interest, notes)
            },
        )
    }
}

@Composable
private fun LoanFilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MonolithColors.PrimaryText else MonolithColors.SurfaceElevated)
            .border(1.dp, if (selected) Color.Transparent else MonolithColors.OutlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) MonolithColors.OnPrimary else MonolithColors.SecondaryText, maxLines = 1)
    }
}

@Composable
private fun LoanCard(summary: LoanSummary, inactive: Boolean = false, onClick: () -> Unit) {
    val loan = summary.loan
    val directionText = if (loan.direction == LoanDirection.LENT) "Lent to · Receivable" else "Borrowed · Payable"
    val statusText = when {
        loan.archivedAt != null -> "Archived"
        loan.status == LoanStatus.CLOSED -> "Settled"
        summary.isOverdue -> "Overdue"
        summary.repaidPrincipal.isPositive -> "Partially repaid"
        else -> "Active"
    }
    MonolithCard(modifier = Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    initials(loan.personName),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MonolithColors.SecondaryText,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(directionText, style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(2.dp))
                Text(loan.personName, style = MaterialTheme.typography.titleMedium, color = if (inactive) MonolithColors.SecondaryText else MonolithColors.PrimaryText)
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
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                Text(
                    if (loan.direction == LoanDirection.LENT) "Outstanding balance" else "Outstanding you owe",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(3.dp))
                AmountText(
                    money = summary.outstanding,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (inactive) MonolithColors.SecondaryText else MonolithColors.PrimaryText,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                AmountText(loan.principal, style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
                Text(
                    text = "${summary.percent}% repaid",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.MutedText,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(
            percent = summary.percent.coerceAtMost(100),
            color = if (loan.direction == LoanDirection.LENT) MonolithColors.Income else MonolithColors.PrimaryText,
        )
        Spacer(Modifier.height(8.dp))
        val dueText = when {
            loan.archivedAt != null -> "Archived"
            loan.dueDateEpochDay != null && summary.isOverdue -> "Overdue since ${DateUtils.formatDate(loan.dueDateEpochDay)}"
            loan.dueDateEpochDay != null -> "Due ${DateUtils.formatDate(loan.dueDateEpochDay)}"
            else -> "Flexible repayment"
        }
        Text(
            text = dueText,
            style = MaterialTheme.typography.bodySmall,
            color = if (summary.isOverdue) MonolithColors.Expense else MonolithColors.SecondaryText,
        )
    }
}

private fun initials(name: String): String =
    name.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
