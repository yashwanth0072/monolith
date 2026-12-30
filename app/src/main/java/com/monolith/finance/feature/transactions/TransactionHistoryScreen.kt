package com.monolith.finance.feature.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.designsystem.AmountText
import com.monolith.finance.core.designsystem.EmptyState
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithDateField
import com.monolith.finance.core.designsystem.MonolithDropdown
import com.monolith.finance.core.designsystem.MonolithTextField
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.TransactionRow
import com.monolith.finance.core.util.DateUtils

@Composable
fun TransactionHistoryScreen(
    onBack: () -> Unit,
    onOpenEntry: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    viewModel: TransactionHistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showFilter by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Transactions", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Your financial activity", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
            RoundIconButton(
                icon = Icons.Rounded.FilterList,
                contentDescription = "Filter",
                onClick = { showFilter = true },
                tint = if (state.filter != HistoryFilter()) MonolithColors.PrimaryText else MonolithColors.SecondaryText,
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(icon = Icons.Rounded.Add, contentDescription = "Add transaction", onClick = onAddTransaction)
        }

        if (state.loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MonolithColors.PrimaryText)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(DateRangePreset.ALL, DateRangePreset.THIS_MONTH, DateRangePreset.PREVIOUS_MONTH, DateRangePreset.THIS_YEAR).forEach { preset ->
                            HistoryPill(preset.label, state.filter.datePreset == preset) { viewModel.setDatePreset(preset) }
                        }
                    }
                }
                item {
                    MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = "Period summary",
                            style = MaterialTheme.typography.labelMedium,
                            color = MonolithColors.SecondaryText,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            SummaryColumn("Total income", state.totalIncome, MonolithColors.Income, Modifier.weight(1f))
                            SummaryColumn("Total expenditure", state.totalExpenditure, MonolithColors.PrimaryText, Modifier.weight(1f))
                            SummaryColumn(
                                "Net",
                                state.net,
                                if (state.net.isNegative) MonolithColors.Expense else MonolithColors.Income,
                                Modifier.weight(1f),
                                signed = true,
                            )
                        }
                    }
                }
                item {
                    MonolithTextField(
                        value = state.filter.query,
                        onValueChange = viewModel::setQuery,
                        label = "Search transactions",
                        placeholder = "Merchant, note, category, account…",
                        leadingIcon = Icons.Rounded.Search,
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Showing ${state.entries.size} transaction${if (state.entries.size == 1) "" else "s"} · ${state.filter.sort.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.SecondaryText,
                        )
                        if (state.filter != HistoryFilter()) {
                            TextButton(onClick = viewModel::clearFilters, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text("Reset all", style = MaterialTheme.typography.labelMedium, color = MonolithColors.PrimaryText)
                            }
                        }
                    }
                }
                if (state.entries.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = "No matching transactions",
                            subtitle = "Try adjusting your search query or clearing active filters.",
                            actionLabel = "Clear all filters",
                            onAction = viewModel::clearFilters,
                        )
                    }
                } else {
                    item {
                        MonolithCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            state.entries.forEachIndexed { index, detail ->
                                TransactionRow(detail = detail, onClick = { onOpenEntry(detail.entry.id) })
                                if (index < state.entries.lastIndex) {
                                    HorizontalDivider(color = MonolithColors.OutlineVariant)
                                }
                            }
                        }
                    }
                    item {
                        SecondaryButton(
                            text = "Add transaction",
                            onClick = onAddTransaction,
                            leadingIcon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    if (showFilter) {
        FilterDialog(
            state = state,
            onDismiss = { showFilter = false },
            onApply = { type, preset, accountId, categoryId, sort, customFrom, customTo ->
                viewModel.applyFilter(type, preset, accountId, categoryId, sort, customFrom, customTo)
                showFilter = false
            },
            onReset = {
                viewModel.clearFilters()
                showFilter = false
            },
        )
    }
}

@Composable
private fun SummaryColumn(
    label: String,
    money: com.monolith.finance.core.money.Money,
    color: Color,
    modifier: Modifier = Modifier,
    signed: Boolean = false,
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
        Spacer(Modifier.height(4.dp))
        AmountText(
            money = money,
            signed = signed,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = color,
        )
    }
}

@Composable
private fun HistoryPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MonolithColors.PrimaryText else MonolithColors.SurfaceElevated)
            .border(1.dp, if (selected) Color.Transparent else MonolithColors.OutlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MonolithColors.OnPrimary else MonolithColors.SecondaryText,
            maxLines = 1,
        )
    }
}

@Composable
private fun FilterDialog(
    state: TransactionHistoryUiState,
    onDismiss: () -> Unit,
    onApply: (
        HistoryTypeFilter,
        DateRangePreset,
        Long?,
        Long?,
        TransactionSort,
        Long?,
        Long?,
    ) -> Unit,
    onReset: () -> Unit,
) {
    var draftType by remember { mutableStateOf(state.filter.type) }
    var draftPreset by remember { mutableStateOf(state.filter.datePreset) }
    var draftAccount by remember { mutableStateOf(state.filter.accountId) }
    var draftCategory by remember { mutableStateOf(state.filter.categoryId) }
    var draftSort by remember { mutableStateOf(state.filter.sort) }
    var draftFrom by remember { mutableStateOf(state.filter.customFromEpochDay ?: DateUtils.todayEpochDay()) }
    var draftTo by remember { mutableStateOf(state.filter.customToEpochDay ?: DateUtils.todayEpochDay()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MonolithColors.Surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MonolithColors.OutlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Filter activity", style = MaterialTheme.typography.titleLarge, color = MonolithColors.PrimaryText)
                Text("Transaction type", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryTypeFilter.entries.forEach { type ->
                        HistoryPill(type.label, draftType == type) { draftType = type }
                    }
                }
                Text("Date range", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DateRangePreset.entries.forEach { preset ->
                        HistoryPill(preset.label, draftPreset == preset) { draftPreset = preset }
                    }
                }
                if (draftPreset == DateRangePreset.CUSTOM) {
                    MonolithDateField("From", draftFrom, { draftFrom = it })
                    MonolithDateField("To", draftTo, { draftTo = it })
                }
                val accountOptions = state.accounts.map { it.name }
                MonolithDropdown(
                    label = "Account",
                    selectedText = state.accounts.firstOrNull { it.id == draftAccount }?.name ?: "All accounts",
                    options = listOf("All accounts") + accountOptions,
                    onSelect = { index -> draftAccount = if (index == 0) null else state.accounts.getOrNull(index - 1)?.id },
                )
                val categoryOptions = state.categories.map { it.name }
                MonolithDropdown(
                    label = "Category",
                    selectedText = state.categories.firstOrNull { it.id == draftCategory }?.name ?: "All categories",
                    options = listOf("All categories") + categoryOptions,
                    onSelect = { index -> draftCategory = if (index == 0) null else state.categories.getOrNull(index - 1)?.id },
                )
                Text("Sort transactions", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TransactionSort.entries.forEach { sort ->
                        HistoryPill(sort.label, draftSort == sort) { draftSort = sort }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryButton(text = "Clear all", onClick = onReset, modifier = Modifier.weight(1f))
                    PrimaryButton(
                        text = "Apply filters",
                        onClick = {
                            onApply(
                                draftType,
                                draftPreset,
                                draftAccount,
                                draftCategory,
                                draftSort,
                                if (draftPreset == DateRangePreset.CUSTOM) draftFrom else null,
                                if (draftPreset == DateRangePreset.CUSTOM) draftTo else null,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
