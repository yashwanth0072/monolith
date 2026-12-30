package com.monolith.finance.feature.transactions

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.common.ActionStatus
import com.monolith.finance.core.designsystem.ErrorBanner
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithDateField
import com.monolith.finance.core.designsystem.MonolithDropdown
import com.monolith.finance.core.designsystem.MonolithSwitchRow
import com.monolith.finance.core.designsystem.MonolithTextField
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.TransactionTypeOption
import java.math.BigDecimal

@Composable
fun AddTransactionScreen(
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onOpenAccounts: () -> Unit,
    viewModel: TransactionEditorViewModel = hiltViewModel(),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val lookup by viewModel.lookup.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            viewModel.clearActionStatus()
            onSaved()
        }
    }

    val editing = form.editingEntryId > 0L
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(icon = Icons.Rounded.Close, contentDescription = "Close", onClick = onClose)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (editing) "Edit entry" else "New entry",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MonolithColors.PrimaryText,
                )
                Text(
                    text = if (editing) "Update this ${form.type.label.lowercase()}" else "Record money with clear intent",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            TextButton(
                onClick = viewModel::save,
                enabled = actionStatus != ActionStatus.Working,
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(
                    text = if (actionStatus == ActionStatus.Working) "Saving…" else "Save",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MonolithColors.PrimaryText,
                )
            }
        }

        if (lookup.loaded && lookup.accounts.isEmpty()) {
            ErrorBanner("Create an account before recording transactions. Opening balance is optional.")
            SecondaryButton(text = "Manage accounts", onClick = onOpenAccounts, modifier = Modifier.fillMaxWidth())
        }

        if (!editing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TransactionTypeOption.entries.forEach { type ->
                    SelectablePill(
                        text = type.label,
                        selected = form.type == type,
                        onClick = { viewModel.selectType(type) },
                    )
                }
            }
        }

        val amountLabel = when (form.type) {
            TransactionTypeOption.EXPENSE -> "Expense amount"
            TransactionTypeOption.INCOME -> "Income amount"
            TransactionTypeOption.TRANSFER -> "Transfer amount"
            TransactionTypeOption.REFUND -> "Refund amount"
            TransactionTypeOption.ADJUSTMENT -> "Adjustment amount"
            TransactionTypeOption.LOAN_LEND -> "Amount lent"
            TransactionTypeOption.LOAN_BORROW -> "Amount borrowed"
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(amountLabel, style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "₹${form.amountText.ifEmpty { "0" }}",
                style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                color = if (form.amountText.isEmpty()) MonolithColors.MutedText else MonolithColors.PrimaryText,
                textAlign = TextAlign.Center,
            )
            if (form.amountText.contains(".")) {
                val preview = MoneyFormatter.parseInput(form.amountText)
                if (preview != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = MoneyFormatter.format(preview),
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                    )
                }
            }
        }

        val errorMessage = form.errorMessage ?: (actionStatus as? ActionStatus.Error)?.message
        if (errorMessage != null) {
            ErrorBanner(errorMessage)
        }

        Keypad(onKey = viewModel::inputKey)

        MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            Text(
                text = "Entry details",
                style = MaterialTheme.typography.titleMedium,
                color = MonolithColors.PrimaryText,
            )
            Spacer(Modifier.height(14.dp))

            when (form.type) {
                TransactionTypeOption.EXPENSE, TransactionTypeOption.INCOME -> {
                    val kind = if (form.type == TransactionTypeOption.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                    val cats = lookup.categories.filter { it.kind == kind }
                    AccountDropdown(lookup, form.accountId, "Account", viewModel::setAccountId)
                    Spacer(Modifier.height(12.dp))
                    MonolithDropdown(
                        label = "Category",
                        selectedText = cats.firstOrNull { it.id == form.categoryId }?.name ?: "Select category",
                        options = cats.map { it.name },
                        onSelect = { index -> viewModel.setCategoryId(cats.getOrNull(index)?.id) },
                    )
                    Spacer(Modifier.height(12.dp))
                    MonolithDateField("Date", form.dateEpochDay, viewModel::setDate)
                    Spacer(Modifier.height(12.dp))
                    MonolithTextField(
                        value = form.description,
                        onValueChange = viewModel::setDescription,
                        label = if (form.type == TransactionTypeOption.EXPENSE) "Merchant / description" else "Source / description",
                    )
                    Spacer(Modifier.height(12.dp))
                    MonolithTextField(
                        value = form.note,
                        onValueChange = viewModel::setNote,
                        label = "Notes (optional)",
                        singleLine = false,
                    )
                    Spacer(Modifier.height(12.dp))
                    InstrumentDropdown(lookup, form.instrumentId, viewModel::setInstrumentId)
                }
                TransactionTypeOption.TRANSFER -> {
                    AccountDropdown(lookup, form.accountId, "From account", viewModel::setAccountId)
                    Spacer(Modifier.height(12.dp))
                    val targets = lookup.accounts.filter { it.id != form.accountId }
                    MonolithDropdown(
                        label = "To account",
                        selectedText = targets.firstOrNull { it.id == form.toAccountId }?.let { accountLabel(it.name, it.last4) } ?: "Select account",
                        options = targets.map { accountLabel(it.name, it.last4) },
                        onSelect = { index -> viewModel.setToAccountId(targets.getOrNull(index)?.id) },
                    )
                    Spacer(Modifier.height(12.dp))
                    MonolithDateField("Date", form.dateEpochDay, viewModel::setDate)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Transfers move money between your accounts and never count as income or expenditure.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                    )
                    Spacer(Modifier.height(12.dp))
                    MonolithTextField(
                        value = form.note,
                        onValueChange = viewModel::setNote,
                        label = "Note (optional)",
                    )
                }
                TransactionTypeOption.REFUND -> {
                    val refundables = lookup.refundableExpenses
                    if (refundables.isEmpty()) {
                        ErrorBanner("No expenses with a remaining refundable amount were found.")
                    } else {
                        val selectedOriginal = refundables.firstOrNull { it.entryId == form.refundOriginalId }
                        MonolithDropdown(
                            label = "Original expense",
                            selectedText = selectedOriginal?.label ?: "Select expense",
                            options = refundables.map { it.label },
                            onSelect = { index -> viewModel.setRefundOriginal(refundables.getOrNull(index)?.entryId) },
                        )
                        if (selectedOriginal != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Refundable remaining: ${MoneyFormatter.format(selectedOriginal.remaining)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    AccountDropdown(lookup, form.accountId, "Refund to account", viewModel::setAccountId)
                    Spacer(Modifier.height(12.dp))
                    MonolithDateField("Date", form.dateEpochDay, viewModel::setDate)
                    Spacer(Modifier.height(12.dp))
                    MonolithTextField(
                        value = form.note,
                        onValueChange = viewModel::setNote,
                        label = "Notes (optional)",
                        singleLine = false,
                    )
                }
                TransactionTypeOption.ADJUSTMENT -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectablePill("Increase", form.adjustmentIncrease) { viewModel.setAdjustmentIncrease(true) }
                        SelectablePill("Decrease", !form.adjustmentIncrease) { viewModel.setAdjustmentIncrease(false) }
                    }
                    Spacer(Modifier.height(12.dp))
                    AccountDropdown(lookup, form.accountId, "Account", viewModel::setAccountId)
                    Spacer(Modifier.height(12.dp))
                    MonolithDateField("Date", form.dateEpochDay, viewModel::setDate)
                    Spacer(Modifier.height(12.dp))
                    MonolithTextField(
                        value = form.note,
                        onValueChange = viewModel::setNote,
                        label = "Audit note (required)",
                        singleLine = false,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Adjustments reconcile real balances and are excluded from income and spending reports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                    )
                }
                TransactionTypeOption.LOAN_LEND, TransactionTypeOption.LOAN_BORROW -> {
                    MonolithTextField(
                        value = form.loanPersonName,
                        onValueChange = viewModel::setLoanPerson,
                        label = if (form.type == TransactionTypeOption.LOAN_LEND) "Person's name" else "Lender's name",
                    )
                    Spacer(Modifier.height(12.dp))
                    AccountDropdown(
                        lookup = lookup,
                        selectedId = form.accountId,
                        label = if (form.type == TransactionTypeOption.LOAN_LEND) "Source account" else "Receiving account",
                        onSelect = viewModel::setAccountId,
                    )
                    Spacer(Modifier.height(12.dp))
                    MonolithDateField("Start date", form.dateEpochDay, viewModel::setDate)
                    Spacer(Modifier.height(4.dp))
                    MonolithSwitchRow(
                        title = "Set a due date",
                        subtitle = "Optional reminder of when repayment is expected",
                        checked = form.loanHasDueDate,
                        onCheckedChange = viewModel::setLoanHasDueDate,
                    )
                    if (form.loanHasDueDate) {
                        Spacer(Modifier.height(8.dp))
                        MonolithDateField(
                            "Due date",
                            form.loanDueDateEpochDay ?: form.dateEpochDay,
                            viewModel::setLoanDueDate,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    MonolithTextField(
                        value = form.note,
                        onValueChange = viewModel::setNote,
                        label = "Notes (optional)",
                        singleLine = false,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Loan disbursements are not income or spending. Principal and interest are tracked separately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                    )
                }
            }
        }

        PrimaryButton(
            text = if (editing) "Save changes" else "Save entry",
            onClick = viewModel::save,
            enabled = actionStatus != ActionStatus.Working,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun accountLabel(name: String, last4: String?): String =
    if (last4.isNullOrBlank()) name else "$name · •• $last4"

@Composable
private fun AccountDropdown(
    lookup: EditorLookup,
    selectedId: Long?,
    label: String,
    onSelect: (Long?) -> Unit,
) {
    val selected = lookup.accounts.firstOrNull { it.id == selectedId }
    MonolithDropdown(
        label = label,
        selectedText = selected?.let { accountLabel(it.name, it.last4) } ?: "Select account",
        options = lookup.accounts.map { accountLabel(it.name, it.last4) },
        onSelect = { index -> onSelect(lookup.accounts.getOrNull(index)?.id) },
    )
}

@Composable
private fun InstrumentDropdown(
    lookup: EditorLookup,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    val options = listOf("No payment instrument") + lookup.instruments.map { it.name }
    val selected = lookup.instruments.firstOrNull { it.id == selectedId }?.name ?: "No payment instrument"
    MonolithDropdown(
        label = "Payment instrument",
        selectedText = selected,
        options = options,
        onSelect = { index -> onSelect(if (index == 0) null else lookup.instruments.getOrNull(index - 1)?.id) },
    )
}

@Composable
private fun SelectablePill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MonolithColors.PrimaryText else MonolithColors.SurfaceElevated)
            .border(1.dp, if (selected) Color.Transparent else MonolithColors.OutlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MonolithColors.OnPrimary else MonolithColors.SecondaryText,
            maxLines = 1,
        )
    }
}

@Composable
private fun Keypad(onKey: (String) -> Unit) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "BACKSPACE"),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MonolithColors.Surface)
            .border(1.dp, MonolithColors.OutlineVariant, RoundedCornerShape(24.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { key ->
                    val isBackspace = key == "BACKSPACE"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isBackspace) MonolithColors.SurfaceElevated else Color.Transparent)
                            .clickable { onKey(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isBackspace) {
                            Icon(
                                imageVector = Icons.Rounded.Backspace,
                                contentDescription = "Delete digit",
                                tint = MonolithColors.SecondaryText,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                                color = MonolithColors.PrimaryText,
                            )
                        }
                    }
                }
            }
        }
    }
}
