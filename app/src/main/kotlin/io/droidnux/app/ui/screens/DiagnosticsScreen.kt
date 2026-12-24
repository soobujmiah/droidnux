package io.droidnux.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.LogLevelBadge
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.diagnostics.QualificationCheckItem
import io.droidnux.core.diagnostics.QualificationCheckStatus
import io.droidnux.core.logging.LogLevel

@Composable
fun DiagnosticsScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onSelectLogFilter: (LogLevel?) -> Unit,
    onClearLogs: () -> Unit,
    onPreparePreview: () -> Unit,
    onDismissPreview: () -> Unit,
    onGenerateAndSave: (onSavedReady: (String) -> Unit) -> Unit,
    onGenerateAndShare: () -> Unit,
    onSaveExportUri: (Uri) -> Unit,
    onSaveTextExport: (label: String, content: String, uri: Uri) -> Unit,
    onCopySummary: (String) -> Unit,
    onLaunchShare: () -> Unit,
    onCopyFullReport: () -> Unit = {},
    onSaveFullReportUri: (Uri) -> Unit = {},
    onUpdateChecklistItem: (id: String, status: QualificationCheckStatus, note: String?) -> Unit = { _, _, _ -> },
    onResetChecklist: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var noteDialogItem by remember { mutableStateOf<QualificationCheckItem?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var checklistExpanded by remember { mutableStateOf(true) }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            onSaveExportUri(uri)
        }
    }
    val saveFullReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            onSaveFullReportUri(uri)
        }
    }
    val saveSummaryTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val summary = state.lastExport?.plainTextSummary
        if (uri != null && !summary.isNullOrBlank()) {
            onSaveTextExport("summary.txt", summary, uri)
        }
    }
    val saveLogsTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val logs = state.lastExport?.sanitizedLogsText
        if (uri != null && logs != null) {
            onSaveTextExport("logs.txt", logs, uri)
        }
    }
    val saveChecksumsTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val checksums = state.lastExport?.checksumsText
        if (uri != null && !checksums.isNullOrBlank()) {
            onSaveTextExport("checksums.txt", checksums, uri)
        }
    }

    val build = state.buildInfo
    val device = state.deviceProfile

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.diagnostics_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                TextButton(onClick = onRefresh) {
                    Text(stringResource(R.string.action_refresh))
                }
            }
            InfoBanner(
                title = stringResource(R.string.diagnostics_title),
                body = stringResource(R.string.diagnostics_privacy_banner),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onCopyFullReport,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnostics_copy_full_report"),
            ) {
                Text(stringResource(R.string.diagnostics_copy_full_report))
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onPreparePreview) {
                    Text(stringResource(R.string.diagnostics_preview_export))
                }
                OutlinedButton(onClick = { saveFullReportLauncher.launch("droidnux-full-report.txt") }) {
                    Text(stringResource(R.string.diagnostics_save_full_report))
                }
                OutlinedButton(onClick = onClearLogs) {
                    Text(stringResource(R.string.diagnostics_clear_logs))
                }
            }
        }

        if (state.checklistItems.isNotEmpty()) {
            val passed = state.checklistItems.count { it.status == QualificationCheckStatus.PASS }
            val failed = state.checklistItems.count { it.status == QualificationCheckStatus.FAIL }
            val skipped = state.checklistItems.count { it.status == QualificationCheckStatus.SKIPPED }
            val pending = state.checklistItems.count { it.status == QualificationCheckStatus.PENDING }
            item {
                DroidNuxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.diagnostics_checklist_title),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.testTag("diagnostics_checklist_header"),
                            )
                            Text(
                                text = stringResource(R.string.diagnostics_checklist_counts, passed, failed, skipped, pending),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row {
                            TextButton(onClick = onResetChecklist) {
                                Text(stringResource(R.string.diagnostics_checklist_reset))
                            }
                            TextButton(onClick = { checklistExpanded = !checklistExpanded }) {
                                Text(if (checklistExpanded) "−" else "+")
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.diagnostics_checklist_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (checklistExpanded) {
                        HorizontalDivider()
                        state.checklistItems.forEach { item ->
                            val (badgeBg, badgeFg) = when (item.status) {
                                QualificationCheckStatus.PASS ->
                                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                QualificationCheckStatus.FAIL ->
                                    MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                                QualificationCheckStatus.SKIPPED ->
                                    MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                QualificationCheckStatus.PENDING ->
                                    MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${item.definition.id} • ${item.definition.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    StatusBadge(
                                        label = item.status.name,
                                        containerColor = badgeBg,
                                        contentColor = badgeFg,
                                    )
                                }
                                Text(
                                    text = item.definition.instructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!item.observedHint.isNullOrBlank()) {
                                    Text(
                                        text = "Observed: ${item.observedHint}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = "Note: ${item.note}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilterChip(
                                        selected = item.status == QualificationCheckStatus.PASS,
                                        onClick = { onUpdateChecklistItem(item.definition.id, QualificationCheckStatus.PASS, null) },
                                        label = { Text(stringResource(R.string.diagnostics_checklist_pass)) },
                                    )
                                    FilterChip(
                                        selected = item.status == QualificationCheckStatus.FAIL,
                                        onClick = { onUpdateChecklistItem(item.definition.id, QualificationCheckStatus.FAIL, null) },
                                        label = { Text(stringResource(R.string.diagnostics_checklist_fail)) },
                                    )
                                    FilterChip(
                                        selected = item.status == QualificationCheckStatus.SKIPPED,
                                        onClick = { onUpdateChecklistItem(item.definition.id, QualificationCheckStatus.SKIPPED, null) },
                                        label = { Text(stringResource(R.string.diagnostics_checklist_skip)) },
                                    )
                                    TextButton(
                                        onClick = {
                                            noteDialogItem = item
                                            noteDraft = item.note
                                        },
                                    ) {
                                        Text(stringResource(R.string.diagnostics_checklist_note))
                                    }
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        if (build != null && device != null) {
            item {
                DroidNuxCard {
                    SectionHeader(stringResource(R.string.about_section_build))
                    KeyValueRow("App ID", build.applicationId)
                    KeyValueRow("Version", "${build.versionName} (${build.versionCode})")
                    KeyValueRow("Variant / Origin", "${build.buildVariant} / ${build.buildOrigin}")
                    KeyValueRow("Commit", build.sourceCommit.take(12))
                    KeyValueRow("Workflow / Run", "${build.ciWorkflow} / ${build.ciRunId}")
                    KeyValueRow("Android / ABI", "API ${device.androidApi} (${device.androidRelease}) / ${device.primaryAbi}")
                    KeyValueRow("Model", "${device.manufacturer} ${device.model}")
                    KeyValueRow("Thermal / Save", "${device.thermalStatus} / ${if (device.isPowerSaveMode) "ON" else "OFF"}")
                    KeyValueRow("PTY Page Size", "${state.ptyPageSizeBytes} B")
                    KeyValueRow("Sessions / Rootfs", "${state.terminalSessions.size} / ${state.installedRootfs.size}")
                }
            }
        }

        state.lastExport?.let { exported ->
            item {
                DroidNuxCard {
                    SectionHeader(stringResource(R.string.diagnostics_last_export_title))
                    KeyValueRow("File", exported.fileName)
                    KeyValueRow("Size", formatBytes(exported.byteSize))
                    KeyValueRow("SHA-256", exported.sha256)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { saveLauncher.launch(exported.fileName) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                        Button(
                            onClick = onLaunchShare,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_share))
                        }
                    }
                    if (exported.plainTextSummary.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(onClick = { onCopySummary(exported.plainTextSummary) }) {
                                Text(stringResource(R.string.diagnostics_copy_summary))
                            }
                            OutlinedButton(onClick = { saveSummaryTxtLauncher.launch("droidnux-summary.txt") }) {
                                Text(stringResource(R.string.diagnostics_save_summary_txt))
                            }
                            OutlinedButton(onClick = { saveLogsTxtLauncher.launch("droidnux-logs.txt") }) {
                                Text(stringResource(R.string.diagnostics_save_logs_txt))
                            }
                            OutlinedButton(onClick = { saveChecksumsTxtLauncher.launch("droidnux-checksums.txt") }) {
                                Text(stringResource(R.string.diagnostics_save_checksums_txt))
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.diagnostics_logs_title, state.logEntries.size))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = state.logFilter == null,
                    onClick = { onSelectLogFilter(null) },
                    label = { Text(stringResource(R.string.diagnostics_filter_all)) },
                )
                LogLevel.entries.forEach { level ->
                    FilterChip(
                        selected = state.logFilter == level,
                        onClick = { onSelectLogFilter(level) },
                        label = { Text(level.name) },
                    )
                }
            }
        }

        if (state.logEntries.isEmpty()) {
            item {
                DroidNuxCard {
                    Text(
                        text = stringResource(R.string.diagnostics_logs_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            itemsIndexed(state.logEntries.take(200)) { _, entry ->
                DroidNuxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LogLevelBadge(entry.level)
                        Text(
                            text = "${entry.tag} • ${entry.timestampIso}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = entry.message,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )
                    if (entry.errorCode != null) {
                        Text(
                            text = "Code: ${entry.errorCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    state.exportPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissPreview,
            title = { Text(stringResource(R.string.diagnostics_preview_title, preview.schemaVersion)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.diagnostics_included_header), style = MaterialTheme.typography.titleMedium)
                    preview.includedItems.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    Text(stringResource(R.string.diagnostics_excluded_header), style = MaterialTheme.typography.titleMedium)
                    preview.excludedItems.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodySmall)
                    }
                    if (preview.redactionsApplied.isNotEmpty()) {
                        HorizontalDivider()
                        Text(stringResource(R.string.diagnostics_redactions_header), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = preview.redactionsApplied.joinToString(", "),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    HorizontalDivider()
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                onGenerateAndSave { fileName ->
                                    saveLauncher.launch(fileName)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.diagnostics_export_save_saf))
                        }
                        Button(
                            onClick = onGenerateAndShare,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.diagnostics_export_share))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissPreview) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    noteDialogItem?.let { item ->
        AlertDialog(
            onDismissRequest = { noteDialogItem = null },
            title = { Text(stringResource(R.string.diagnostics_checklist_note_dialog_title, item.definition.id)) },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(500) },
                    label = { Text(stringResource(R.string.diagnostics_checklist_note_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateChecklistItem(item.definition.id, item.status, noteDraft.trim())
                        noteDialogItem = null
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { noteDialogItem = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
