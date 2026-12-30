package com.monolith.finance.feature.more

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.monolith.finance.core.designsystem.IconActionRow
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.SectionHeader

@Composable
fun MoreScreen(
    onOpenAccounts: () -> Unit,
    onOpenInstruments: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenLoans: () -> Unit,
    onOpenImports: () -> Unit,
    onOpenAttachments: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var showAbout by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column {
            Text("Personalise & manage", style = MaterialTheme.typography.labelSmall, color = MonolithColors.SecondaryText)
            Spacer(Modifier.height(4.dp))
            Text("More", style = MaterialTheme.typography.headlineLarge, color = MonolithColors.PrimaryText)
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = "Accounts & commitments")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                IconActionRow(
                    icon = Icons.Rounded.AccountBalance,
                    title = "Accounts & wallets",
                    subtitle = "Balances, transfers and balance adjustments",
                    onClick = onOpenAccounts,
                )
                IconActionRow(
                    icon = Icons.Rounded.CreditCard,
                    title = "Payment instruments",
                    subtitle = "Debit cards, credit cards and UPI handles",
                    onClick = onOpenInstruments,
                )
                IconActionRow(
                    icon = Icons.Rounded.Cloud,
                    title = "Subscriptions",
                    subtitle = "Renewals, custom intervals and confirmed payments",
                    onClick = onOpenSubscriptions,
                )
                IconActionRow(
                    icon = Icons.Rounded.People,
                    title = "Loans · People & Money",
                    subtitle = "Money lent, borrowed, principal and interest",
                    onClick = onOpenLoans,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = "Data")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                IconActionRow(
                    icon = Icons.Rounded.UploadFile,
                    title = "Import Centre",
                    subtitle = "Preview, validate and reverse CSV statements",
                    onClick = onOpenImports,
                )
                IconActionRow(
                    icon = Icons.Rounded.AttachFile,
                    title = "Attachments & receipts",
                    subtitle = "Private local documents linked to transactions",
                    onClick = onOpenAttachments,
                )
                IconActionRow(
                    icon = Icons.Rounded.Lock,
                    title = "Backup & Recovery",
                    subtitle = "Encrypted portable snapshots and staged restore",
                    onClick = onOpenBackup,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = "Application")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                IconActionRow(
                    icon = Icons.Rounded.Settings,
                    title = "Settings",
                    subtitle = "Privacy, defaults, storage and preferences",
                    onClick = onOpenSettings,
                )
                IconActionRow(
                    icon = Icons.Rounded.Info,
                    title = "About Monolith",
                    subtitle = "Version, privacy and local-first architecture",
                    onClick = { showAbout = true },
                )
            }
        }

        Text(
            "Monolith Personal Finance · offline, local and private by default.",
            style = MaterialTheme.typography.bodySmall,
            color = MonolithColors.MutedText,
        )
    }

    if (showAbout) {
        val version = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
        AlertDialog(
            onDismissRequest = { showAbout = false },
            containerColor = MonolithColors.SurfaceElevated,
            titleContentColor = MonolithColors.PrimaryText,
            textContentColor = MonolithColors.SecondaryText,
            title = { Text("About Monolith", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Personal finance journal\nVersion v$version\n\nAll financial data is stored locally in Room. Preferences use DataStore. No backend, sign-in, analytics or network access is required. Android cloud backup and device transfer exclude financial data; use Backup & Recovery with your own passphrase for recovery.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text("Done", color = MonolithColors.PrimaryText)
                }
            },
        )
    }
}
