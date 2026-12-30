package com.monolith.finance.feature.loans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.Loan
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanSummary

@Composable
private fun LoanDialogShell(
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
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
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
private fun LoanDirectionPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MonolithColors.PrimaryText else MonolithColors.SurfaceElevated)
            .border(1.dp, if (selected) Color.Transparent else MonolithColors.OutlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) MonolithColors.OnPrimary else MonolithColors.SecondaryText, maxLines = 1)
    }
}

fun bpsToPercentText(bps: Int?): String {
    if (bps == null) return ""
    if (bps == 0) return "0"
    val whole = bps / 100
    val frac = bps % 100
    return if (frac == 0) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
}

fun bpsLabel(bps: Int?): String {
    if (bps == null || bps == 0) return "Interest-free"
    val whole = bps / 100
    val frac = bps % 100
    return if (frac == 0) "$whole% p.a." else "$whole.${frac.toString().padStart(2, '0')}% p.a."
}

@Composable
fun LoanFormDialog(
    existing: Loan? = null,
    accounts: List<Account>,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        personName: String,
        direction: LoanDirection,
        principalText: String,
        accountId: Long?,
        startDateEpochDay: Long,
        dueDateEpochDay: Long?,
        interestRateText: String?,
        notes: String?,
    ) -> Unit,
) {
    val activeAccounts = accounts.filter { it.archivedAt == null }
    var direction by remember(existing?.id) { mutableStateOf(existing?.direction ?: LoanDirection.LENT) }
    var personName by remember(existing?.id) { mutableStateOf(existing?.personName.orEmpty()) }
    var principalText by remember(existing?.id) {
        mutableStateOf(existing?.principal?.let { MoneyFormatter.format(it, showSymbol = false, trimZeroPaise = true).replace(",", "") }.orEmpty())
    }
    var accountId by remember(existing?.id) { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var startDate by remember(existing?.id) { mutableStateOf(existing?.startDateEpochDay ?: DateUtils.todayEpochDay()) }
    var hasDueDate by remember(existing?.id) { mutableStateOf(existing?.dueDateEpochDay != null) }
    var dueDate by remember(existing?.id) { mutableStateOf(existing?.dueDateEpochDay ?: (DateUtils.todayEpochDay() + 30)) }
    var interestText by remember(existing?.id) { mutableStateOf(bpsToPercentText(existing?.interestRateBps)) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }

    LoanDialogShell(
        title = if (existing == null) "New loan entry" else "Edit loan details",
        subtitle = "Loans are separate from income and spending. Principal and interest remain individually identifiable, and disbursements affect account balances without inflating income.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        if (existing == null) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LoanDirectionPill("I lent money", direction == LoanDirection.LENT) { direction = LoanDirection.LENT }
                LoanDirectionPill("I borrowed", direction == LoanDirection.BORROWED) { direction = LoanDirection.BORROWED }
            }
            MonolithTextField(
                personName,
                { personName = it },
                if (direction == LoanDirection.LENT) "Person's name" else "Lender's name",
            )
            MonolithTextField(principalText, { principalText = it }, "Amount (₹)", keyboardType = KeyboardType.Decimal)
            MonolithDropdown(
                label = if (direction == LoanDirection.LENT) "Source account" else "Receiving account",
                selectedText = activeAccounts.firstOrNull { it.id == accountId }?.name ?: "Select account",
                options = activeAccounts.map { it.name },
                onSelect = { index -> accountId = activeAccounts.getOrNull(index)?.id },
            )
            MonolithDateField("Start date", startDate, { startDate = it })
        } else {
            Text("Direction: ${existing.direction.label}", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
            MonolithTextField(
                personName,
                { personName = it },
                if (existing.direction == LoanDirection.LENT) "Person's name" else "Lender's name",
            )
        }
        MonolithSwitchRow(
            title = "Set a due date",
            subtitle = "Optional reminder of when repayment is expected",
            checked = hasDueDate,
            onCheckedChange = { hasDueDate = it },
        )
        if (hasDueDate) {
            MonolithDateField("Due date", dueDate, { dueDate = it })
        }
        MonolithTextField(
            value = interestText,
            onValueChange = { interestText = it },
            label = "Annual interest rate % (optional)",
            placeholder = "Leave blank for interest-free",
            keyboardType = KeyboardType.Decimal,
        )
        MonolithTextField(notes, { notes = it }, "Notes (optional)", singleLine = false)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = if (existing == null) "Save loan" else "Save changes",
                onClick = {
                    onSave(
                        personName,
                        direction,
                        principalText,
                        accountId,
                        startDate,
                        if (hasDueDate) dueDate else null,
                        interestText.takeIf { it.isNotBlank() },
                        notes.takeIf { it.isNotBlank() },
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun RepaymentDialog(
    summary: LoanSummary,
    accounts: List<Account>,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (principalText: String, interestText: String, accountId: Long?, dateEpochDay: Long, note: String?) -> Unit,
) {
    val activeAccounts = accounts.filter { it.archivedAt == null }
    val lent = summary.loan.direction == LoanDirection.LENT
    var principalText by remember { mutableStateOf("") }
    var interestText by remember { mutableStateOf("") }
    var accountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var date by remember { mutableStateOf(DateUtils.todayEpochDay()) }
    var note by remember { mutableStateOf("") }

    LoanDialogShell(
        title = "Record repayment",
        subtitle = "Updates the loan balance and linked account directly without counting as ordinary income or expenditure.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                text = "Outstanding: ${MoneyFormatter.format(summary.outstanding)}",
                style = MaterialTheme.typography.labelMedium,
                color = MonolithColors.SecondaryText,
            )
            if (summary.outstanding.isPositive) {
                TextButton(
                    onClick = {
                        principalText = MoneyFormatter.format(summary.outstanding, showSymbol = false, trimZeroPaise = true).replace(",", "")
                        interestText = ""
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                ) {
                    Text("Full balance", style = MaterialTheme.typography.labelMedium, color = MonolithColors.PrimaryText)
                }
            }
        }
        MonolithTextField(principalText, { principalText = it }, "Principal amount (₹)", keyboardType = KeyboardType.Decimal)
        MonolithTextField(interestText, { interestText = it }, "Interest amount (₹, optional)", keyboardType = KeyboardType.Decimal)
        MonolithDropdown(
            label = if (lent) "Receiving account" else "Payment account",
            selectedText = activeAccounts.firstOrNull { it.id == accountId }?.name ?: "Select account",
            options = activeAccounts.map { it.name },
            onSelect = { index -> accountId = activeAccounts.getOrNull(index)?.id },
        )
        MonolithDateField("Repayment date", date, { date = it })
        MonolithTextField(note, { note = it }, "Notes (optional)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                "Save repayment",
                { onSave(principalText, interestText, accountId, date, note.takeIf { it.isNotBlank() }) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
