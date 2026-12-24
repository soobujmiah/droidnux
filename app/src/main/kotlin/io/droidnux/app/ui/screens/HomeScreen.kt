package io.droidnux.app.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.TaskStatusBadge
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.lifecycle.TaskStatus

@Composable
fun HomeScreen(
    state: MainUiState,
    onDismissOnboarding: () -> Unit,
    onRunIntegrityCheck: () -> Unit,
    onCancelIntegrityCheck: () -> Unit,
    onNavigateTerminal: () -> Unit,
    onNavigateWorkspace: () -> Unit,
    onNavigateCapabilities: () -> Unit,
    onNavigateDiagnostics: () -> Unit,
    onNavigateRuntime: () -> Unit = {},
    onNavigateAi: () -> Unit = {},
    onNavigateAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val build = state.buildInfo
    val device = state.deviceProfile
    val ws = state.workspaceSnapshot
    val task = state.taskSnapshot
    val taskActive = task.status == TaskStatus.ENQUEUED || task.status == TaskStatus.RUNNING

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!state.settings.onboardingCompleted) {
            item {
                InfoBanner(
                    title = stringResource(R.string.home_onboarding_title),
                    body = stringResource(R.string.home_onboarding_body),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    actionLabel = stringResource(R.string.home_onboarding_cta),
                    onAction = onDismissOnboarding,
                )
            }
        }

        if (build != null) {
            item {
                InfoBanner(
                    title = stringResource(R.string.home_milestone_banner_title),
                    body = stringResource(
                        R.string.home_milestone_banner_body,
                        build.versionName,
                        build.buildVariant,
                        build.sourceCommit.take(12),
                    ),
                )
            }
        }

        item {
            DroidNuxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(stringResource(R.string.home_workspace_card_title))
                    TextButton(onClick = onNavigateWorkspace) {
                        Text(stringResource(R.string.nav_workspace))
                    }
                }
                if (ws != null) {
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
                    Text(
                        text = stringResource(
                            R.string.home_workspace_free,
                            formatBytes(ws.partitionFreeBytes),
                            ws.safGrantCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.status_loading),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        item {
            DroidNuxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(
                        title = stringResource(R.string.home_task_card_title),
                        modifier = Modifier.weight(1f),
                    )
                    TaskStatusBadge(status = task.status)
                }
                Text(
                    text = stringResource(
                        R.string.home_task_status,
                        task.message.ifBlank { task.status.name },
                        task.progressPercent,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (taskActive) {
                    LinearProgressIndicator(
                        progress = { (task.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = stringResource(R.string.home_task_policy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRunIntegrityCheck,
                        enabled = !taskActive,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.home_task_run))
                    }
                    if (taskActive) {
                        OutlinedButton(onClick = onCancelIntegrityCheck) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.home_task_cancel))
                        }
                    }
                }
            }
        }

        item {
            DroidNuxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(stringResource(R.string.home_capabilities_card_title))
                    TextButton(onClick = onNavigateCapabilities) {
                        Text(stringResource(R.string.nav_capabilities))
                    }
                }
                state.capabilitySummaries.forEach { summary ->
                    val label = if (summary.domain == CapabilityDomain.ANDROID_NATIVE) {
                        stringResource(R.string.domain_android_native)
                    } else {
                        stringResource(R.string.domain_workstation)
                    }
                    KeyValueRow(
                        label = label,
                        value = stringResource(
                            R.string.home_capabilities_counts,
                            summary.availableCount,
                            summary.attentionCount,
                            summary.notImplementedCount,
                        ),
                        monospaceValue = false,
                    )
                }
            }
        }

        if (device != null) {
            item {
                DroidNuxCard {
                    SectionHeader(stringResource(R.string.about_section_sdk))
                    KeyValueRow("Device", "${device.manufacturer} ${device.model}")
                    KeyValueRow("Android", "${device.androidRelease} (API ${device.androidApi})")
                    KeyValueRow("Primary ABI", device.primaryAbi)
                    KeyValueRow("Thermal / Save", "${device.thermalStatus} / ${if (device.isPowerSaveMode) "ON" else "OFF"}")
                    KeyValueRow("RAM (avail/total)", "${device.availableRamMb} / ${device.totalRamMb} MiB")
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onNavigateTerminal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    val activeCount = state.terminalSessions.count { it.state.name == "RUNNING" }
                    val suffix = if (activeCount > 0) " ($activeCount active)" else ""
                    Text(stringResource(R.string.home_quick_terminal) + suffix)
                }
                OutlinedButton(
                    onClick = onNavigateRuntime,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_open_runtime"),
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.home_quick_runtime))
                }
                OutlinedButton(
                    onClick = onNavigateAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_open_ai"),
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.home_quick_ai))
                }
                OutlinedButton(
                    onClick = onNavigateDiagnostics,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.home_quick_diagnostics))
                }
                OutlinedButton(
                    onClick = onNavigateAbout,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.home_quick_about))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
