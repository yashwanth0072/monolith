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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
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
import com.monolith.finance.core.designsystem.EmptyState
import com.monolith.finance.core.designsystem.ErrorBanner
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.model.SubscriptionSummary
import java.time.LocalDate

fun billingIntervalLabel(subscription: Subscription): String =
    if (subscription.billingCycle == com.monolith.finance.domain.model.BillingCycle.CUSTOM) {
        val unit = subscription.intervalUnit.name.lowercase()
        "Every ${subscription.intervalCount} $unit${if (subscription.intervalCount > 1) "s" else ""}"
    } else {
        subscription.billingCycle.label
    }

@Composable
fun SubscriptionsScreen(
    onOpenSubscription: (Long) -> Unit,
    viewModel: SubscriptionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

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
                Text("Your digital life", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(4.dp))
                Text("Subscriptions", style = MaterialTheme.typography.headlineLarge, color = MonolithColors.PrimaryText)
            }
            RoundIconButton(icon = Icons.Rounded.Add, contentDescription = "Add subscription", onClick = { showAdd = true })
        }

        (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }

        if (state.active.isEmpty() && state.inactive.isEmpty()) {
            MonolithCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState(
                    icon = Icons.Rounded.Cloud,
                    title = "No subscriptions tracked",
                    subtitle = "Add recurring services with weekly, monthly, quarterly, half-yearly, yearly or custom billing cycles. Nothing is counted as spent until you confirm an actual charge.",
                    actionLabel = "Add subscription",
                    onAction = { showAdd = true },
                )
            }
        } else {
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(22.dp)) {
                Text("Monthly equivalent", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(8.dp))
                AmountText(
                    money = state.monthlyEquivalent,
                    style = MaterialTheme.typography.displayMedium,
                    color = MonolithColors.PrimaryText,
                )
                Spacer(Modifier.height(4.dp))
                Text("per month · normalized across billing cycles", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Annualized", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        Spacer(Modifier.height(4.dp))
                        AmountText(state.annualEquivalent, style = MaterialTheme.typography.titleMedium)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active plans", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        Spacer(Modifier.height(4.dp))
                        Text("${state.active.size}", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Upcoming commitment", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        Spacer(Modifier.height(4.dp))
                        AmountText(state.upcomingCommitment, style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Averaged across cycles. Actual charges follow each plan's renewal schedule and only affect balances when confirmed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.MutedText,
                )
            }

            val upcoming = state.active.filter { it.nextDueEpochDay != null }.sortedBy { it.nextDueEpochDay }
            if (upcoming.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Upcoming payments")
                    MonolithCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        upcoming.take(4).forEachIndexed { index, summary ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(summary.subscription.name, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
                                    Text(
                                        text = listOfNotNull(
                                            summary.nextDueEpochDay?.let { DateUtils.formatDate(it) },
                                            summary.subscription.status.label,
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MonolithColors.SecondaryText,
                                    )
                                }
                                AmountText(summary.subscription.amount, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (index < minOf(4, upcoming.size) - 1) {
                                androidx.compose.material3.HorizontalDivider(color = MonolithColors.OutlineVariant)
                            }
                        }
                    }
                }
            }

            if (state.active.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Active plans")
                    state.active.forEach { summary ->
                        SubscriptionCard(summary = summary, onClick = { onOpenSubscription(summary.subscription.id) })
                    }
                }
            }

            if (state.inactive.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Paused, cancelled & archived")
                    state.inactive.forEach { summary ->
                        SubscriptionCard(summary = summary, inactive = true, onClick = { onOpenSubscription(summary.subscription.id) })
                    }
                }
            }

            PrimaryButton(
                text = "Add subscription",
                onClick = { showAdd = true },
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showAdd) {
        SubscriptionFormDialog(
            existing = null,
            categories = state.categories,
            accounts = state.accounts,
            instruments = state.instruments,
            errorMessage = (actionStatus as? ActionStatus.Error)?.message,
            onDismiss = { viewModel.clearActionStatus(); showAdd = false },
            onSave = { name, provider, amount, categoryId, cycle, unit, countText, start, accountId, instrumentId, autoRenew, notes ->
                viewModel.createSubscription(
                    name, provider, amount, categoryId, cycle, unit, countText, start, accountId, instrumentId, autoRenew, notes,
                )
            },
        )
    }
}

@Composable
private fun SubscriptionCard(summary: SubscriptionSummary, inactive: Boolean = false, onClick: () -> Unit) {
    val sub = summary.subscription
    MonolithCard(modifier = Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sub.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (inactive) MonolithColors.SecondaryText else MonolithColors.PrimaryText,
                )
                Text(
                    text = listOfNotNull(
                        sub.provider,
                        summary.categoryName,
                        billingIntervalLabel(sub),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                AmountText(
                    money = sub.amount,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (inactive) MonolithColors.SecondaryText else MonolithColors.PrimaryText,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AmountText(summary.monthlyEquivalent, style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedText)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "/mo eq.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonolithColors.MutedText,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTag(
                text = if (sub.archivedAt != null) "Archived" else sub.status.label,
                color = when {
                    sub.archivedAt != null -> MonolithColors.MutedText
                    sub.status == SubscriptionStatus.ACTIVE -> MonolithColors.Income
                    sub.status == SubscriptionStatus.PAUSED -> MonolithColors.Warning
                    else -> MonolithColors.Expense
                },
            )
            if (summary.nextDueEpochDay != null && sub.archivedAt == null && sub.status == SubscriptionStatus.ACTIVE) {
                val today = LocalDate.now().toEpochDay()
                val dueLabel = when (summary.nextDueEpochDay) {
                    today -> "Due today"
                    today + 1 -> "Due tomorrow"
                    in (today + 2)..(today + 7) -> "Due ${DateUtils.formatShortDate(summary.nextDueEpochDay)}"
                    else -> "Next ${DateUtils.formatShortDate(summary.nextDueEpochDay)}"
                }
                Text(dueLabel, style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
            }
        }
    }
}
