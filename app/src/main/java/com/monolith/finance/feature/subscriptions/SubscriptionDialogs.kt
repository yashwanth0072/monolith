package com.monolith.finance.feature.subscriptions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.monolith.finance.core.datetime.IntervalUnit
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
import com.monolith.finance.domain.model.BillingCycle
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionOccurrence

@Composable
private fun SubscriptionDialogShell(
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
fun SubscriptionFormDialog(
    existing: Subscription? = null,
    categories: List<Category>,
    accounts: List<Account>,
    instruments: List<PaymentInstrument>,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        provider: String?,
        amountText: String,
        categoryId: Long?,
        cycle: BillingCycle,
        customUnit: IntervalUnit?,
        customCountText: String?,
        startDateEpochDay: Long,
        accountId: Long?,
        instrumentId: Long?,
        autoRenew: Boolean,
        notes: String?,
    ) -> Unit,
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var provider by remember(existing?.id) { mutableStateOf(existing?.provider.orEmpty()) }
    var amountText by remember(existing?.id) {
        mutableStateOf(existing?.amount?.let { MoneyFormatter.format(it, showSymbol = false, trimZeroPaise = true).replace(",", "") }.orEmpty())
    }
    var categoryId by remember(existing?.id) { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id) }
    var cycle by remember(existing?.id) { mutableStateOf(existing?.billingCycle ?: BillingCycle.MONTHLY) }
    var customUnit by remember(existing?.id) { mutableStateOf(existing?.intervalUnit ?: IntervalUnit.MONTH) }
    var customCountText by remember(existing?.id) { mutableStateOf(existing?.intervalCount?.toString() ?: "1") }
    var startDate by remember(existing?.id) { mutableStateOf(existing?.startDateEpochDay ?: DateUtils.todayEpochDay()) }
    var accountId by remember(existing?.id) { mutableStateOf(existing?.accountId) }
    var instrumentId by remember(existing?.id) { mutableStateOf(existing?.instrumentId) }
    var autoRenew by remember(existing?.id) { mutableStateOf(existing?.autoRenew ?: true) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }

    val cycles = BillingCycle.entries
    val units = IntervalUnit.entries
    val activeAccounts = accounts.filter { it.archivedAt == null }
    val activeInstruments = instruments.filter { it.archivedAt == null }

    SubscriptionDialogShell(
        title = if (existing == null) "New subscription" else "Edit subscription",
        subtitle = "Scheduled subscriptions never count as expenses until a payment occurrence is confirmed. Custom cycles use deterministic anchor dates with month-end and leap-year clamping.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        MonolithTextField(name, { name = it }, "Service name")
        MonolithTextField(provider, { provider = it }, "Provider (optional)")
        MonolithTextField(amountText, { amountText = it }, "Billing amount (₹)", keyboardType = KeyboardType.Decimal)
        MonolithDropdown(
            label = "Category",
            selectedText = categories.firstOrNull { it.id == categoryId }?.name ?: "Select expense category",
            options = categories.map { it.name },
            onSelect = { index -> categoryId = categories.getOrNull(index)?.id },
        )
        MonolithDropdown(
            label = "Billing cycle",
            selectedText = cycle.label,
            options = cycles.map { it.label },
            onSelect = { index -> cycles.getOrNull(index)?.let { cycle = it } },
        )
        if (cycle == BillingCycle.CUSTOM) {
            MonolithDropdown(
                label = "Repeat every (unit)",
                selectedText = customUnit.label(1),
                options = units.map { it.label(1) },
                onSelect = { index -> units.getOrNull(index)?.let { customUnit = it } },
            )
            MonolithTextField(
                value = customCountText,
                onValueChange = { customCountText = it.filter { ch -> ch.isDigit() } },
                label = "Interval count",
                keyboardType = KeyboardType.Number,
            )
            Text(
                "Occurrences are computed from the anchor date (month-end dated anchors clamp to the last day of the target month; leap years clamp Feb 29 to Feb 28 and recover on leap years).",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        MonolithDateField(if (existing == null) "Next renewal / anchor date" else "Anchor / start date", startDate, { startDate = it })
        MonolithDropdown(
            label = "Payment account (optional)",
            selectedText = activeAccounts.firstOrNull { it.id == accountId }?.name ?: "No default account",
            options = listOf("No default account") + activeAccounts.map { it.name },
            onSelect = { index -> accountId = if (index == 0) null else activeAccounts.getOrNull(index - 1)?.id },
        )
        MonolithDropdown(
            label = "Payment method (optional)",
            selectedText = activeInstruments.firstOrNull { it.id == instrumentId }?.name ?: "No payment instrument",
            options = listOf("No payment instrument") + activeInstruments.map { it.name },
            onSelect = { index -> instrumentId = if (index == 0) null else activeInstruments.getOrNull(index - 1)?.id },
        )
        MonolithSwitchRow(
            title = "Auto-renewal",
            subtitle = "Recorded preference; no automatic charge is ever created",
            checked = autoRenew,
            onCheckedChange = { autoRenew = it },
        )
        MonolithTextField(notes, { notes = it }, "Notes (optional)", singleLine = false)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = if (existing == null) "Save subscription" else "Save changes",
                onClick = {
                    onSave(
                        name,
                        provider.takeIf { it.isNotBlank() },
                        amountText,
                        categoryId,
                        cycle,
                        if (cycle == BillingCycle.CUSTOM) customUnit else null,
                        if (cycle == BillingCycle.CUSTOM) customCountText else null,
                        startDate,
                        accountId,
                        instrumentId,
                        autoRenew,
                        notes.takeIf { it.isNotBlank() },
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ConfirmPaymentDialog(
    subscriptionName: String,
    pendingOccurrences: List<SubscriptionOccurrence>,
    accounts: List<Account>,
    instruments: List<PaymentInstrument>,
    preselectOccurrenceId: Long? = null,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (occurrenceId: Long?, accountId: Long?, instrumentId: Long?, dateEpochDay: Long, note: String?) -> Unit,
) {
    val activeAccounts = accounts.filter { it.archivedAt == null }
    val activeInstruments = instruments.filter { it.archivedAt == null }
    var selectedOccurrenceId by remember {
        mutableStateOf(
            preselectOccurrenceId ?: pendingOccurrences.firstOrNull()?.id,
        )
    }
    var accountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var instrumentId by remember { mutableStateOf<Long?>(null) }
    var date by remember { mutableStateOf(DateUtils.todayEpochDay()) }
    var note by remember { mutableStateOf("") }

    SubscriptionDialogShell(
        title = "Mark as paid",
        subtitle = "$subscriptionName · confirming creates exactly one expense linked to this occurrence. Scheduled occurrences never count until confirmed.",
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        if (pendingOccurrences.isEmpty()) {
            ErrorBanner("There are no pending occurrences to confirm.")
        }
        val occurrenceOptions = pendingOccurrences.map {
            "${DateUtils.formatDate(it.dueDateEpochDay)} · ${MoneyFormatter.format(it.amount)}"
        }
        MonolithDropdown(
            label = "Occurrence",
            selectedText = pendingOccurrences.firstOrNull { it.id == selectedOccurrenceId }?.let {
                "${DateUtils.formatDate(it.dueDateEpochDay)} · ${MoneyFormatter.format(it.amount)}"
            } ?: "Select occurrence",
            options = occurrenceOptions,
            onSelect = { index -> selectedOccurrenceId = pendingOccurrences.getOrNull(index)?.id },
        )
        MonolithDropdown(
            label = "Payment account",
            selectedText = activeAccounts.firstOrNull { it.id == accountId }?.name ?: "Select account",
            options = activeAccounts.map { it.name },
            onSelect = { index -> accountId = activeAccounts.getOrNull(index)?.id },
        )
        MonolithDropdown(
            label = "Payment instrument (optional)",
            selectedText = activeInstruments.firstOrNull { it.id == instrumentId }?.name ?: "No payment instrument",
            options = listOf("No payment instrument") + activeInstruments.map { it.name },
            onSelect = { index -> instrumentId = if (index == 0) null else activeInstruments.getOrNull(index - 1)?.id },
        )
        MonolithDateField("Payment date", date, { date = it })
        MonolithTextField(note, { note = it }, "Note (optional)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = "Confirm payment",
                onClick = { onConfirm(selectedOccurrenceId, accountId, instrumentId, date, note.takeIf { it.isNotBlank() }) },
                enabled = pendingOccurrences.isNotEmpty() && accountId != null,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun IntervalUnit.label(count: Int): String = when (this) {
    IntervalUnit.DAY -> if (count == 1) "Day" else "Days"
    IntervalUnit.WEEK -> if (count == 1) "Week" else "Weeks"
    IntervalUnit.MONTH -> if (count == 1) "Month" else "Months"
    IntervalUnit.YEAR -> if (count == 1) "Year" else "Years"
}
