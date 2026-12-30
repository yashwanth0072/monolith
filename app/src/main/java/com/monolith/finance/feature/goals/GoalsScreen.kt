package com.monolith.finance.feature.goals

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
import androidx.compose.material.icons.rounded.Flag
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
import com.monolith.finance.core.designsystem.ProgressBar
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalType

@Composable
fun GoalsScreen(
    onOpenGoal: (Long) -> Unit,
    viewModel: GoalsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    var showNewGoal by remember { mutableStateOf(false) }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            showNewGoal = false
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
                Text("Your financial goals", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(4.dp))
                Text("Goals", style = MaterialTheme.typography.headlineLarge, color = MonolithColors.PrimaryText)
            }
            RoundIconButton(icon = Icons.Rounded.Add, contentDescription = "Add goal", onClick = { showNewGoal = true })
        }

        (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }

        if (!showNewGoal && state.activeGoals.isEmpty() && state.archivedGoals.isEmpty()) {
            MonolithCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState(
                    icon = Icons.Rounded.Flag,
                    title = "Set a goal",
                    subtitle = "Savings goals track money earmarked toward a target, spending goals track real spending against a limit, and allocation goals describe intended distribution. Tracking progress never fabricates money movement.",
                    actionLabel = "Add goal",
                    onAction = { showNewGoal = true },
                )
            }
        } else {
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Overview", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                    SmallTag("Balances unaffected")
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OverviewStat("Active", "${state.activeGoals.size} goals", Modifier.weight(1f))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Progress", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        Spacer(Modifier.height(4.dp))
                        AmountText(state.totalProgress, style = MaterialTheme.typography.titleMedium)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Targets", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        Spacer(Modifier.height(4.dp))
                        AmountText(state.totalTarget, style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Overall", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    Text("${state.overallPercent}%", style = MaterialTheme.typography.labelMedium, color = MonolithColors.PrimaryText)
                }
                Spacer(Modifier.height(6.dp))
                ProgressBar(percent = state.overallPercent.coerceAtMost(100))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Savings and allocation progress is tracked; linked savings fund only through real transfers. Spending goals use actual net expenses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }

            if (state.activeGoals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Active", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                    state.activeGoals.forEach { summary ->
                        GoalListCard(summary = summary, onClick = { onOpenGoal(summary.goal.id) })
                    }
                }
            } else {
                MonolithCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Rounded.Flag,
                        title = "No active goals",
                        subtitle = "Add a savings, spending or allocation goal to give your money direction.",
                        actionLabel = "Add goal",
                        onAction = { showNewGoal = true },
                    )
                }
            }

            if (state.archivedGoals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Completed & archived (${state.archivedGoals.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MonolithColors.PrimaryText,
                    )
                    state.archivedGoals.forEach { summary ->
                        GoalListCard(summary = summary, archived = true, onClick = { onOpenGoal(summary.goal.id) })
                    }
                }
            }

            PrimaryButton(
                text = "Add goal",
                onClick = { showNewGoal = true },
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showNewGoal) {
        GoalFormDialog(
            accounts = state.accounts,
            categories = state.categories,
            errorMessage = (actionStatus as? ActionStatus.Error)?.message,
            onDismiss = { viewModel.clearActionStatus(); showNewGoal = false },
            onSave = { type, name, target, start, end, categoryId, linked, description ->
                viewModel.createGoal(type, name, target, start, end, categoryId, linked, description)
            },
        )
    }
}

@Composable
private fun OverviewStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
    }
}

@Composable
private fun GoalListCard(summary: GoalSummary, archived: Boolean = false, onClick: () -> Unit) {
    val goal = summary.goal
    val barColor = when (goal.type) {
        GoalType.SAVINGS -> MonolithColors.Income
        GoalType.SPENDING -> if (summary.progress > goal.target) MonolithColors.Expense else MonolithColors.PrimaryText
        GoalType.ALLOCATION -> MonolithColors.PrimaryText
    }
    MonolithCard(modifier = Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(18.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.type.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing * 1.3f),
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = goal.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (archived) MonolithColors.SecondaryText else MonolithColors.PrimaryText,
                )
                if (archived) {
                    Text("Archived", style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedText)
                }
            }
            Text(
                text = "${summary.percent}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (goal.type == GoalType.SPENDING && summary.progress > goal.target) MonolithColors.Expense else MonolithColors.PrimaryText,
            )
        }
        Spacer(Modifier.height(12.dp))
        ProgressBar(percent = summary.percent.coerceAtMost(100), color = barColor)
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            AmountText(
                money = summary.progress,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MonolithColors.PrimaryText,
            )
            AmountText(
                money = goal.target,
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        if (goal.endDateEpochDay != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (goal.type == GoalType.SPENDING) {
                    "${com.monolith.finance.core.util.DateUtils.formatShortDate(goal.startDateEpochDay)} – ${com.monolith.finance.core.util.DateUtils.formatShortDate(goal.endDateEpochDay)}"
                } else {
                    "Target ${com.monolith.finance.core.util.DateUtils.formatDate(goal.endDateEpochDay)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        val detail = when {
            summary.isLinkedSavings -> "${summary.linkedAccountName ?: "Linked account"} · funded via transfers"
            summary.isTrackedSavings -> "Tracked progress · balances unaffected"
            goal.type == GoalType.ALLOCATION -> "Allocation plan · tracking only"
            else -> summary.categoryName?.let { "Category · $it" } ?: "All categories"
        }
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MonolithColors.MutedText)
    }
}
