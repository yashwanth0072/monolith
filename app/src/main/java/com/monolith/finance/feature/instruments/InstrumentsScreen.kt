package com.monolith.finance.feature.instruments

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.common.ActionStatus
import com.monolith.finance.core.designsystem.ConfirmDialog
import com.monolith.finance.core.designsystem.EmptyState
import com.monolith.finance.core.designsystem.ErrorBanner
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.feature.accounts.InstrumentDialog
import com.monolith.finance.feature.accounts.instrumentIcon

@Composable
fun InstrumentsScreen(
    onBack: () -> Unit,
    viewModel: InstrumentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            showAdd = false
            viewModel.clearActionStatus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Payment instruments", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Linked to accounts · never separate balances", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
            RoundIconButton(icon = Icons.Rounded.Add, contentDescription = "Link instrument", onClick = { showAdd = true })
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }
            Text(
                "Cards, UPI handles and wallets are metadata linked to exactly one account. They never add a second balance, and all postings always target the linked account.",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )

            if (state.instruments.isEmpty()) {
                MonolithCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Rounded.Add,
                        title = "No payment instruments",
                        subtitle = "Link a debit card, credit card or UPI handle to an account so transactions can reference how you paid.",
                        actionLabel = "Link instrument",
                        onAction = { showAdd = true },
                    )
                }
            } else {
                val active = state.instruments.filter { it.archivedAt == null }
                val archived = state.instruments.filter { it.archivedAt != null }
                if (active.isNotEmpty()) {
                    SectionHeader(title = "Active instruments")
                    MonolithCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        active.forEachIndexed { index, instrument ->
                            InstrumentListRow(
                                instrument = instrument,
                                accountName = state.accountNames[instrument.linkedAccountId],
                                onClick = null,
                                onArchive = { viewModel.archive(instrument.id) },
                                onDelete = { pendingDeleteId = instrument.id },
                            )
                            if (index < active.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                        }
                    }
                }
                if (archived.isNotEmpty()) {
                    SectionHeader(title = "Archived")
                    MonolithCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        archived.forEachIndexed { index, instrument ->
                            InstrumentListRow(
                                instrument = instrument,
                                accountName = state.accountNames[instrument.linkedAccountId],
                                onClick = null,
                                onArchive = null,
                                onDelete = { pendingDeleteId = instrument.id },
                            )
                            if (index < archived.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                        }
                    }
                }
            }
            PrimaryButton(
                text = "Link payment instrument",
                onClick = { showAdd = true },
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showAdd) {
        InstrumentDialog(
            accounts = state.accounts,
            fixedAccountId = null,
            onDismiss = { viewModel.clearActionStatus(); showAdd = false },
            errorMessage = (actionStatus as? ActionStatus.Error)?.message,
            onSubmit = { accountId, label, type, last4, network -> viewModel.create(accountId, label, type, last4, network) },
        )
    }
    pendingDeleteId?.let { id ->
        ConfirmDialog(
            title = "Delete payment instrument?",
            message = "Only instruments not referenced by transactions or subscriptions can be deleted. Otherwise archive them to keep history.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                pendingDeleteId = null
                viewModel.delete(id)
            },
            onDismiss = { pendingDeleteId = null },
        )
    }
}

@Composable
private fun InstrumentListRow(
    instrument: com.monolith.finance.domain.model.PaymentInstrument,
    accountName: String?,
    onClick: (() -> Unit)?,
    onArchive: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(instrumentIcon(instrument.type), contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(instrument.name, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
            Text(
                text = listOfNotNull(
                    instrument.type.label,
                    instrument.last4?.let { "•• $it" },
                    accountName,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )
        }
        if (onArchive != null) {
            TextButton(onClick = onArchive, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Archive", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
            }
        } else {
            Spacer(Modifier.width(4.dp))
            SmallTag("Archived", color = MonolithColors.MutedText)
            Spacer(Modifier.width(6.dp))
        }
        RoundIconButton(
            icon = Icons.Rounded.Delete,
            contentDescription = "Delete instrument",
            onClick = onDelete,
            size = 34.dp,
            tint = MonolithColors.Expense,
        )
    }
}
