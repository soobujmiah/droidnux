package io.droidnux.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.ConfirmActionDialog
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.workspace.SafGrantRecord
import io.droidnux.core.workspace.WorkspaceEntry
import io.droidnux.core.workspace.WorkspaceLayout
import io.droidnux.core.workspace.WorkspaceStorageClass

@Composable
fun WorkspaceScreen(
    state: MainUiState,
    onSelectClass: (WorkspaceStorageClass) -> Unit,
    onCreateNote: (String, String) -> Unit,
    onOpenPreview: (WorkspaceEntry) -> Unit,
    onClosePreview: () -> Unit,
    onDeleteEntry: (WorkspaceEntry) -> Unit,
    onClearCache: () -> Unit,
    onRunIntegrityCheck: () -> Unit,
    onImportSafUri: (android.net.Uri) -> Unit,
    onRevokeSafGrant: (SafGrantRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var noteName by rememberSaveable { mutableStateOf("note.txt") }
    var noteBody by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<WorkspaceEntry?>(null) }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportSafUri(uri)
        }
    }

    val ws = state.workspaceSnapshot
    val selected = state.selectedStorageClass
    val canWriteHere = selected != WorkspaceStorageClass.RUNTIME_RESERVED

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.workspace_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.workspace_subtitle, ws?.schemaVersion ?: 1),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (ws != null) {
            item {
                DroidNuxCard {
                    Text(
                        text = stringResource(
                            R.string.home_workspace_usage,
                            formatBytes(ws.totalUsedBytes),
                            formatBytes(ws.quotaBytes),
                            ws.totalFileCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    LinearProgressIndicator(
                        progress = { ws.quotaUsageFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { showCreateDialog = true },
                            enabled = canWriteHere,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.workspace_create_note))
                        }
                        OutlinedButton(
                            onClick = { safLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.workspace_import_saf))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onRunIntegrityCheck,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.workspace_run_check))
                        }
                        OutlinedButton(
                            onClick = onClearCache,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.workspace_clear_cache))
                        }
                    }
                }
            }

            ws.lastIntegrityReport?.let { report ->
                item {
                    InfoBanner(
                        title = stringResource(R.string.workspace_integrity_title),
                        body = stringResource(
                            R.string.workspace_integrity_summary,
                            report.checkedAtIso,
                            report.directoriesVerified,
                            report.filesScanned,
                            if (report.healthy) "YES" else "NO (${report.issues.size} issues)",
                        ),
                        containerColor = if (report.healthy) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        contentColor = if (report.healthy) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WorkspaceStorageClass.entries.forEach { storageClass ->
                    FilterChip(
                        selected = storageClass == selected,
                        onClick = { onSelectClass(storageClass) },
                        label = { Text("${storageClass.directoryName}/") },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selected.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                StatusBadge(
                    label = if (selected.backupIncluded) {
                        stringResource(R.string.workspace_backup_included)
                    } else {
                        stringResource(R.string.workspace_backup_excluded)
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (selected == WorkspaceStorageClass.RUNTIME_RESERVED) {
            item {
                InfoBanner(
                    title = "runtime/",
                    body = stringResource(R.string.workspace_reserved_notice),
                )
            }
        }

        if (state.workspaceEntries.isEmpty()) {
            item {
                DroidNuxCard {
                    Text(
                        text = stringResource(R.string.workspace_empty_dir),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(state.workspaceEntries, key = { it.relativePath }) { entry ->
                DroidNuxCard(
                    modifier = Modifier.clickable(enabled = !entry.isDirectory) { onOpenPreview(entry) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "${entry.relativePath} • ${formatBytes(entry.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!WorkspaceLayout.isProtectedPath(entry.relativePath)) {
                            IconButton(onClick = { pendingDelete = entry }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.workspace_saf_title))
        }

        if (state.safGrants.isEmpty()) {
            item {
                DroidNuxCard {
                    Text(
                        text = stringResource(R.string.workspace_saf_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(state.safGrants, key = { it.id }) { grant ->
                DroidNuxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(grant.displayName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${grant.mimeType} • ${if (grant.active) "ACTIVE" else "REVOKED"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (grant.active) {
                            TextButton(onClick = { onRevokeSafGrant(grant) }) {
                                Text(stringResource(R.string.action_revoke))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(stringResource(R.string.workspace_create_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = noteName,
                        onValueChange = { noteName = it },
                        label = { Text(stringResource(R.string.workspace_filename_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        label = { Text(stringResource(R.string.workspace_content_label)) },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateNote(noteName, noteBody)
                        showCreateDialog = false
                        noteBody = ""
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    pendingDelete?.let { entry ->
        ConfirmActionDialog(
            title = stringResource(R.string.workspace_delete_title),
            body = stringResource(R.string.workspace_delete_body, entry.relativePath),
            confirmLabel = stringResource(R.string.action_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                onDeleteEntry(entry)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }

    state.filePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onClosePreview,
            title = { Text(stringResource(R.string.workspace_file_preview_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = preview.relativePath,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    Text(
                        text = preview.content,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onClosePreview) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}
