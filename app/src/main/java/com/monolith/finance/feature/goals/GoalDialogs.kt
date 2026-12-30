package com.monolith.finance.feature.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.Goal
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalType

@Composable
private fun GoalDialogShell(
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
private fun TypePill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Column {
        Surface(
            onClick = onClick,
            shape = shape,
            color = if (selected) MonolithColors.PrimaryText else MonolithColors.SurfaceElevated,
            border = if (selected) null else BorderStroke(1.dp, MonolithColors.OutlineVariant),
            modifier = Modifier,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MonolithColors.OnPrimary else MonolithColors.SecondaryText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun GoalFormDialog(
    existing: Goal? = null,
    accounts: List<Account>,
    categories: List<Category>,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        type: GoalType,
        name: String,
        targetText: String,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        categoryId: Long?,
        linkedAccountId: Long?,
        description: String?,
    ) -> Unit,
) {
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: GoalType.SAVINGS) }
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var targetText by remember(existing?.id) {
        mutableStateOf(
            existing?.target?.let { MoneyFormatter.format(it, showSymbol = false, trimZeroPaise = true).replace(",", "") }.orEmpty(),
        )
    }
    var startDate by remember(existing?.id) { mutableStateOf(existing?.startDateEpochDay ?: DateUtils.todayEpochDay()) }
    var hasEndDate by remember(existing?.id) { mutableStateOf(existing?.endDateEpochDay != null) }
    var endDate by remember(existing?.id) { mutableStateOf(existing?.endDateEpochDay ?: DateUtils.todayEpochDay()) }
    var categoryId by remember(existing?.id) { mutableStateOf(existing?.categoryId) }
    var linkedAccountId by remember(existing?.id) { mutableStateOf(existing?.linkedAccountId) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }

    val eligibleAccounts = accounts.filter { it.archivedAt == null && it.type != AccountType.CREDIT_CARD }
    val hasHistory = existing != null

    GoalDialogShell(
        title = if (existing == null) "New goal" else "Edit goal",
        subtitle = when (type) {
            GoalType.SAVINGS -> "Savings goals either track progress without moving money, or link to a real account where funding uses real transfers and explicit earmarks."
            GoalType.SPENDING -> "Spending goals measure real net spending (expenses minus linked refunds) in a date window. They track actual spending against a limit and never hold funds."
            GoalType.ALLOCATION -> "Allocation goals record an intended distribution. Logging allocation progress never creates or moves money."
        },
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        if (existing == null) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GoalType.entries.forEach { option ->
                    TypePill(option.label, type == option) {
                        type = option
                        if (option != GoalType.SPENDING) categoryId = null
                        if (option != GoalType.SAVINGS) linkedAccountId = null
                    }
                }
            }
        } else {
            Text("Goal type: ${existing.type.label}", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
        }
        MonolithTextField(name, { name = it }, "Goal name")
        MonolithTextField(
            value = targetText,
            onValueChange = { targetText = it },
            label = if (type == GoalType.SPENDING) "Spending limit (₹)" else "Target amount (₹)",
            keyboardType = KeyboardType.Decimal,
        )
        MonolithDateField(
            label = if (type == GoalType.SPENDING) "Window start" else "Start date",
            epochDay = startDate,
            onDateChange = { startDate = it },
        )
        MonolithSwitchRow(
            title = if (type == GoalType.SPENDING) "Set a window end date" else "Set a target date",
            subtitle = if (hasEndDate && hasHistory && existing?.linkedAccountId != null) {
                "Linked account cannot change once funding history exists"
            } else null,
            checked = hasEndDate,
            onCheckedChange = { hasEndDate = it },
        )
        if (hasEndDate) {
            MonolithDateField(
                label = if (type == GoalType.SPENDING) "Window end" else "Target date",
                epochDay = endDate,
                onDateChange = { endDate = it },
            )
        }
        if (type == GoalType.SPENDING) {
            val options = categories.map { it.name }
            MonolithDropdown(
                label = "Category (optional)",
                selectedText = categories.firstOrNull { it.id == categoryId }?.name ?: "All categories",
                options = listOf("All categories") + options,
                onSelect = { index ->
                    categoryId = if (index == 0) null else categories.getOrNull(index - 1)?.id
                },
            )
        }
        if (type == GoalType.SAVINGS) {
            MonolithDropdown(
                label = "Linked account (optional)",
                selectedText = eligibleAccounts.firstOrNull { it.id == linkedAccountId }?.name
                    ?: "Tracked only — no account",
                options = listOf("Tracked only — no account") + eligibleAccounts.map { it.name },
                onSelect = { index ->
                    linkedAccountId = if (index == 0) null else eligibleAccounts.getOrNull(index - 1)?.id
                },
            )
            Text(
                text = if (linkedAccountId == null) {
                    "Tracked mode: contributions update progress only; account balances are untouched."
                } else {
                    "Linked mode: contributions create real transfers into this account and earmark them for this goal only."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        MonolithTextField(
            value = description,
            onValueChange = { description = it },
            label = "Description (optional)",
            singleLine = false,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = if (existing == null) "Save goal" else "Save changes",
                onClick = {
                    onSave(
                        type,
                        name,
                        targetText,
                        startDate,
                        if (hasEndDate) endDate else null,
                        if (type == GoalType.SPENDING) categoryId else null,
                        if (type == GoalType.SAVINGS) linkedAccountId else null,
                        description.takeIf { it.isNotBlank() },
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ContributionDialog(
    summary: GoalSummary,
    accounts: List<Account>,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (amountText: String, sourceAccountId: Long?, dateEpochDay: Long, note: String?) -> Unit,
) {
    val goal = summary.goal
    val linked = summary.isLinkedSavings
    val sources = accounts.filter { it.archivedAt == null && it.id != goal.linkedAccountId }
    var amount by remember { mutableStateOf("") }
    var sourceId by remember { mutableStateOf(sources.firstOrNull()?.id) }
    var date by remember { mutableStateOf(DateUtils.todayEpochDay()) }
    var note by remember { mutableStateOf("") }
    GoalDialogShell(
        title = if (linked) "Fund goal" else "Add contribution",
        subtitle = if (linked) {
            "Creates a real transfer into ${summary.linkedAccountName ?: "the linked account"} and earmarks the amount for this goal."
        } else {
            "Updates your goal progress without changing account balances."
        },
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        if (linked) {
            if (sources.isEmpty()) {
                ErrorBanner("No other active accounts are available to fund this goal.")
            } else {
                MonolithDropdown(
                    label = "Source account",
                    selectedText = sources.firstOrNull { it.id == sourceId }?.name ?: "Select account",
                    options = sources.map { it.name },
                    onSelect = { index -> sourceId = sources.getOrNull(index)?.id },
                )
            }
        } else {
            Text(
                text = "Current tracked progress: ${MoneyFormatter.format(summary.progress)}",
                style = MaterialTheme.typography.labelMedium,
                color = MonolithColors.SecondaryText,
            )
        }
        MonolithTextField(amount, { amount = it }, "Amount (₹)", keyboardType = KeyboardType.Decimal)
        MonolithDateField("Date", date, { date = it })
        MonolithTextField(note, { note = it }, "Notes (optional)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = if (linked) "Transfer & fund" else "Save progress",
                onClick = { onSubmit(amount, if (linked) sourceId else null, date, note.takeIf { it.isNotBlank() }) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ReleaseFundsDialog(
    summary: GoalSummary,
    accounts: List<Account>,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (amountText: String, destinationAccountId: Long?, dateEpochDay: Long, note: String?) -> Unit,
) {
    val goal = summary.goal
    val linked = summary.isLinkedSavings
    val destinations = accounts.filter { it.archivedAt == null && it.id != goal.linkedAccountId }
    var amount by remember { mutableStateOf("") }
    var destinationId by remember { mutableStateOf(destinations.firstOrNull()?.id) }
    var date by remember { mutableStateOf(DateUtils.todayEpochDay()) }
    var note by remember { mutableStateOf("") }
    GoalDialogShell(
        title = "Release funds",
        subtitle = if (linked) {
            "Creates a real transfer out of ${summary.linkedAccountName ?: "the linked account"} and releases the corresponding earmark."
        } else {
            "Reduces tracked progress only. No account balance changes."
        },
        onDismiss = onDismiss,
        errorMessage = errorMessage,
    ) {
        Text(
            text = "Available to release: ${MoneyFormatter.format(summary.progress)}",
            style = MaterialTheme.typography.labelMedium,
            color = MonolithColors.SecondaryText,
        )
        if (linked) {
            if (destinations.isEmpty()) {
                ErrorBanner("No other active accounts are available to receive the release.")
            } else {
                MonolithDropdown(
                    label = "Destination account",
                    selectedText = destinations.firstOrNull { it.id == destinationId }?.name ?: "Select account",
                    options = destinations.map { it.name },
                    onSelect = { index -> destinationId = destinations.getOrNull(index)?.id },
                )
            }
        }
        MonolithTextField(amount, { amount = it }, "Release amount (₹)", keyboardType = KeyboardType.Decimal)
        MonolithDateField("Date", date, { date = it })
        MonolithTextField(note, { note = it }, "Notes (optional)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                "Release funds",
                { onSubmit(amount, if (linked) destinationId else null, date, note.takeIf { it.isNotBlank() }) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
