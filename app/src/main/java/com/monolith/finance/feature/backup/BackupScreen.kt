package com.monolith.finance.feature.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monolith.finance.core.common.ActionStatus
import com.monolith.finance.core.designsystem.ConfirmDialog
import com.monolith.finance.core.designsystem.ErrorBanner
import com.monolith.finance.core.designsystem.MonolithCard
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.core.designsystem.MonolithTextField
import com.monolith.finance.core.designsystem.PrimaryButton
import com.monolith.finance.core.designsystem.RoundIconButton
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.designsystem.SmallTag
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.core.util.formatFileSize
import com.monolith.finance.domain.repository.BackupFileInfo

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()

    var showCreate by remember { mutableStateOf(false) }
    var restoreLocalName by remember { mutableStateOf<String?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var pendingDeleteName by remember { mutableStateOf<String?>(null) }
    var pendingExportName by remember { mutableStateOf<String?>(null) }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri = uri
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val name = pendingExportName
        if (uri != null && name != null) {
            viewModel.exportLocalToUri(name, uri)
        }
        pendingExportName = null
    }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) {
            showCreate = false
            restoreLocalName = null
            importUri = null
            viewModel.clearActionStatus()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MonolithColors.Background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Backup & Recovery", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Your data", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val screenError = (actionStatus as? ActionStatus.Error)?.message
            if (screenError != null && !showCreate && restoreLocalName == null && importUri == null) {
                ErrorBanner(screenError)
            }

            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(22.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Vault protection", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
                    SmallTag("Portable passphrase", MonolithColors.Income)
                }
                Spacer(Modifier.height(10.dp))
                Text("Your financial history, encrypted", style = MaterialTheme.typography.headlineSmall, color = MonolithColors.PrimaryText)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Exports a single authenticated AES-256-GCM archive of every financial table plus required attachment files. The encryption key is derived from your passphrase with PBKDF2 — not a device-bound Keystore key — so the backup can be restored on a new device when you remember the passphrase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Each archive records backup format version, database schema version, app version, creation timestamp and attachment content hashes. Android cloud backup and device transfer exclude the database, DataStore and attachments; this explicit encrypted export is the deliberate recovery path.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.MutedText,
                )
            }

            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                Text("Create backup now", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Snapshots are saved in the app's no_backup directory so Android never auto-uploads them. Export any snapshot to a file you control for portability.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    text = "Create encrypted backup",
                    onClick = { showCreate = true },
                    leadingIcon = Icons.Rounded.Lock,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = "Import & restore from file",
                    onClick = { importPicker.launch(arrayOf("*/*")) },
                    leadingIcon = Icons.Rounded.UploadFile,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Restore is staged and validated — wrong passphrase, corrupt file, unsupported schema or invalid references are rejected before replacing live data. Existing records are preserved on any failure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.MutedText,
                )
            }

            SectionHeader(title = "Local encrypted snapshots (${backups.size})")
            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                if (loading) {
                    Text("Loading snapshots…", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText, modifier = Modifier.padding(vertical = 10.dp))
                } else if (backups.isEmpty()) {
                    Text(
                        "No local encrypted backups yet. Create one with a passphrase you control and export it somewhere safe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonolithColors.SecondaryText,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                } else {
                    backups.forEachIndexed { index, backup ->
                        BackupRow(
                            backup = backup,
                            onRestore = { restoreLocalName = backup.name },
                            onExport = {
                                pendingExportName = backup.name
                                exportLauncher.launch(backup.name)
                            },
                            onDelete = { pendingDeleteName = backup.name },
                        )
                        if (index < backups.lastIndex) {
                            androidx.compose.material3.HorizontalDivider(color = MonolithColors.OutlineVariant)
                        }
                    }
                }
            }

            MonolithCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                Text("Readable exports", style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Readable CSV exports for spreadsheets are available from Account activity and Monthly reports. Those are plain text; use this encrypted archive for full recovery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
        }
    }

    if (showCreate) {
        CreateBackupDialog(
            errorMessage = (actionStatus as? ActionStatus.Error)?.message,
            onDismiss = { viewModel.clearActionStatus(); showCreate = false },
            onCreate = { passphrase -> viewModel.createBackup(passphrase) },
        )
    }
    restoreLocalName?.let { name ->
        RestorePassphraseDialog(
            title = "Restore local snapshot",
            message = "Restoring $name replaces your current database only after the archive and schema are validated. A failed restore preserves your existing data. This is destructive — confirm carefully.",
            errorMessage = (actionStatus as? ActionStatus.Error)?.message,
            onDismiss = { viewModel.clearActionStatus(); restoreLocalName = null },
            onRestore = { passphrase -> viewModel.restoreLocal(name, passphrase) },
        )
    }
    importUri?.let { uri ->
        RestorePassphraseDialog(
            title = "Restore from backup file",
            message = "The selected file is decrypted and validated in staging before replacing live data. Existing data stays intact on wrong passphrase, corruption or unsupported schema.",
            errorMessage = (actionStatus as? ActionStatus.Error)?.message,
            onDismiss = { viewModel.clearActionStatus(); importUri = null },
            onRestore = { passphrase -> viewModel.importFileAndRestore(uri, passphrase) },
        )
    }
    pendingDeleteName?.let { name ->
        ConfirmDialog(
            title = "Delete local backup?",
            message = "This deletes $name from private no_backup storage. Exported copies elsewhere are unaffected.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                pendingDeleteName = null
                viewModel.deleteLocal(name)
            },
            onDismiss = { pendingDeleteName = null },
        )
    }
}

@Composable
private fun BackupRow(
    backup: BackupFileInfo,
    onRestore: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
            text = backup.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MonolithColors.PrimaryText,
            maxLines = 1,
        )
        Text(
            text = "${formatFileSize(backup.sizeBytes)} · ${DateUtils.formatTimestamp(backup.lastModified)}",
            style = MaterialTheme.typography.bodySmall,
            color = MonolithColors.SecondaryText,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onRestore, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Restore", style = MaterialTheme.typography.labelMedium, color = MonolithColors.PrimaryText)
            }
            TextButton(onClick = onExport, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Export", style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
            }
            Spacer(Modifier.weight(1f))
            RoundIconButton(
                icon = Icons.Rounded.Delete,
                contentDescription = "Delete backup",
                onClick = onDelete,
                size = 34.dp,
                tint = MonolithColors.Expense,
            )
        }
    }
}

@Composable
private fun BackupDialogShell(
    title: String,
    subtitle: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MonolithColors.Surface,
            border = BorderStroke(1.dp, MonolithColors.OutlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = MonolithColors.PrimaryText)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
                if (errorMessage != null) ErrorBanner(errorMessage)
                content()
            }
        }
    }
}

@Composable
private fun CreateBackupDialog(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onCreate: (CharArray) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    BackupDialogShell(
        title = "Create encrypted backup",
        subtitle = "Choose a passphrase. It is never stored, and without it the backup cannot be decrypted — even by Monolith. Use a phrase you can reliably remember.",
        errorMessage = localError ?: errorMessage,
        onDismiss = onDismiss,
    ) {
        MonolithTextField(
            value = passphrase,
            onValueChange = { passphrase = it; localError = null },
            label = "Passphrase",
            keyboardType = KeyboardType.Password,
            visualTransformation = PasswordVisualTransformation(),
        )
        MonolithTextField(
            value = confirm,
            onValueChange = { confirm = it; localError = null },
            label = "Confirm passphrase",
            keyboardType = KeyboardType.Password,
            visualTransformation = PasswordVisualTransformation(),
        )
        Text(
            "AES-256-GCM with a PBKDF2-derived key; the whole envelope (including header metadata) is authenticated.",
            style = MaterialTheme.typography.bodySmall,
            color = MonolithColors.MutedText,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = "Create backup",
                onClick = {
                    when {
                        passphrase.isBlank() -> localError = "Enter a passphrase"
                        passphrase != confirm -> localError = "Passphrases do not match"
                        else -> onCreate(passphrase.toCharArray())
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RestorePassphraseDialog(
    title: String,
    message: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onRestore: (CharArray) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    BackupDialogShell(
        title = title,
        subtitle = message,
        errorMessage = localError ?: errorMessage,
        onDismiss = onDismiss,
    ) {
        MonolithTextField(
            value = passphrase,
            onValueChange = { passphrase = it; localError = null },
            label = "Backup passphrase",
            keyboardType = KeyboardType.Password,
            visualTransformation = PasswordVisualTransformation(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = "Verify & restore",
                onClick = {
                    if (passphrase.isBlank()) localError = "Enter the backup passphrase" else onRestore(passphrase.toCharArray())
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
