package com.monolith.finance.feature.subscriptions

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
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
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
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.OccurrenceStatus
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionOccurrence
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.model.SubscriptionSummary
import java.time.LocalDate

private sealed interface SubscriptionDetailDialog {
    data object Edit : SubscriptionDetailDialog
    data class Pay(val occurrenceId: Long?) : SubscriptionDetailDialog
    data object Pause : SubscriptionDetailDialog
    data object Cancel : SubscriptionDetailDialog
    data object Archive : SubscriptionDetailDialog
    data object Delete : SubscriptionDetailDialog
}

@Composable
fun SubscriptionDetailScreen(
    onBack: () -> Unit,
    viewModel: SubscriptionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<SubscriptionDetailDialog?>(null) }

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
                Text("Subscription record", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text(
                    text = summary?.let { "${it.subscription.provider ?: "Service"} · ${it.categoryName ?: "Subscription"}" } ?: "Recurring commitment",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            summary?.let {
                RoundIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "Edit subscription",
                    onClick = { dialog = SubscriptionDetailDialog.Edit },
                )
            }
        }

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MonolithColors.PrimaryText)
            }
            summary == null -> EmptyState(
                icon = Icons.Rounded.Cloud,
                title = "Subscription not found",
                subtitle = "This subscription may have been removed.",
                actionLabel = "Go back",
                onAction = onBack,
                modifier = Modifier.fillMaxSize(),
            )
            else -> {
                val subscription = summary.subscription
                val pending = state.occurrences.filter { it.status == OccurrenceStatus.PENDING }.sortedBy { it.dueDateEpochDay }
                val history = state.occurrences.filter { it.status != OccurrenceStatus.PENDING }.sortedByDescending { it.dueDateEpochDay }
                val nextDue = pending.firstOrNull()?.dueDateEpochDay
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }
                    SubscriptionHero(summary, nextDue)

                    if (subscription.archivedAt == null && pending.isNotEmpty()) {
                        PrimaryButton(
                            text = "Mark payment as paid",
                            onClick = { dialog = SubscriptionDetailDialog.Pay(nextDue?.let { due -> pending.firstOrNull { it.dueDateEpochDay == due }?.id }) },
                            leadingIcon = Icons.Rounded.CheckCircle,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SecondaryButton(
                        text = "Edit subscription",
                        onClick = { dialog = SubscriptionDetailDialog.Edit },
                        leadingIcon = Icons.Rounded.Edit,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Text("Financial overview", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                        Spacer(Modifier.height(8.dp))
                        InfoRow("Actual bill", com.monolith.finance.core.money.MoneyFormatter.format(subscription.amount))
                        InfoRow("Monthly equivalent", com.monolith.finance.core.money.MoneyFormatter.format(summary.monthlyEquivalent))
                        InfoRow("Annual equivalent", com.monolith.finance.core.money.MoneyFormatter.format(summary.annualEquivalent))
                        InfoRow("Total paid historically", com.monolith.finance.core.money.MoneyFormatter.format(summary.totalPaid))
                        InfoRow("Successful payments", "${summary.confirmedCount} charge${if (summary.confirmedCount == 1) "" else "s"}")
                    }

                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Text("Upcoming occurrences", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Scheduled occurrences are not expenses. Confirming one creates exactly one linked expense.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.SecondaryText,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (pending.isEmpty()) {
                            Text(
                                "No pending occurrences. Occurrences are generated for active subscriptions by the background worker.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.MutedText,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            pending.take(5).forEachIndexed { index, occurrence ->
                                OccurrenceRow(
                                    occurrence = occurrence,
                                    onClick = null,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = { dialog = SubscriptionDetailDialog.Pay(occurrence.id) },
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                            enabled = subscription.archivedAt == null,
                                        ) {
                                            Text("Mark paid", style = MaterialTheme.typography.labelMedium, color = MonolithColors.PrimaryText)
                                        }
                                        TextButton(
                                            onClick = { viewModel.skipOccurrence(occurrence.id) },
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                        ) {
                                            Text("Skip", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                                        }
                                    }
                                }
                                if (index < minOf(5, pending.size) - 1) HorizontalDivider(color = MonolithColors.OutlineVariant)
                            }
                        }
                    }

                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Text("Billing history", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                        Spacer(Modifier.height(8.dp))
                        if (history.isEmpty()) {
                            Text(
                                "No confirmed payments yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                            )
                        } else {
                            history.take(10).forEachIndexed { index, occurrence ->
                                OccurrenceRow(occurrence = occurrence, onClick = null)
                                if (index < minOf(10, history.size) - 1) HorizontalDivider(color = MonolithColors.OutlineVariant)
                            }
                        }
                    }

                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Text("Subscription information", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                        Spacer(Modifier.height(8.dp))
                        InfoRow("Start / anchor date", DateUtils.formatDate(subscription.startDateEpochDay))
                        InfoRow("Billing frequency", billingIntervalLabel(subscription))
                        if (subscription.billingCycle == com.monolith.finance.domain.model.BillingCycle.CUSTOM) {
                            InfoRow(
                                "Custom interval",
                                "Every ${subscription.intervalCount} ${subscription.intervalUnit.name.lowercase()}${if (subscription.intervalCount > 1) "s" else ""}",
                            )
                        }
                        InfoRow("Next renewal date", summary.nextDueEpochDay?.let { DateUtils.formatDate(it) } ?: "—")
                        InfoRow("Category", summary.categoryName ?: "—")
                        InfoRow("Payment account", summary.accountName ?: "Not set")
                        InfoRow("Payment method", summary.instrumentName ?: "Not set")
                        InfoRow("Auto-renewal", if (subscription.autoRenew) "Enabled" else "Disabled")
                        InfoRow("Reminder", "${subscription.reminderDaysBefore} days before")
                        subscription.notes?.takeIf { it.isNotBlank() }?.let { InfoRow("Notes", it) }
                    }

                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                        IconActionRow(
                            icon = Icons.Rounded.Edit,
                            title = "Edit subscription",
                            subtitle = "Plan details, billing cycle and payment method",
                            onClick = { dialog = SubscriptionDetailDialog.Edit },
                        )
                        when (subscription.status) {
                            SubscriptionStatus.ACTIVE -> if (subscription.archivedAt == null) {
                                IconActionRow(
                                    icon = Icons.Rounded.PauseCircle,
                                    title = "Pause subscription",
                                    subtitle = "Stop generating upcoming occurrences until resumed",
                                    onClick = { dialog = SubscriptionDetailDialog.Pause },
                                )
                            }
                            SubscriptionStatus.PAUSED -> IconActionRow(
                                icon = Icons.Rounded.PlayArrow,
                                title = "Resume subscription",
                                subtitle = "Continue the renewal schedule from the original anchor",
                                onClick = { viewModel.setStatus(SubscriptionStatus.ACTIVE) },
                            )
                            SubscriptionStatus.CANCELLED -> Unit
                        }
                        if (subscription.status != SubscriptionStatus.CANCELLED) {
                            IconActionRow(
                                icon = Icons.Rounded.Cancel,
                                title = "Cancel subscription",
                                subtitle = "Stop renewals after the current cycle; payment history stays",
                                onClick = { dialog = SubscriptionDetailDialog.Cancel },
                            )
                        }
                        if (subscription.archivedAt == null) {
                            IconActionRow(
                                icon = Icons.Rounded.Cloud,
                                title = "Archive subscription",
                                subtitle = "Move out of active overview while preserving history",
                                onClick = { dialog = SubscriptionDetailDialog.Archive },
                            )
                        }
                        IconActionRow(
                            icon = Icons.Rounded.Delete,
                            title = "Delete subscription",
                            subtitle = "Only allowed when no confirmed payment history exists",
                            onClick = { dialog = SubscriptionDetailDialog.Delete },
                            tint = MonolithColors.Expense,
                        )
                    }
                }
            }
        }
    }

    val error = (actionStatus as? ActionStatus.Error)?.message
    val summary = state.summary
    when (val active = dialog) {
        SubscriptionDetailDialog.Edit -> if (summary != null) {
            SubscriptionFormDialog(
                existing = summary.subscription,
                categories = state.categories,
                accounts = state.accounts,
                instruments = state.instruments,
                errorMessage = error,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                onSave = { name, provider, amount, categoryId, cycle, unit, countText, start, accountId, instrumentId, autoRenew, notes ->
                    viewModel.updateSubscription(
                        name, provider, amount, categoryId, cycle, unit, countText, start, accountId, instrumentId, autoRenew, notes,
                    )
                },
            )
        }
        is SubscriptionDetailDialog.Pay -> if (summary != null) {
            ConfirmPaymentDialog(
                subscriptionName = summary.subscription.name,
                pendingOccurrences = state.occurrences.filter { it.status == OccurrenceStatus.PENDING }.sortedBy { it.dueDateEpochDay },
                accounts = state.accounts,
                instruments = state.instruments,
                preselectOccurrenceId = active.occurrenceId,
                errorMessage = error,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                onConfirm = { occId, accId, instrumentId, date, note ->
                    viewModel.confirmOccurrence(occId, accId, instrumentId, date, note)
                },
            )
        }
        SubscriptionDetailDialog.Pause -> ConfirmDialog(
            title = "Pause subscription?",
            message = "Paused subscriptions stop generating upcoming occurrences. Existing confirmed payments remain untouched.",
            confirmLabel = "Pause",
            onConfirm = { dialog = null; viewModel.setStatus(SubscriptionStatus.PAUSED) },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        SubscriptionDetailDialog.Cancel -> ConfirmDialog(
            title = "Cancel subscription?",
            message = "Auto-renewal will stop and unconfirmed future occurrences will be removed. Your confirmed payment history remains preserved.",
            confirmLabel = "Cancel plan",
            destructive = true,
            onConfirm = { dialog = null; viewModel.setStatus(SubscriptionStatus.CANCELLED) },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        SubscriptionDetailDialog.Archive -> ConfirmDialog(
            title = "Archive subscription?",
            message = "Keeps all historical payments and hides this plan from the active overview.",
            confirmLabel = "Archive",
            onConfirm = { dialog = null; viewModel.archive() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        SubscriptionDetailDialog.Delete -> ConfirmDialog(
            title = "Delete this subscription?",
            message = "This removes the recurring commitment only when there are no confirmed payment occurrences. Past confirmed transactions are never deleted.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { dialog = null; viewModel.delete() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun SubscriptionHero(summary: SubscriptionSummary, nextDueEpochDay: Long?) {
    val subscription = summary.subscription
    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = listOfNotNull(subscription.provider ?: "Subscription", summary.categoryName).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(2.dp))
                Text(subscription.name, style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
            }
            SmallTag(
                text = if (subscription.archivedAt != null) "Archived" else subscription.status.label,
                color = when {
                    subscription.archivedAt != null -> MonolithColors.MutedText
                    subscription.status == SubscriptionStatus.ACTIVE -> MonolithColors.Income
                    subscription.status == SubscriptionStatus.PAUSED -> MonolithColors.Warning
                    else -> MonolithColors.Expense
                },
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AmountText(
                money = subscription.amount,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Medium),
                color = MonolithColors.PrimaryText,
            )
            Text(
                text = billingIntervalLabel(subscription),
                style = MaterialTheme.typography.bodyMedium,
                color = MonolithColors.SecondaryText,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        val today = LocalDate.now().toEpochDay()
        val dueText = when {
            nextDueEpochDay == null -> "No pending occurrence"
            nextDueEpochDay == today -> "Due today"
            nextDueEpochDay == today + 1 -> "Due tomorrow"
            nextDueEpochDay < today -> "Overdue since ${DateUtils.formatDate(nextDueEpochDay)}"
            else -> "Next payment · ${DateUtils.formatDate(nextDueEpochDay)}"
        }
        Text(
            text = dueText,
            style = MaterialTheme.typography.labelMedium,
            color = if (nextDueEpochDay != null && nextDueEpochDay < today) MonolithColors.Expense else MonolithColors.SecondaryText,
        )
    }
}

@Composable
private fun OccurrenceRow(
    occurrence: SubscriptionOccurrence,
    onClick: (() -> Unit)?,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = DateUtils.formatDate(occurrence.dueDateEpochDay),
                style = MaterialTheme.typography.bodyMedium,
                color = MonolithColors.PrimaryText,
            )
            Text(
                text = when (occurrence.status) {
                    OccurrenceStatus.PENDING -> "Pending confirmation"
                    OccurrenceStatus.CONFIRMED -> "Confirmed payment"
                    OccurrenceStatus.SKIPPED -> "Skipped"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when (occurrence.status) {
                    OccurrenceStatus.CONFIRMED -> MonolithColors.Income
                    OccurrenceStatus.SKIPPED -> MonolithColors.MutedText
                    OccurrenceStatus.PENDING -> MonolithColors.SecondaryText
                },
            )
        }
        AmountText(occurrence.amount, style = MaterialTheme.typography.bodyMedium)
        trailing()
    }
}
