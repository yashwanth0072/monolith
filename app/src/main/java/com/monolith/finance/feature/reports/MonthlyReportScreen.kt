package com.monolith.finance.feature.reports

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.designsystem.AmountText
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.ProgressBar
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.designsystem.categoryIcon
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.money.PercentMath
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.DailySpend
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.MonthlyReportUi
import com.monolith.finance.domain.usecase.CategorySpending
import java.time.YearMonth
import kotlin.math.abs

@Composable
fun MonthlyReportScreen(
    onBack: () -> Unit,
    onNavigateMonth: (year: Int, month: Int) -> Unit,
    onOpenEntry: (Long) -> Unit,
    viewModel: MonthlyReportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val currentMonth = YearMonth.of(state.year.coerceAtLeast(1), state.month.coerceIn(1, 12))
    val prev = currentMonth.minusMonths(1)
    val next = currentMonth.plusMonths(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Monthly report", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text(
                    text = "${DateUtils.formatMonthName(state.month)} ${state.year}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
            RoundIconButton(
                icon = Icons.Rounded.Download,
                contentDescription = "Export CSV",
                onClick = { shareMonthlyCsv(context, state) },
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(
                icon = Icons.Rounded.Share,
                contentDescription = "Share monthly summary",
                onClick = { shareMonthlySummary(context, state) },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(192.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MonolithColors.Surface),
        ) {
            Image(
                painter = painterResource(id = reportCoverRes(state.month)),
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
                            MonolithColors.Background.copy(alpha = 0.97f),
                        ),
                    ),
                ),
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundIconButton(
                        icon = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous month",
                        onClick = { onNavigateMonth(prev.year, prev.monthValue) },
                        size = 34.dp,
                        containerColor = MonolithColors.Background.copy(alpha = 0.55f),
                    )
                    if (state.isCurrentMonth) SmallTag("Month in progress") else SmallTag("${state.transactionCount} transactions")
                    RoundIconButton(
                        icon = Icons.Rounded.ChevronRight,
                        contentDescription = "Next month",
                        onClick = { onNavigateMonth(next.year, next.monthValue) },
                        size = 34.dp,
                        containerColor = MonolithColors.Background.copy(alpha = 0.55f),
                    )
                }
                Column {
                    Text(
                        text = DateUtils.formatMonthName(state.month),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MonolithColors.PrimaryText,
                    )
                    Text(
                        text = "${state.year} · ${state.transactionCount} transactions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                    )
                }
            }
        }

        MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Text("Financial summary", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
            Spacer(Modifier.height(12.dp))
            Text("Net savings (Income − Expenses)", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
            Spacer(Modifier.height(4.dp))
            AmountText(
                money = state.netSavings,
                signed = true,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Medium),
                color = if (state.netSavings.isNegative) MonolithColors.Expense else MonolithColors.Income,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Previous month: ${MoneyFormatter.format(state.previousNetSavings)} net",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MonolithColors.OutlineVariant)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total income", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(4.dp))
                    AmountText(state.income, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Income)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total expenditure", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    Spacer(Modifier.height(4.dp))
                    AmountText(state.expenditure, style = MaterialTheme.typography.titleMedium, color = MonolithColors.Expense)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Expenditure is net spending: expenses minus linked refunds attributed to the original expense.",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.MutedText,
            )
        }

        MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Text("Monthly comparison", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
            Spacer(Modifier.height(4.dp))
            Text(
                "${DateUtils.formatMonthName(state.month)} vs ${DateUtils.formatMonthName(prev.monthValue)}",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
            Spacer(Modifier.height(14.dp))
            ComparisonRow("Income", state.income, state.previousIncome, MonolithColors.Income)
            Spacer(Modifier.height(12.dp))
            ComparisonRow("Expenditure", state.expenditure, state.previousExpenditure, MonolithColors.Expense)
        }

        MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text("Spending breakdown", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                AmountText(state.expenditure, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.spendingByCategory.firstOrNull()?.let {
                    "Top category · ${it.categoryName} · ${PercentMath.percentCapped(it.spent.paise, state.expenditure.paise, 100)}% of monthly spend"
                } ?: "No spending recorded in this month.",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
            Spacer(Modifier.height(14.dp))
            if (state.spendingByCategory.isEmpty()) {
                Text("Expense transactions appear here with refunds attributed to the original expense period.", style = MaterialTheme.typography.bodySmall, color = MonolithColors.MutedText)
            } else {
                state.spendingByCategory.take(7).forEachIndexed { index, category ->
                    CategoryBreakdownRow(category, state.expenditure)
                    if (index < minOf(7, state.spendingByCategory.size) - 1) {
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }

        MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Text("Daily spending", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
            Spacer(Modifier.height(10.dp))
            if (state.dailySpending.isEmpty()) {
                Text("No daily spending data for this month.", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            } else {
                DailyBarChart(state.dailySpending)
                Spacer(Modifier.height(14.dp))
                val peakDay = state.peakDayEpochDay
                if (peakDay != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(
                                text = "Peak day · ${DateUtils.formatDate(peakDay)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonolithColors.SecondaryText,
                            )
                            Text(
                                text = "${state.peakTransactionCount} transaction${if (state.peakTransactionCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonolithColors.MutedText,
                            )
                        }
                        AmountText(state.peakAmount, style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily average", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                    AmountText(state.averageDailySpend, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (state.biggestTransactions.isNotEmpty()) {
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                Text("Biggest transactions", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                Spacer(Modifier.height(8.dp))
                state.biggestTransactions.forEachIndexed { index, entry ->
                    BiggestTransactionRow(
                        entry = entry,
                        categoryName = entry.categoryId?.let { state.categoryNames[it] },
                        onClick = { onOpenEntry(entry.id) },
                    )
                    if (index < state.biggestTransactions.lastIndex) {
                        HorizontalDivider(color = MonolithColors.OutlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonRow(label: String, current: Money, previous: Money, color: Color) {
    val max = maxOf(current.paise, previous.paise, 1L)
    val currentPercent = PercentMath.percentCapped(current.paise, max, 100)
    val previousPercent = PercentMath.percentCapped(previous.paise, max, 100)
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
            AmountText(current, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(5.dp))
        ProgressBar(percent = currentPercent, color = color, height = 5.dp)
        Spacer(Modifier.height(5.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Previous", style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedText)
            AmountText(previous, style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedText)
        }
        Spacer(Modifier.height(3.dp))
        ProgressBar(percent = previousPercent, color = MonolithColors.SurfaceFloating, trackColor = MonolithColors.OutlineVariant, height = 4.dp)
    }
}

@Composable
private fun CategoryBreakdownRow(category: CategorySpending, total: Money) {
    val share = PercentMath.percentCapped(category.spent.paise, total.paise, 100)
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(category.categoryName, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$share%", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
                Spacer(Modifier.width(8.dp))
                AmountText(category.spent, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(6.dp))
        ProgressBar(percent = share, color = MonolithColors.PrimaryText, height = 4.dp)
    }
}

@Composable
private fun DailyBarChart(daily: List<DailySpend>) {
    val max = daily.maxOfOrNull { it.spent.paise }?.coerceAtLeast(1L) ?: 1L
    Row(
        modifier = Modifier.fillMaxWidth().height(62.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        daily.forEach { day ->
            val percent = PercentMath.percentCapped(day.spent.paise, max, 100)
            val barHeight = (8 + (percent * 46 / 100)).dp
            Column(
                modifier = Modifier.weight(1f).height(62.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (day.spent.paise == max) MonolithColors.PrimaryText else MonolithColors.SurfaceFloating),
                )
            }
        }
    }
}

@Composable
private fun BiggestTransactionRow(entry: LedgerEntry, categoryName: String?, onClick: () -> Unit) {
    val title = entry.description?.takeIf { it.isNotBlank() } ?: categoryName ?: entry.kind.label
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(categoryIcon(categoryName), contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
            Text(
                text = listOfNotNull(categoryName, DateUtils.formatShortDate(entry.dateEpochDay)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        AmountText(
            money = entry.amount,
            signed = entry.kind.name == "INCOME" || entry.kind.name == "EXPENSE" || entry.kind.name == "REFUND",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (entry.amount.isPositive) MonolithColors.Income else MonolithColors.Expense,
        )
    }
}

private fun shareMonthlyCsv(context: Context, state: MonthlyReportUi) {
    val csv = buildString {
        appendLine("Date,Type,Amount (INR),Description,Category,Note")
        state.monthEntries.forEach { entry ->
            val category = entry.categoryId?.let { state.categoryNames[it] }.orEmpty()
            fun esc(value: String?): String = "\"${value.orEmpty().replace("\"", "\"\"")}\""
            appendLine(
                listOf(
                    DateUtils.formatDate(entry.dateEpochDay),
                    entry.kind.label,
                    MoneyFormatter.format(Money(abs(entry.amount.paise)), showSymbol = false, trimZeroPaise = false),
                    esc(entry.description),
                    esc(category),
                    esc(entry.note),
                ).joinToString(","),
            )
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Monolith report — ${DateUtils.formatMonthName(state.month)} ${state.year}")
        putExtra(Intent.EXTRA_TEXT, csv)
    }
    context.startActivity(Intent.createChooser(intent, "Export monthly CSV"))
}

private fun shareMonthlySummary(context: Context, state: MonthlyReportUi) {
    val topCategories = state.spendingByCategory.take(3).joinToString("\n") {
        "• ${it.categoryName}: ${MoneyFormatter.format(it.spent)}"
    }.ifBlank { "• No spending recorded" }
    val text = buildString {
        appendLine("Monolith — ${DateUtils.formatMonthName(state.month)} ${state.year}")
        appendLine("Transactions: ${state.transactionCount}")
        appendLine("Income: ${MoneyFormatter.format(state.income)}")
        appendLine("Expenditure (net spending): ${MoneyFormatter.format(state.expenditure)}")
        appendLine("Net savings: ${MoneyFormatter.formatSigned(state.netSavings)}")
        appendLine()
        appendLine("Top spending categories:")
        appendLine(topCategories)
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Monthly summary — ${DateUtils.formatMonthName(state.month)} ${state.year}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share monthly summary"))
}
