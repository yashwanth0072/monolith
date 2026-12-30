package com.monolith.finance.feature.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wallet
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.AccountSummary
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.PaymentInstrument

private sealed interface AccountsDialog {
    data object NewAccount : AccountsDialog
    data class Transfer(val fromId: Long? = null) : AccountsDialog
    data class LinkInstrument(val accountId: Long? = null) : AccountsDialog
    data class Archive(val account: Account) : AccountsDialog
    data class Delete(val account: Account) : AccountsDialog
}

@Composable
fun AccountsScreen(
    onBack: () -> Unit,
    onOpenAccount: (Long) -> Unit,
    onOpenInstruments: () -> Unit,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<AccountsDialog?>(null) }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            dialog = null
            viewModel.clearActionStatus()
        }
    }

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
                Text("Accounts", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Your money", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
            RoundIconButton(icon = Icons.Rounded.Add, contentDescription = "Add account", onClick = { dialog = AccountsDialog.NewAccount })
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            val error = (actionStatus as? ActionStatus.Error)?.message
            if (error != null && dialog == null) {
                ErrorBanner(error)
            }

            if (state.loading) {
                Spacer(Modifier.height(24.dp))
            } else if (state.activeSummaries.isEmpty() && state.archivedSummaries.isEmpty()) {
                MonolithCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Rounded.AccountBalance,
                        title = "No accounts yet",
                        subtitle = "Start with a bank account, wallet or cash balance. Opening balance is optional — you can always adjust it later with an audit note.",
                        actionLabel = "Add account",
                        onAction = { dialog = AccountsDialog.NewAccount },
                    )
                }
            } else {
                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
                    Text("Net financial position", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(8.dp))
                    AmountText(
                        money = state.netPosition,
                        style = MaterialTheme.typography.displayMedium,
                        color = if (state.netPosition.isNegative) MonolithColors.Expense else MonolithColors.PrimaryText,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${state.activeSummaries.size} active account${if (state.activeSummaries.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total assets", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                            Spacer(Modifier.height(4.dp))
                            AmountText(state.totalAssets, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Income)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total liabilities", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                            Spacer(Modifier.height(4.dp))
                            AmountText(state.totalLiabilities, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Expense)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    SecondaryButton(
                        text = "Transfer between accounts",
                        onClick = { dialog = AccountsDialog.Transfer() },
                        leadingIcon = Icons.Rounded.SwapHoriz,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.activeSummaries.size >= 2,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Accounts",
                        actionLabel = "Add",
                        onAction = { dialog = AccountsDialog.NewAccount },
                    )
                    state.activeSummaries.forEach { summary ->
                        AccountCard(summary = summary, onClick = { onOpenAccount(summary.account.id) })
                    }
                }

                val activeInstruments = state.allInstruments.filter { it.archivedAt == null }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Payment instruments",
                        actionLabel = "Link",
                        onAction = { dialog = AccountsDialog.LinkInstrument() },
                    )
                    MonolithCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (activeInstruments.isEmpty()) {
                            Text(
                                text = "Cards and UPI handles link to an account without creating a separate balance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                            SecondaryButton(
                                text = "Link payment instrument",
                                onClick = { dialog = AccountsDialog.LinkInstrument() },
                                leadingIcon = Icons.Rounded.Add,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                        } else {
                            activeInstruments.forEachIndexed { index, instrument ->
                                val accountName = state.accounts.firstOrNull { it.id == instrument.linkedAccountId }?.name
                                IconActionRow(
                                    icon = instrumentIcon(instrument.type),
                                    title = instrument.name,
                                    subtitle = listOfNotNull(instrument.type.label, accountName).joinToString(" · "),
                                    onClick = { onOpenAccount(instrument.linkedAccountId) },
                                )
                                if (index < activeInstruments.lastIndex) {
                                    HorizontalDivider(color = MonolithColors.OutlineVariant)
                                }
                            }
                        }
                    }
                    TextButton(onClick = onOpenInstruments, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text("Manage all instruments", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                    }
                }

                if (state.recentTransfers.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Recent transfers", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                        Text(
                            "Excluded from income & spend",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.SecondaryText,
                        )
                        MonolithCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                        ) {
                            state.recentTransfers.forEachIndexed { index, transfer ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${transfer.fromName} → ${transfer.toName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MonolithColors.PrimaryText,
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                DateUtils.formatShortDate(transfer.dateEpochDay),
                                                transfer.note,
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MonolithColors.SecondaryText,
                                        )
                                    }
                                    AmountText(transfer.amount, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (index < state.recentTransfers.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                            }
                        }
                    }
                }

                if (state.archivedSummaries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Archived accounts")
                        MonolithCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            state.archivedSummaries.forEachIndexed { index, summary ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenAccount(summary.account.id) }
                                        .padding(vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(summary.account.name, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.SecondaryText)
                                        Text(
                                            "${summary.account.institution} · Archived",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MonolithColors.MutedText,
                                        )
                                    }
                                    AmountText(
                                        money = summary.balance,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MonolithColors.SecondaryText,
                                    )
                                }
                                if (index < state.archivedSummaries.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    val dialogError = (actionStatus as? ActionStatus.Error)?.message
    when (val active = dialog) {
        AccountsDialog.NewAccount -> NewAccountDialog(
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
            errorMessage = dialogError,
            onSave = { name, institution, type, opening, last4, limit, due ->
                viewModel.createAccount(name, institution, type, opening, last4, limit, due)
            },
        )
        is AccountsDialog.Transfer -> TransferDialog(
            accounts = state.accounts,
            fixedFromAccountId = active.fromId,
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
            errorMessage = dialogError,
            onSubmit = { from, to, amount, note, date -> viewModel.transfer(from, to, amount, note, date) },
        )
        is AccountsDialog.LinkInstrument -> InstrumentDialog(
            accounts = state.accounts,
            fixedAccountId = active.accountId,
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
            errorMessage = dialogError,
            onSubmit = { accountId, label, type, last4, network -> viewModel.linkInstrument(accountId, label, type, last4, network) },
        )
        is AccountsDialog.Archive -> ConfirmDialog(
            title = "Archive account?",
            message = "Moves this account out of active totals while keeping all historical transactions and balance records intact.",
            confirmLabel = "Archive",
            onConfirm = {
                dialog = null
                viewModel.archiveAccount(active.account.id)
            },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        is AccountsDialog.Delete -> ConfirmDialog(
            title = "Delete account?",
            message = "An account can only be deleted when it has no transactions, instruments, goals, loans or imports. Otherwise archive it.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                dialog = null
                viewModel.deleteAccount(active.account.id)
            },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun AccountCard(summary: AccountSummary, onClick: () -> Unit) {
    val account = summary.account
    MonolithCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(accountTypeIcon(account.type), contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(account.name, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                Text(
                    text = listOfNotNull(
                        account.institution.takeIf { it.isNotBlank() },
                        account.type.label,
                        account.last4?.let { "•• $it" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                AmountText(
                    money = summary.balance,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (summary.balance.isNegative) MonolithColors.Expense else MonolithColors.PrimaryText,
                )
                val subtitle = when {
                    account.type == AccountType.CREDIT_CARD && summary.availableCredit != null -> "Available credit"
                    summary.instrumentCount > 0 -> "${summary.instrumentCount} instrument${if (summary.instrumentCount == 1) "" else "s"}"
                    else -> ""
                }
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedText)
                }
            }
        }
    }
}

fun accountTypeIcon(type: AccountType): ImageVector = when (type) {
    AccountType.BANK -> Icons.Rounded.AccountBalance
    AccountType.CASH -> Icons.Rounded.Wallet
    AccountType.WALLET -> Icons.Rounded.Wallet
    AccountType.SAVINGS -> Icons.Rounded.Savings
    AccountType.CREDIT_CARD -> Icons.Rounded.CreditCard
    AccountType.OTHER -> Icons.Rounded.Payments
}

fun instrumentIcon(type: InstrumentType): ImageVector = when (type) {
    InstrumentType.CREDIT_CARD, InstrumentType.DEBIT_CARD -> Icons.Rounded.CreditCard
    InstrumentType.UPI, InstrumentType.BANK_ACCOUNT -> Icons.Rounded.AccountBalance
    InstrumentType.WALLET, InstrumentType.CASH -> Icons.Rounded.Wallet
}
