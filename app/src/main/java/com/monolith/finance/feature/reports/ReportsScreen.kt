package com.monolith.finance.feature.reports

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.monolith.finance.core.designsystem.AmountText
import com.monolith.finance.core.designsystem.EmptyState
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithDropdown
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.MonthReportCard

@Composable
fun ReportsScreen(
    onOpenMonthlyReport: (year: Int, month: Int) -> Unit,
    onOpenAddTransaction: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
                Text("Your financial history", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.height(4.dp))
                Text("Reports", style = MaterialTheme.typography.headlineLarge, color = MonolithColors.PrimaryText)
            }
            SmallTag("${state.selectedYear}")
        }

        MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            MonolithDropdown(
                label = "Year",
                selectedText = state.selectedYear.toString(),
                options = state.years.map { it.toString() },
                onSelect = { index -> state.years.getOrNull(index)?.let(viewModel::setYear) },
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (state.annualTransactions == 0) {
                    "No financial activity recorded in ${state.selectedYear}."
                } else {
                    "${state.annualTransactions} transactions · ${state.annualReports} monthly report${if (state.annualReports == 1) "" else "s"}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Expenditure", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(4.dp))
                    AmountText(state.annualExpenditure, style = MaterialTheme.typography.titleMedium)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Income", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(4.dp))
                    AmountText(state.annualIncome, style = MaterialTheme.typography.titleMedium)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Net savings", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(4.dp))
                    AmountText(
                        money = state.annualNet,
                        signed = true,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.annualNet.isNegative) MonolithColors.Expense else MonolithColors.Income,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Expenditure uses net spending: expenses minus refunds attributed to the original expense's period and category.",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.MutedText,
            )
        }

        if (state.months.isEmpty()) {
            MonolithCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState(
                    icon = Icons.Rounded.BarChart,
                    title = "No reports yet",
                    subtitle = "Your monthly reports appear here automatically once you record income, expenses or refunds in ${state.selectedYear}.",
                    actionLabel = "Add transaction",
                    onAction = onOpenAddTransaction,
                )
            }
            PrimaryButton(
                text = "Add transaction",
                onClick = onOpenAddTransaction,
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(title = "Monthly photographic reports")
                state.months.forEach { card ->
                    MonthlyReportCard(card = card, onClick = { onOpenMonthlyReport(card.year, card.month) })
                }
            }
        }
    }
}

@Composable
private fun MonthlyReportCard(card: MonthReportCard, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MonolithColors.Surface)
            .clickable(onClick = onClick),
    ) {
        Image(
            painter = painterResource(id = reportCoverRes(card.month)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
            alpha = 0.85f,
        )
        Box(
            modifier = Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    listOf(
                        MonolithColors.Background.copy(alpha = 0.15f),
                        MonolithColors.Background.copy(alpha = 0.55f),
                        MonolithColors.Background.copy(alpha = 0.96f),
                    ),
                ),
            ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallTag("${card.year} · ${card.transactionCount} transactions")
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MonolithColors.SecondaryText)
            }
            Column {
                Text(
                    text = DateUtils.formatMonthName(card.month),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MonolithColors.PrimaryText,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text("Spent", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                        AmountText(
                            money = card.spent,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MonolithColors.PrimaryText,
                        )
                    }
                    AmountText(
                        money = card.net,
                        signed = true,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (card.net.isNegative) MonolithColors.Expense else MonolithColors.Income,
                    )
                }
            }
        }
    }
}
