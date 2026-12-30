package com.monolith.finance.feature.accounts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.monolith.finance.core.designsystem.ErrorBanner
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithDateField
import com.monolith.finance.core.designsystem.MonolithDropdown
import com.monolith.finance.core.designsystem.MonolithSwitchRow
import com.monolith.finance.core.designsystem.MonolithTextField
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.InstrumentType

@Composable
private fun DialogShell(
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    errorMessage: String?,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MonolithColors.Surface,
            border = BorderStroke(1.dp, MonolithColors.OutlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = MonolithColors.PrimaryText)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
                }
                if (errorMessage != null) ErrorBanner(errorMessage)
                content()
            }
        }
    }
}

@Composable
fun NewAccountDialog(
    onDismiss: () -> Unit,
    errorMessage: String?,
    onSave: (name: String, institution: String, type: AccountType, openingText: String, last4: String?, creditLimitText: String?, dueDateEpochDay: Long?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var institution by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.BANK) }
    var openingText by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var creditLimitText by remember { mutableStateOf("") }
    var hasDueDate by remember { mutableStateOf(false) }
    var dueDate by remember { mutableStateOf(DateUtils.todayEpochDay()) }
    val types = AccountType.entries

    DialogShell(
        title = "New account",
        subtitle = "Opening balance is optional. Leave it blank if you do not know it.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        MonolithTextField(name, { name = it }, "Account name")
        MonolithTextField(institution, { institution = it }, "Institution / provider")
        MonolithDropdown(
            label = "Account type",
            selectedText = type.label,
            options = types.map { it.label },
            onSelect = { index -> types.getOrNull(index)?.let { type = it } },
        )
        MonolithTextField(
            value = openingText,
            onValueChange = { openingText = it },
            label = "Opening balance (₹)",
            placeholder = "Optional",
            keyboardType = KeyboardType.Decimal,
        )
        MonolithTextField(last4, { last4 = it.filter { ch -> ch.isDigit() }.take(4) }, "Last 4 digits (optional)")
        if (type == AccountType.CREDIT_CARD) {
            MonolithTextField(
                value = creditLimitText,
                onValueChange = { creditLimitText = it },
                label = "Credit limit (₹)",
                keyboardType = KeyboardType.Decimal,
            )
            MonolithSwitchRow(
                title = "Set a payment due date",
                subtitle = "Optional reminder day for card payments",
                checked = hasDueDate,
                onCheckedChange = { hasDueDate = it },
            )
            if (hasDueDate) {
                MonolithDateField("Due date", dueDate, { dueDate = it })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = "Save account",
                onClick = {
                    onSave(
                        name,
                        institution,
                        type,
                        openingText,
                        last4.takeIf { it.isNotBlank() },
                        creditLimitText.takeIf { it.isNotBlank() },
                        if (type == AccountType.CREDIT_CARD && hasDueDate) dueDate else null,
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun EditAccountDialog(
    account: Account,
    onDismiss: () -> Unit,
    errorMessage: String?,
    onSave: (name: String, institution: String, type: AccountType, last4: String?, creditLimitText: String?, dueDateEpochDay: Long?) -> Unit,
) {
    var name by remember(account.id) { mutableStateOf(account.name) }
    var institution by remember(account.id) { mutableStateOf(account.institution) }
    var type by remember(account.id) { mutableStateOf(account.type) }
    var last4 by remember(account.id) { mutableStateOf(account.last4.orEmpty()) }
    var creditLimitText by remember(account.id) {
        mutableStateOf(account.creditLimit?.let { MoneyFormatter.format(it, showSymbol = false, trimZeroPaise = true).replace(",", "") }.orEmpty())
    }
    var hasDueDate by remember(account.id) { mutableStateOf(account.dueDateEpochDay != null) }
    var dueDate by remember(account.id) { mutableStateOf(account.dueDateEpochDay ?: DateUtils.todayEpochDay()) }
    val types = AccountType.entries

    DialogShell(
        title = "Edit account",
        subtitle = "Update naming and card settings. Use Adjust balance for real balance corrections.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        MonolithTextField(name, { name = it }, "Account name")
        MonolithTextField(institution, { institution = it }, "Institution / provider")
        MonolithDropdown(
            label = "Account type",
            selectedText = type.label,
            options = types.map { it.label },
            onSelect = { index -> types.getOrNull(index)?.let { type = it } },
        )
        MonolithTextField(last4, { last4 = it.filter { ch -> ch.isDigit() }.take(4) }, "Last 4 digits")
        if (type == AccountType.CREDIT_CARD) {
            MonolithTextField(creditLimitText, { creditLimitText = it }, "Credit limit (₹)", keyboardType = KeyboardType.Decimal)
            MonolithSwitchRow(
                title = "Set a payment due date",
                subtitle = null,
                checked = hasDueDate,
                onCheckedChange = { hasDueDate = it },
            )
            if (hasDueDate) MonolithDateField("Due date", dueDate, { dueDate = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = "Save changes",
                onClick = {
                    onSave(
                        name,
                        institution,
                        type,
                        last4.takeIf { it.isNotBlank() },
                        creditLimitText.takeIf { it.isNotBlank() },
                        if (type == AccountType.CREDIT_CARD && hasDueDate) dueDate else null,
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun AdjustBalanceDialog(
    isCreditCard: Boolean,
    onDismiss: () -> Unit,
    errorMessage: String?,
    onSubmit: (inputText: String, note: String) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    DialogShell(
        title = "Adjust balance",
        subtitle = if (isCreditCard) {
            "Enter the current outstanding amount. A signed adjustment entry preserves the audit trail."
        } else {
            "New reconciled balance (₹). A signed adjustment entry preserves the audit trail."
        },
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        MonolithTextField(
            value = amount,
            onValueChange = { amount = it },
            label = if (isCreditCard) "Outstanding amount (₹)" else "New reconciled balance (₹)",
            keyboardType = KeyboardType.Decimal,
        )
        MonolithTextField(note, { note = it }, "Audit note", singleLine = false)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton("Record adjustment", { onSubmit(amount, note) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun TransferDialog(
    accounts: List<Account>,
    fixedFromAccountId: Long? = null,
    onDismiss: () -> Unit,
    errorMessage: String?,
    onSubmit: (fromId: Long?, toId: Long?, amountText: String, note: String, dateEpochDay: Long) -> Unit,
) {
    val active = accounts.filter { it.archivedAt == null }
    var fromId by remember { mutableStateOf(fixedFromAccountId ?: active.firstOrNull()?.id) }
    var toId by remember { mutableStateOf(active.firstOrNull { it.id != fromId }?.id) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(DateUtils.todayEpochDay()) }

    DialogShell(
        title = "Transfer funds",
        subtitle = "Never counted as income or expenditure. Paired entries are written atomically.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        if (active.size < 2) {
            ErrorBanner("At least two active accounts are required for a transfer.")
        }
        if (fixedFromAccountId == null) {
            MonolithDropdown(
                label = "From account",
                selectedText = active.firstOrNull { it.id == fromId }?.name ?: "Select account",
                options = active.map { it.name },
                onSelect = { index ->
                    fromId = active.getOrNull(index)?.id
                    if (toId == fromId) toId = active.firstOrNull { it.id != fromId }?.id
                },
            )
        } else {
            Text(
                text = "From: ${active.firstOrNull { it.id == fromId }?.name ?: "Account"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MonolithColors.PrimaryText,
            )
        }
        val targets = active.filter { it.id != fromId }
        MonolithDropdown(
            label = "To account",
            selectedText = targets.firstOrNull { it.id == toId }?.name ?: "Select destination",
            options = targets.map { it.name },
            onSelect = { index -> toId = targets.getOrNull(index)?.id },
        )
        MonolithTextField(amount, { amount = it }, "Amount (₹)", keyboardType = KeyboardType.Decimal)
        MonolithDateField("Date", date, { date = it })
        MonolithTextField(note, { note = it }, "Note (optional)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = "Confirm transfer",
                onClick = { onSubmit(fromId, toId, amount, note, date) },
                enabled = active.size >= 2,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun InstrumentDialog(
    accounts: List<Account>,
    fixedAccountId: Long? = null,
    onDismiss: () -> Unit,
    errorMessage: String?,
    onSubmit: (accountId: Long?, label: String, type: InstrumentType, last4: String?, network: String?) -> Unit,
) {
    val active = accounts.filter { it.archivedAt == null }
    var accountId by remember { mutableStateOf(fixedAccountId ?: active.firstOrNull()?.id) }
    var type by remember { mutableStateOf(InstrumentType.UPI) }
    var label by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var network by remember { mutableStateOf("") }
    val types = InstrumentType.entries

    DialogShell(
        title = "Link payment instrument",
        subtitle = "Instruments are metadata linked to an account and never create a separate balance.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        if (fixedAccountId == null) {
            MonolithDropdown(
                label = "Linked account",
                selectedText = active.firstOrNull { it.id == accountId }?.name ?: "Select account",
                options = active.map { it.name },
                onSelect = { index -> accountId = active.getOrNull(index)?.id },
            )
        } else {
            Text(
                text = "Linked to: ${active.firstOrNull { it.id == fixedAccountId }?.name ?: "Account"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MonolithColors.PrimaryText,
            )
        }
        MonolithDropdown(
            label = "Instrument type",
            selectedText = type.label,
            options = types.map { it.label },
            onSelect = { index -> types.getOrNull(index)?.let { type = it } },
        )
        MonolithTextField(label, { label = it }, if (type == InstrumentType.UPI) "UPI handle or label" else "Card or account label")
        MonolithTextField(last4, { last4 = it.filter { ch -> ch.isDigit() }.take(4) }, "Last 4 digits (optional)")
        MonolithTextField(network, { network = it }, "Network / provider (optional)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                "Save instrument",
                {
                    onSubmit(
                        accountId,
                        label,
                        type,
                        last4.takeIf { it.isNotBlank() },
                        network.takeIf { it.isNotBlank() },
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
