package com.monolith.finance.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.R
import com.monolith.finance.core.designsystem.AmountText
import com.monolith.finance.core.designsystem.ConfirmDialog
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithTopBar
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.ProgressBar
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.TransactionRow
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.PercentMath
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.model.LedgerEntryDetail
import java.time.LocalDate

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenAddTransaction: () -> Unit,
    onOpenGoal: (Long) -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onOpenSubscriptions: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = 48.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = HomeViewModel.greeting(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.SecondaryText,
                        )
                        Text(
                            text = "  ·  ${DateUtils.formatWeekdayDate(today)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.SecondaryText,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Your journal",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MonolithColors.PrimaryText,
                    )
                }
                RoundIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    onClick = onOpenSettings,
                )
            }
        }

        if (state.accounts.isEmpty()) {
            item {
                MonolithCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp),
                ) {
                    Text(
                        text = "Begin your journal",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MonolithColors.PrimaryText,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Create your first account to start tracking balances, spending and goals. Nothing leaves this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonolithColors.SecondaryText,
                    )
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(
                        text = "Create an account",
                        onClick = onOpenAccounts,
                        leadingIcon = Icons.Rounded.Add,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            item { BalanceHero(state, onToggleVisibility = { viewModel.setHideBalances(!state.hideBalances) }, onOpenAccounts) }
            item { CashFlowSection(state) }
            item { ActiveGoalsSection(state, onOpenGoals, onOpenGoal) }
            item {
                Column {
                    SectionHeader(title = "Recent transactions", actionLabel = "See all", onAction = onOpenTransactions)
                    if (state.recentEntries.isEmpty()) {
                        MonolithCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text(
                                text = "No transactions yet. Add your first income or expense from the central Add button.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                            )
                            Spacer(Modifier.height(14.dp))
                            SecondaryButton(
                                text = "Add entry",
                                onClick = onOpenAddTransaction,
                                leadingIcon = Icons.Rounded.Add,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        MonolithCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                            state.recentEntries.forEachIndexed { index, detail ->
                                TransactionRow(detail = detail, onClick = { onOpenTransaction(detail.entry.id) })
                                if (index < state.recentEntries.lastIndex) {
                                    HorizontalDivider(color = MonolithColors.OutlineVariant)
                                }
                            }
                        }
                    }
                }
            }
            if (state.upcoming.isNotEmpty()) {
                item { UpcomingPaymentsSection(state, onOpenSubscriptions) }
            }
        }
    }
}

@Composable
private fun BalanceHero(
    state: HomeUiState,
    onToggleVisibility: () -> Unit,
    onOpenAccounts: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MonolithColors.Surface),
    ) {
        Image(
            painter = painterResource(id = R.drawable.home_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.9f,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MonolithColors.Background.copy(alpha = 0.25f),
                            MonolithColors.Background.copy(alpha = 0.55f),
                            MonolithColors.Background.copy(alpha = 0.96f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Available balance",
                    style = MaterialTheme.typography.labelMedium,
                    color = MonolithColors.SecondaryText,
                )
                RoundIconButton(
                    icon = if (state.hideBalances) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (state.hideBalances) "Show balance" else "Hide balance",
                    onClick = onToggleVisibility,
                    size = 34.dp,
                    containerColor = MonolithColors.Background.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.height(72.dp))
            AmountText(
                money = state.totalBalance,
                style = MaterialTheme.typography.displayMedium,
                color = MonolithColors.PrimaryText,
            )
            Spacer(Modifier.height(6.dp))
            val primary = state.accounts.firstOrNull()?.account
            Text(
                text = if (primary != null) {
                    val suffix = primary.last4?.let { " · •••• $it" }.orEmpty()
                    if (state.accounts.size > 1) "${state.accounts.size} active accounts$suffix" else "${primary.name}$suffix"
                } else "",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MonolithColors.SecondaryText,
                modifier = Modifier.clickableNoRipple { onOpenAccounts() },
            )
        }
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)

@Composable
private fun CashFlowSection(state: HomeUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "${state.monthLabel} cash flow",
                style = MaterialTheme.typography.titleMedium,
                color = MonolithColors.PrimaryText,
            )
            Text(
                text = if (state.net.isNegative) "Net outflow" else "Net savings",
                style = MaterialTheme.typography.labelMedium,
                color = if (state.net.isNegative) MonolithColors.Expense else MonolithColors.Income,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MonolithColors.Income))
                    Spacer(Modifier.width(6.dp))
                    Text("Income", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                }
                Spacer(Modifier.height(4.dp))
                AmountText(money = state.income, style = MaterialTheme.typography.headlineMedium)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MonolithColors.Expense))
                    Spacer(Modifier.width(6.dp))
                    Text("Expenditure", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                }
                Spacer(Modifier.height(4.dp))
                AmountText(money = state.expenditure, style = MaterialTheme.typography.headlineMedium)
            }
        }
        val total = state.income.paise + state.expenditure.paise
        val incomePercent = if (total > 0L) PercentMath.percentCapped(state.income.paise, total, 100) else 0
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MonolithColors.SurfaceFloating),
        ) {
            if (total > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxHeightCompat(incomePercent / 100f)
                        .background(MonolithColors.Income),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(MonolithColors.Expense),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Net", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
            AmountText(
                money = state.net,
                signed = true,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (state.net.isNegative) MonolithColors.Expense else MonolithColors.Income,
            )
        }
    }
}

private fun Modifier.fillMaxHeightCompat(fraction: Float): Modifier =
    this.then(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f))).then(Modifier.fillMaxHeight())

@Composable
private fun ActiveGoalsSection(
    state: HomeUiState,
    onOpenGoals: () -> Unit,
    onOpenGoal: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = "Active goals", actionLabel = "View all", onAction = onOpenGoals)
        if (state.goals.isEmpty()) {
            MonolithCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Set a savings, spending or allocation goal to give your money direction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(14.dp))
                SecondaryButton(text = "Create a goal", onClick = onOpenGoals, leadingIcon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth())
            }
        } else {
            state.goals.take(3).forEach { summary ->
                GoalHomeCard(summary = summary, onClick = { onOpenGoal(summary.goal.id) })
            }
        }
    }
}

@Composable
private fun GoalHomeCard(summary: GoalSummary, onClick: () -> Unit) {
    val goal = summary.goal
    val barColor = when (goal.type) {
        GoalType.SAVINGS -> MonolithColors.Income
        GoalType.SPENDING -> if (summary.progress > goal.target) MonolithColors.Expense else MonolithColors.PrimaryText
        GoalType.ALLOCATION -> MonolithColors.PrimaryText
    }
    MonolithCard(modifier = Modifier.fillMaxWidth(), onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column {
                Text(
                    text = goal.type.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing * 1.4f),
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(3.dp))
                Text(text = goal.name, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AmountText(
                money = summary.progress,
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
            AmountText(
                money = goal.target,
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.MutedText,
            )
        }
    }
}

@Composable
private fun UpcomingPaymentsSection(state: HomeUiState, onOpenSubscriptions: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = "Upcoming payments", actionLabel = "Subscriptions", onAction = onOpenSubscriptions)
        MonolithCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 6.dp),
        ) {
            state.upcoming.forEachIndexed { index, payment ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(payment.name, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
                        val dueLabel = if (payment.dueEpochDay == DateUtils.todayEpochDay()) {
                            "Due today"
                        } else {
                            "Due ${DateUtils.formatShortDate(payment.dueEpochDay)}"
                        }
                        Text(
                            text = listOfNotNull(dueLabel, payment.accountName).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.SecondaryText,
                        )
                    }
                    AmountText(payment.amount, style = MaterialTheme.typography.bodyMedium)
                }
                if (index < state.upcoming.lastIndex) {
                    HorizontalDivider(color = MonolithColors.OutlineVariant)
                }
            }
        }
    }
}
