package com.monolith.finance.feature.attachments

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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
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
import com.monolith.finance.core.designsystem.SecondaryButton
import com.monolith.finance.core.designsystem.SectionHeader
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.core.util.formatFileSize
import com.monolith.finance.core.util.openAttachment
import com.monolith.finance.domain.model.Attachment

@Composable
fun AttachmentsScreen(
    onBack: () -> Unit,
    viewModel: AttachmentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Attachment?>(null) }

    LaunchedEffect(actionStatus) {
        if (actionStatus == ActionStatus.Success) viewModel.clearActionStatus()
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
                Text("Attachments", style = MaterialTheme.typography.headlineMedium, color = MonolithColors.PrimaryText)
                Text("Receipts & documents in private storage", style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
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
            (actionStatus as? ActionStatus.Error)?.message?.let { ErrorBanner(it) }
            Text(
                "Attachment files live in app-private storage as relative paths. They are excluded from Android Auto Backup and device transfer; only the encrypted Monolith backup includes them.",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
            )

            if (state.attachments.isEmpty()) {
                MonolithCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Rounded.AttachFile,
                        title = "No attachments",
                        subtitle = "Attach receipts and documents from a transaction detail screen using Android's system file picker — no broad storage permission is requested.",
                    )
                }
            } else {
                SectionHeader(title = "Saved attachments (${state.attachments.size})")
                MonolithCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    state.attachments.forEachIndexed { index, attachment ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openAttachment(context, attachment) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachment.originalFileName ?: attachment.localFilePath.substringAfterLast('/'),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MonolithColors.PrimaryText,
                                    maxLines = 1,
                                )
                                Text(
                                    text = listOfNotNull(
                                        attachment.mimeType,
                                        formatFileSize(attachment.sizeBytes),
                                        attachment.linkedEntryId?.let { "Transaction #$it" },
                                        attachment.linkedImportId?.let { "Import #$it" },
                                        DateUtils.formatTimestamp(attachment.createdAt),
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MonolithColors.SecondaryText,
                                    maxLines = 1,
                                )
                            }
                            RoundIconButton(
                                icon = Icons.Rounded.Delete,
                                contentDescription = "Delete attachment",
                                onClick = { pendingDelete = attachment },
                                size = 36.dp,
                                tint = MonolithColors.Expense,
                            )
                        }
                        if (index < state.attachments.lastIndex) HorizontalDivider(color = MonolithColors.OutlineVariant)
                    }
                }
            }

            SecondaryButton(
                text = "Clean up orphaned files",
                onClick = viewModel::cleanupOrphans,
                leadingIcon = Icons.Rounded.CleaningServices,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Deleting an attachment removes its metadata row and local file. Uninstalling the app removes app-private files; keep an encrypted backup for recovery.",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.MutedText,
            )
        }
    }

    pendingDelete?.let { attachment ->
        ConfirmDialog(
            title = "Delete this attachment?",
            message = "The metadata row and private local file will be removed. This cannot be undone unless you have a backup.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                pendingDelete = null
                viewModel.delete(attachment.id)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
