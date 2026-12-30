package com.monolith.finance.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.designsystem.IconActionRow
import com.monolith.finance.core.designsystem.InfoRow
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithDropdown
import com.monolith.finance.core.designsystem.MonolithSwitchRow
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.domain.model.TransactionTypeOption

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenImports: () -> Unit,
    onOpenAttachments: () -> Unit,
    onOpenInstruments: () -> Unit,
    onOpenBackup: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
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
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Personalise your experience", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SectionHeader(title = "Appearance")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                InfoRow("Theme", "Dark editorial (fixed)")
                InfoRow("Currency", "INR (₹)")
                InfoRow("Typography", "Manrope")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Monolith uses the fixed monochrome editorial dark palette. Semantic colour is reserved for income and expenditure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }

            SectionHeader(title = "Security & Privacy")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                MonolithSwitchRow(
                    title = "Hide balances",
                    subtitle = "Mask monetary amounts across every screen",
                    checked = settings.hideBalances,
                    onCheckedChange = viewModel::setHideBalances,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Your ledger is stored locally on your device and never leaves it unless you explicitly export an encrypted backup. No account, login, analytics or network call is required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }

            SectionHeader(title = "Personalisation")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                val accountOptions = state.accounts.map { it.name }
                MonolithDropdown(
                    label = "Default account",
                    selectedText = state.accounts.firstOrNull { it.id == settings.defaultAccountId }?.name ?: "No default account",
                    options = listOf("No default account") + accountOptions,
                    onSelect = { index ->
                        viewModel.setDefaultAccount(if (index == 0) null else state.accounts.getOrNull(index - 1)?.id)
                    },
                )
                if (state.accounts.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Create an account to pick a default.", style = MaterialTheme.typography.bodySmall, color = MonolithColors.MutedText)
                }
                Spacer(Modifier.height(14.dp))
                val typeOptions = TransactionTypeOption.entries
                val selectedType = typeOptions.firstOrNull { it.name == settings.defaultTransactionType } ?: TransactionTypeOption.EXPENSE
                MonolithDropdown(
                    label = "Default transaction type",
                    selectedText = selectedType.label,
                    options = typeOptions.map { it.label },
                    onSelect = { index -> typeOptions.getOrNull(index)?.let { viewModel.setDefaultTransactionType(it.name) } },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pre-selected when opening the Add screen. Nothing is saved until you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.MutedText,
                )
            }

            SectionHeader(title = "Data & Storage")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                IconActionRow(
                    icon = Icons.Rounded.UploadFile,
                    title = "Import Centre",
                    subtitle = "CSV import preview, validation and reversal",
                    onClick = onOpenImports,
                )
                IconActionRow(
                    icon = Icons.Rounded.AttachFile,
                    title = "Receipt attachments",
                    subtitle = "Private local storage and retention rules",
                    onClick = onOpenAttachments,
                )
                IconActionRow(
                    icon = Icons.Rounded.AccountBalance,
                    title = "Payment instruments",
                    subtitle = "Cards and UPI handles linked to accounts",
                    onClick = onOpenInstruments,
                )
                IconActionRow(
                    icon = Icons.Rounded.Lock,
                    title = "Backup & Recovery",
                    subtitle = "Encrypted portable snapshots with passphrase",
                    onClick = onOpenBackup,
                )
                IconActionRow(
                    icon = Icons.Rounded.CleaningServices,
                    title = "Clear temporary cache",
                    subtitle = "Does not affect financial records or attachments",
                    onClick = viewModel::clearCache,
                )
                val cacheMessage = state.cacheMessage
                if (cacheMessage != null) {
                    Text(
                        cacheMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.Income,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            SectionHeader(title = "About & Support")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                InfoRow("Application", "Monolith Personal Finance")
                InfoRow("Version", "v${state.appVersionName}")
                InfoRow("Storage", "Local-first · offline by default")
                InfoRow("Backup", "Android cloud backup excluded")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Attachment files, the Room database and settings DataStore are excluded from Android Auto Backup and device transfer. Use Backup & Recovery with a passphrase you control for deliberate recovery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Icon(Icons.Rounded.Info, contentDescription = null, tint = MonolithColors.MutedText)
                Text(
                    "No backend, no sign-in, no cloud dependency.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.MutedText,
                )
            }
        }
    }
}
