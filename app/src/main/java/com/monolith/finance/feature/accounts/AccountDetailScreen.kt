package com.monolith.finance.feature.accounts

import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.TransactionRow
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.usecase.AccountCashFlow
import kotlin.math.abs

private sealed interface DetailDialog {
    data object Edit : DetailDialog
    data object Adjust : DetailDialog
    data object Transfer : DetailDialog
    data object LinkInstrument : DetailDialog
    data object Archive : DetailDialog
    data object Restore : DetailDialog
    data object Delete : DetailDialog
    data class DeleteInstrument(val id: Long) : DetailDialog
}

@Composable
fun AccountDetailScreen(
    onBack: () -> Unit,
    onOpenEntry: (Long) -> Unit,
    viewModel: AccountDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<DetailDialog?>(null) }
    var pendingDeleteAccount by remember { mutableStateOf(false) }
    var period by remember { mutableStateOf("This month") }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            if (pendingDeleteAccount) {
                pendingDeleteAccount = false
                viewModel.clearActionStatus()
                onBack()
            } else {
                dialog = null
                viewModel.clearActionStatus()
            }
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
                Text("Account vault", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text(
                    text = summary?.let { "${it.account.institution} · ${it.account.type.label}" } ?: "Account details",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            summary?.let {
                RoundIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Export activity",
                    onClick = { shareAccountCsv(context, it.account, state.entries) },
                )
            }
        }

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MonolithColors.PrimaryText)
            }
            summary == null -> EmptyState(
                icon = Icons.Rounded.AccountBalance,
                title = "Account not found",
                subtitle = "This account may have been removed.",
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
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }
                AccountHero(summary)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Linked payment instruments",
                        actionLabel = "Add",
                        onAction = { dialog = DetailDialog.LinkInstrument },
                    )
                    Text(
                        text = "Cards & UPI handles · No duplicate balances",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonolithColors.SecondaryText,
                    )
                    MonolithCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (state.instruments.isEmpty()) {
                            Text(
                                text = "No payment instruments are linked to this account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        } else {
                            state.instruments.forEachIndexed { index, instrument ->
                                InstrumentRow(instrument = instrument, onDelete = { dialog = DetailDialog.DeleteInstrument(instrument.id) })
                                if (index < state.instruments.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                            }
                        }
                    }
                    SecondaryButton(
                        text = "Link payment instrument",
                        onClick = { dialog = DetailDialog.LinkInstrument },
                        leadingIcon = Icons.Rounded.Add,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Text("Cash flow summary", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    Spacer(Modifier.height(4.dp))
                    Text("Transfers separated", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("This month", "Last month", "This year", "All time").forEach { option ->
                            PeriodPill(option, period == option) { period = option }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val flow = when (period) {
                        "Last month" -> state.lastMonth
                        "This year" -> state.thisYear
                        "All time" -> state.allTime
                        else -> state.thisMonth
                    }
                    CashFlowRows(flow)
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Transaction history")
                    if (state.entries.isEmpty()) {
                        MonolithCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No transactions for this account yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                            )
                        }
                    } else {
                        MonolithCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            state.entries.take(8).forEachIndexed { index, detail ->
                                TransactionRow(detail = detail, onClick = { onOpenEntry(detail.entry.id) })
                                if (index < minOf(8, state.entries.size) - 1) {
                                    HorizontalDivider(color = MonolithColors.OutlineVariant)
                                }
                            }
                            if (state.entries.size > 8) {
                                Text(
                                    text = "Showing latest 8 of ${state.entries.size} entries. Search in Transactions for more.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MonolithColors.MutedText,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Account information")
                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        InfoRow("Institution", summary.account.institution.ifBlank { "—" })
                        InfoRow("Account type", summary.account.type.label)
                        InfoRow("Currency", "INR (₹)")
                        InfoRow("Tracked since", DateUtils.formatTimestamp(summary.account.createdAt))
                        if (summary.account.archivedAt != null) {
                            InfoRow("Status", "Archived", valueColor = MonolithColors.Warning)
                        }
                    }
                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                        IconActionRow(
                            icon = Icons.Rounded.Edit,
                            title = "Edit account details",
                            subtitle = "Name, institution, card settings",
                            onClick = { dialog = DetailDialog.Edit },
                        )
                        IconActionRow(
                            icon = androidx.compose.material.icons.Icons.Rounded.AccountBalance,
                            title = "Adjust balance",
                            subtitle = "Creates an auditable adjustment record",
                            onClick = { dialog = DetailDialog.Adjust },
                        )
                        IconActionRow(
                            icon = androidx.compose.material.icons.Icons.Rounded.Share,
                            title = "Export activity",
                            subtitle = "Share account transactions as CSV",
                            onClick = { shareAccountCsv(context, summary.account, state.entries) },
                        )
                        if (summary.account.archivedAt == null) {
                            IconActionRow(
                                icon = androidx.compose.material.icons.Icons.Rounded.Delete,
                                title = "Archive account",
                                subtitle = "Keeps history and hides the account from active totals",
                                onClick = { dialog = DetailDialog.Archive },
                            )
                        } else {
                            IconActionRow(
                                icon = androidx.compose.material.icons.Icons.Rounded.Add,
                                title = "Restore account",
                                subtitle = "Return this account to active totals",
                                onClick = { dialog = DetailDialog.Restore },
                            )
                        }
                        IconActionRow(
                            icon = Icons.Rounded.Delete,
                            title = "Delete account",
                            subtitle = "Only allowed when no financial records reference it",
                            onClick = { dialog = DetailDialog.Delete },
                            tint = MonolithColors.Expense,
                        )
                    }
                }
            }
        }
    }

    val activeAccount = state.summary?.account
    val dialogError = (actionStatus as? ActionStatus.Error)?.message
    when (val active = dialog) {
        DetailDialog.Edit -> if (activeAccount != null) {
            EditAccountDialog(
                account = activeAccount,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                errorMessage = dialogError,
                onSave = { name, institution, type, last4, limit, due ->
                    viewModel.updateDetails(name, institution, type, last4, limit, due)
                },
            )
        }
        DetailDialog.Adjust -> if (activeAccount != null) {
            AdjustBalanceDialog(
                isCreditCard = activeAccount.type == com.monolith.finance.domain.model.AccountType.CREDIT_CARD,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                errorMessage = dialogError,
                onSubmit = { text, note ->
                    viewModel.adjustBalance(text, note, activeAccount.type == com.monolith.finance.domain.model.AccountType.CREDIT_CARD)
                },
            )
        }
        DetailDialog.Transfer -> if (activeAccount != null) {
            TransferDialog(
                accounts = state.activeAccounts,
                fixedFromAccountId = activeAccount.id,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                errorMessage = dialogError,
                onSubmit = { _, to, amount, note, date -> viewModel.transferTo(to, amount, note, date) },
            )
        }
        DetailDialog.LinkInstrument -> InstrumentDialog(
            accounts = state.activeAccounts,
            fixedAccountId = activeAccount?.id,
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
            errorMessage = dialogError,
            onSubmit = { _, label, type, last4, network -> viewModel.linkInstrument(label, type, last4, network) },
        )
        DetailDialog.Archive -> ConfirmDialog(
            title = "Archive account?",
            message = "Moves this account out of active totals while keeping all historical transactions and balance records intact.",
            confirmLabel = "Archive",
            onConfirm = { dialog = null; viewModel.archiveAccount() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        DetailDialog.Restore -> ConfirmDialog(
            title = "Restore account?",
            message = "Returns this account to active totals and creation pickers.",
            confirmLabel = "Restore",
            onConfirm = { dialog = null; viewModel.unarchiveAccount() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        DetailDialog.Delete -> ConfirmDialog(
            title = "Delete this account?",
            message = "Permanent deletion is only allowed when the account has no transactions, instruments, goals, loans or imports. Existing records are never cascade-deleted.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                pendingDeleteAccount = true
                dialog = null
                viewModel.deleteAccount()
            },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        is DetailDialog.DeleteInstrument -> ConfirmDialog(
            title = "Delete payment instrument?",
            message = "Only instruments not referenced by transactions or subscriptions can be deleted.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { dialog = null; viewModel.deleteInstrument(active.id) },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun AccountHero(summary: com.monolith.finance.domain.model.AccountSummary) {
    val account = summary.account
    MonolithCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(accountTypeIcon(account.type), contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${account.institution.ifBlank { account.type.label }} · ${account.type.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.SecondaryText,
                )
                Text(account.name, style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
            }
            account.last4?.let {
                Text("•• $it", style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = MonolithColors.SecondaryText)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Current balance", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
        Spacer(Modifier.height(6.dp))
        AmountText(
            money = summary.balance,
            style = MaterialTheme.typography.displayMedium,
            color = if (summary.balance.isNegative) MonolithColors.Expense else MonolithColors.PrimaryText,
        )
        if (account.type == com.monolith.finance.domain.model.AccountType.CREDIT_CARD) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MonolithColors.OutlineVariant)
            Spacer(Modifier.height(10.dp))
            summary.availableCredit?.let { available ->
                AmountInfoRow("Available credit", available, MonolithColors.Income)
            }
            account.creditLimit?.let { limit ->
                AmountInfoRow("Credit limit", limit)
            }
            account.dueDateEpochDay?.let { due ->
                InfoRow("Next payment due", DateUtils.formatDate(due))
            }
        } else {
            Spacer(Modifier.height(6.dp))
            Text(
                "Derived from opening balance and every signed ledger entry.",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
    }
}

@Composable
private fun InstrumentRow(instrument: PaymentInstrument, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(instrumentIcon(instrument.type), contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(instrument.name, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
            Text(
                text = listOfNotNull(
                    instrument.type.label,
                    instrument.last4?.let { "•• $it" },
                    instrument.network,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        RoundIconButton(
            icon = Icons.Rounded.Delete,
            contentDescription = "Delete instrument",
            onClick = onDelete,
            size = 34.dp,
            tint = MonolithColors.Expense,
        )
    }
}

@Composable
private fun PeriodPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MonolithColors.PrimaryText else MonolithColors.SurfaceElevated)
            .border(1.dp, if (selected) Color.Transparent else MonolithColors.OutlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) MonolithColors.OnPrimary else MonolithColors.SecondaryText, maxLines = 1)
    }
}

@Composable
private fun CashFlowRows(flow: AccountCashFlow) {
    AmountInfoRow("Income received", flow.income, MonolithColors.Income)
    AmountInfoRow("Expenses paid", flow.expenses, MonolithColors.Expense)
    if (flow.refunds.isPositive) AmountInfoRow("Refunds received", flow.refunds, MonolithColors.Income)
    AmountInfoRow("Transfers in", flow.transfersIn)
    AmountInfoRow("Transfers out", flow.transfersOut)
    HorizontalDivider(color = MonolithColors.OutlineVariant, modifier = Modifier.padding(vertical = 6.dp))
    AmountInfoRow(
        label = "Net account movement",
        money = flow.netMovement,
        color = if (flow.netMovement.isNegative) MonolithColors.Expense else MonolithColors.Income,
        signed = true,
    )
}

@Composable
private fun AmountInfoRow(
    label: String,
    money: Money,
    color: Color = MonolithColors.PrimaryText,
    signed: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.SecondaryText)
        AmountText(
            money = money,
            signed = signed,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = color,
        )
    }
}

private fun shareAccountCsv(context: Context, account: Account, entries: List<LedgerEntryDetail>) {
    val csv = buildString {
        appendLine("Date,Type,Amount (INR),Description,Category,Account,Instrument,Note")
        entries.forEach { detail ->
            val e = detail.entry
            val amount = MoneyFormatter.format(Money(abs(e.amount.paise)), showSymbol = false, trimZeroPaise = false)
            fun esc(value: String?): String = "\"${value.orEmpty().replace("\"", "\"\"")}\""
            appendLine(
                listOf(
                    DateUtils.formatDate(e.dateEpochDay),
                    e.kind.label,
                    amount,
                    esc(e.description),
                    esc(detail.categoryName),
                    esc(detail.accountName),
                    esc(detail.instrumentName),
                    esc(e.note),
                ).joinToString(","),
            )
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Monolith account activity — ${account.name}")
        putExtra(Intent.EXTRA_TEXT, csv)
    }
    context.startActivity(Intent.createChooser(intent, "Export account activity"))
}
