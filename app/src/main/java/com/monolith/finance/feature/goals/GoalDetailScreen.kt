package com.monolith.finance.feature.goals

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.R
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
import com.monolith.finance.core.designsystem.ProgressBar
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalType

private sealed interface GoalDetailDialog {
    data object Edit : GoalDetailDialog
    data object Contribution : GoalDetailDialog
    data object Release : GoalDetailDialog
    data object Archive : GoalDetailDialog
    data object Restore : GoalDetailDialog
    data object Delete : GoalDetailDialog
}

@Composable
fun GoalDetailScreen(
    onBack: () -> Unit,
    viewModel: GoalDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<GoalDetailDialog?>(null) }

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
                Text("Goal detail", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text(
                    text = summary?.let { "${it.goal.type.label} goal" } ?: "Goal record",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            summary?.let {
                RoundIconButton(icon = Icons.Rounded.Edit, contentDescription = "Edit goal", onClick = { dialog = GoalDetailDialog.Edit })
            }
        }

        when {
            state.loading -> Spacer(Modifier.height(24.dp))
            summary == null -> EmptyState(
                icon = Icons.Rounded.Flag,
                title = "Goal not found",
                subtitle = "This goal may have been removed.",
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }
                GoalHero(summary)

                if (summary.goal.type != GoalType.SPENDING) {
                    if (summary.goal.archivedAt == null) {
                        PrimaryButton(
                            text = if (summary.isLinkedSavings) "Fund goal" else "Add contribution",
                            onClick = { dialog = GoalDetailDialog.Contribution },
                            leadingIcon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (summary.progress.isPositive) {
                            SecondaryButton(
                                text = "Release funds",
                                onClick = { dialog = GoalDetailDialog.Release },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    MonolithCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Spending goals track real spending. Progress is the positive net spending (expenses minus linked refunds) for this goal's window and category. No manual contribution entries are created and no funds are earmarked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.SecondaryText,
                        )
                    }
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    val title = when {
                        summary.goal.type == GoalType.SPENDING -> "How progress is measured"
                        summary.isLinkedSavings -> "Funding history"
                        summary.goal.type == GoalType.ALLOCATION -> "Allocation history"
                        else -> "Progress history"
                    }
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    Spacer(Modifier.height(8.dp))
                    when {
                        summary.goal.type == GoalType.SPENDING -> {
                            val goal = summary.goal
                            InfoRow("Start", DateUtils.formatDate(goal.startDateEpochDay))
                            InfoRow("End", goal.endDateEpochDay?.let { DateUtils.formatDate(it) } ?: "Open-ended")
                            InfoRow("Category", summary.categoryName ?: "All categories")
                            InfoRow("Net spending", com.monolith.finance.core.money.MoneyFormatter.format(summary.progress))
                            InfoRow("Limit", com.monolith.finance.core.money.MoneyFormatter.format(goal.target))
                            InfoRow("Remaining", com.monolith.finance.core.money.MoneyFormatter.format(summary.remaining))
                        }
                        summary.isLinkedSavings -> {
                            if (state.funding.isEmpty()) {
                                Text(
                                    "No funding transfers yet. Funding this goal creates a real transfer to the linked account and earmarks the amount for this goal only.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MonolithColors.SecondaryText,
                                )
                            } else {
                                state.funding.forEachIndexed { index, entry ->
                                    HistoryRow(
                                        title = if (entry.delta.isPositive) "Funded via transfer" else "Released via transfer",
                                        dateEpochDay = entry.dateEpochDay,
                                        note = entry.note,
                                        delta = entry.delta,
                                    )
                                    if (index < state.funding.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                                }
                            }
                        }
                        else -> {
                            if (state.tracking.isEmpty()) {
                                Text(
                                    text = if (summary.goal.type == GoalType.ALLOCATION) {
                                        "No allocations yet. Allocation entries describe intended distribution and never change account balances."
                                    } else {
                                        "No progress entries yet. Contributions are tracked here without affecting account balances."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MonolithColors.SecondaryText,
                                )
                            } else {
                                state.tracking.forEachIndexed { index, entry ->
                                    HistoryRow(
                                        title = if (entry.delta.isPositive) {
                                            if (summary.goal.type == GoalType.ALLOCATION) "Allocated" else "Contribution"
                                        } else {
                                            "Reduction"
                                        },
                                        dateEpochDay = entry.dateEpochDay,
                                        note = entry.note,
                                        delta = entry.delta,
                                    )
                                    if (index < state.tracking.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                                }
                            }
                        }
                    }
                    if (summary.isLinkedSavings) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Linked account balance is never used as goal progress; only explicit funding entries count.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.MutedText,
                        )
                    }
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Text("Goal information", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Type", summary.goal.type.label)
                    if (summary.goal.type == GoalType.SAVINGS) {
                        InfoRow(
                            "Funding",
                            if (summary.isLinkedSavings) "Linked to ${summary.linkedAccountName ?: "account"}" else "Tracked only (no linked account)",
                        )
                    }
                    if (summary.goal.type == GoalType.SPENDING) {
                        InfoRow("Category", summary.categoryName ?: "All categories")
                    }
                    InfoRow("Start date", DateUtils.formatDate(summary.goal.startDateEpochDay))
                    summary.goal.endDateEpochDay?.let { InfoRow("End / target date", DateUtils.formatDate(it)) }
                    if (summary.goal.status == com.monolith.finance.domain.model.GoalStatus.ARCHIVED) {
                        InfoRow("Status", "Archived", valueColor = MonolithColors.Warning)
                    }
                    summary.goal.description?.takeIf { it.isNotBlank() }?.let { InfoRow("Description", it) }
                }

                MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                    IconActionRow(
                        icon = Icons.Rounded.Edit,
                        title = "Edit goal",
                        subtitle = "Name, target, dates and settings",
                        onClick = { dialog = GoalDetailDialog.Edit },
                    )
                    if (summary.goal.archivedAt == null) {
                        IconActionRow(
                            icon = Icons.Rounded.Flag,
                            title = "Archive goal",
                            subtitle = "Keep history and move out of active goals",
                            onClick = { dialog = GoalDetailDialog.Archive },
                        )
                    } else {
                        IconActionRow(
                            icon = Icons.Rounded.Flag,
                            title = "Restore goal",
                            subtitle = "Return this goal to active goals",
                            onClick = { dialog = GoalDetailDialog.Restore },
                        )
                    }
                    IconActionRow(
                        icon = Icons.Rounded.Delete,
                        title = "Delete goal",
                        subtitle = "Only permitted when no progress or funding history exists",
                        onClick = { dialog = GoalDetailDialog.Delete },
                        tint = MonolithColors.Expense,
                    )
                }
            }
        }
    }

    val error = (actionStatus as? ActionStatus.Error)?.message
    val goalSummary = state.summary
    when (val active = dialog) {
        GoalDetailDialog.Edit -> if (goalSummary != null) {
            GoalFormDialog(
                existing = goalSummary.goal,
                accounts = state.accounts,
                categories = state.categories,
                errorMessage = error,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                onSave = { _, name, target, start, end, categoryId, linked, description ->
                    viewModel.updateGoal(name, target, start, end, categoryId, linked, description)
                },
            )
        }
        GoalDetailDialog.Contribution -> if (goalSummary != null) {
            ContributionDialog(
                summary = goalSummary,
                accounts = state.accounts,
                errorMessage = error,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                onSubmit = { amount, source, date, note -> viewModel.addContribution(amount, source, date, note) },
            )
        }
        GoalDetailDialog.Release -> if (goalSummary != null) {
            ReleaseFundsDialog(
                summary = goalSummary,
                accounts = state.accounts,
                errorMessage = error,
                onDismiss = { viewModel.clearActionStatus(); dialog = null },
                onSubmit = { amount, destination, date, note -> viewModel.releaseFunds(amount, destination, date, note) },
            )
        }
        GoalDetailDialog.Archive -> ConfirmDialog(
            title = "Archive goal?",
            message = "Keeps all progress and funding history. Linked funding remains earmarked until released.",
            confirmLabel = "Archive",
            onConfirm = { dialog = null; viewModel.archiveGoal() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        GoalDetailDialog.Restore -> ConfirmDialog(
            title = "Restore goal?",
            message = "Returns this goal to your active goals.",
            confirmLabel = "Restore",
            onConfirm = { dialog = null; viewModel.unarchiveGoal() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        GoalDetailDialog.Delete -> ConfirmDialog(
            title = "Delete this goal?",
            message = "This removes the goal only when it has no contribution, allocation or funding history. Account balances and transactions are never changed.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { dialog = null; viewModel.deleteGoal() },
            onDismiss = { viewModel.clearActionStatus(); dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun GoalHero(summary: GoalSummary) {
    val goal = summary.goal
    val barColor = when (goal.type) {
        GoalType.SAVINGS -> MonolithColors.Income
        GoalType.SPENDING -> if (summary.progress > goal.target) MonolithColors.Expense else MonolithColors.PrimaryText
        GoalType.ALLOCATION -> MonolithColors.PrimaryText
    }
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MonolithColors.Surface),
    ) {
        Image(
            painter = painterResource(id = R.drawable.goal_cover),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.75f,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    listOf(
                        MonolithColors.Background.copy(alpha = 0.35f),
                        MonolithColors.Background.copy(alpha = 0.92f),
                    ),
                ),
            ),
        )
        Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallTag(goal.type.label + " goal")
                SmallTag(if (goal.archivedAt == null) "Active" else "Archived")
            }
            Spacer(Modifier.height(18.dp))
            Text(goal.name, style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
            if (goal.endDateEpochDay != null) {
                Text(
                    text = if (goal.type == GoalType.SPENDING) {
                        "${DateUtils.formatShortDate(goal.startDateEpochDay)} – ${DateUtils.formatShortDate(goal.endDateEpochDay)}"
                    } else {
                        "Target ${DateUtils.formatDate(goal.endDateEpochDay)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("${summary.percent}%", style = MaterialTheme.typography.labelMedium, color = MonolithColors.PrimaryText)
            Spacer(Modifier.height(6.dp))
            ProgressBar(percent = summary.percent.coerceAtMost(100), color = barColor)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (goal.type == GoalType.SPENDING) "Spent" else "Progress",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonolithColors.SecondaryText,
                    )
                    Spacer(Modifier.height(4.dp))
                    AmountText(summary.progress, style = MaterialTheme.typography.titleMedium)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (goal.type == GoalType.SPENDING) "Limit" else "Target",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonolithColors.SecondaryText,
                    )
                    Spacer(Modifier.height(4.dp))
                    AmountText(goal.target, style = MaterialTheme.typography.titleMedium)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(4.dp))
                    AmountText(
                        summary.remaining,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (summary.progress > goal.target) MonolithColors.Expense else MonolithColors.PrimaryText,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(title: String, dateEpochDay: Long, note: String?, delta: Money) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
            Text(
                text = listOfNotNull(DateUtils.formatShortDate(dateEpochDay), note).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        AmountText(
            money = delta,
            signed = true,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (delta.isNegative) MonolithColors.Expense else MonolithColors.Income,
        )
    }
}
