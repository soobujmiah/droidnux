package io.droidnux.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.ActionTileCard
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.TaskStatusBadge
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.execution.ProcessState
import io.droidnux.core.lifecycle.TaskStatus

@Composable
fun HomeScreen(
    state: MainUiState,
    onDismissOnboarding: () -> Unit,
    onRunIntegrityCheck: () -> Unit,
    onCancelIntegrityCheck: () -> Unit,
    onNavigateTerminal: () -> Unit,
    onNavigateWorkspace: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateAi: () -> Unit,
    onNavigateRuntime: () -> Unit,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val device = state.deviceProfile
    val build = state.buildInfo
    val ws = state.workspaceSnapshot
    val activeSessions = state.terminalSessions.count { it.state == ProcessState.RUNNING }
    val modelsBytes = state.registeredModels.sumOf { it.sizeBytes }
    val wsUsedBytes = ws?.totalUsedBytes ?: 0L
    val wsRatio = if (state.effectiveQuotaBytes > 0L) {
        (wsUsedBytes.toFloat() / state.effectiveQuotaBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val modelRatio = if (state.effectiveModelQuotaBytes > 0L) {
        (modelsBytes.toFloat() / state.effectiveModelQuotaBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_list")
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            DroidNuxCard(modifier = Modifier.testTag("home_hero_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(
                            label = stringResource(R.string.home_offline_badge),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        build?.let {
                            StatusBadge(
                                label = "v${it.versionName}",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.home_hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // E28: status notices live inline on Home (dismissible card in the layout) instead of
        // the old floating top ticker pill. Long-task completions additionally post to the
        // system notification shade; nothing slides over the user's screen any more.
        state.statusMessage?.let { notice ->
            item {
                InfoBanner(
                    title = stringResource(R.string.home_notice_title),
                    body = notice,
                    modifier = Modifier.testTag("home_status_notice"),
                    containerColor = if (state.isErrorMessage) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.inverseSurface
                    },
                    contentColor = if (state.isErrorMessage) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.inverseOnSurface
                    },
                    actionLabel = stringResource(R.string.action_close),
                    onAction = onDismissNotice,
                )
            }
        }

        if (!state.settings.onboardingCompleted) {
            item {
                InfoBanner(
                    title = stringResource(R.string.home_onboarding_title),
                    body = stringResource(R.string.home_onboarding_body),
                    actionLabel = stringResource(R.string.home_onboarding_cta),
                    onAction = onDismissOnboarding,
                )
            }
        }

        item {
            SectionHeader(stringResource(R.string.home_quick_actions_title))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActionTileCard(
                        title = stringResource(R.string.nav_terminal),
                        subtitle = if (activeSessions > 0) {
                            stringResource(R.string.home_tile_terminal_active, activeSessions)
                        } else {
                            stringResource(R.string.home_tile_terminal_sub)
                        },
                        icon = Icons.Filled.PlayArrow,
                        onClick = onNavigateTerminal,
                        modifier = Modifier.weight(1f),
                        accentColor = MaterialTheme.colorScheme.primary,
                    )
                    ActionTileCard(
                        title = stringResource(R.string.nav_ai),
                        subtitle = state.loadedLlamaModelName
                            ?: stringResource(R.string.home_tile_ai_sub, state.registeredModels.size),
                        icon = Icons.Filled.Star,
                        onClick = onNavigateAi,
                        modifier = Modifier.weight(1f),
                        accentColor = MaterialTheme.colorScheme.secondary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActionTileCard(
                        title = stringResource(R.string.nav_workspace),
                        subtitle = stringResource(R.string.home_tile_files_sub, formatBytes(wsUsedBytes)),
                        icon = Icons.AutoMirrored.Filled.List,
                        onClick = onNavigateWorkspace,
                        modifier = Modifier.weight(1f),
                        accentColor = MaterialTheme.colorScheme.tertiary,
                    )
                    ActionTileCard(
                        title = stringResource(R.string.home_tile_selftest_title),
                        subtitle = state.lastSelfTestReport?.let {
                            stringResource(R.string.home_tile_selftest_done, it.passedCount, it.steps.size)
                        } ?: stringResource(R.string.home_tile_selftest_sub),
                        icon = Icons.Filled.Build,
                        onClick = onNavigateSettings,
                        modifier = Modifier.weight(1f),
                        accentColor = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.home_pulse_title))
            DroidNuxCard {
                KeyValueRow(
                    label = stringResource(R.string.home_pulse_shell),
                    value = if (activeSessions > 0) "Running ($activeSessions)" else "Ready (L0 Bionic)",
                    monospaceValue = false,
                )
                KeyValueRow(
                    label = stringResource(R.string.home_pulse_ai),
                    value = when {
                        state.loadedLlamaModelName != null -> "Loaded: ${state.loadedLlamaModelName}"
                        state.llamaRuntimeAvailable -> "Ready (CPU llama.cpp)"
                        else -> "Unavailable"
                    },
                    monospaceValue = false,
                )
                KeyValueRow(
                    label = stringResource(R.string.home_pulse_hardware),
                    value = state.hardwareSnapshot?.vulkan?.deviceName
                        ?: device?.primaryAbi
                        ?: "Checking…",
                    monospaceValue = false,
                )
                device?.let {
                    KeyValueRow(
                        label = stringResource(R.string.home_pulse_device),
                        value = "${it.availableRamMb} / ${it.totalRamMb} MiB • ${it.thermalStatus}",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    FilledTonalButton(onClick = onNavigateRuntime) {
                        Text(stringResource(R.string.home_open_hardware))
                    }
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.home_storage_title))
            DroidNuxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.home_storage_workspace),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${formatBytes(wsUsedBytes)} / ${formatBytes(state.effectiveQuotaBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LinearProgressIndicator(
                    progress = { wsRatio },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.home_storage_models),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${formatBytes(modelsBytes)} / ${formatBytes(state.effectiveModelQuotaBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LinearProgressIndicator(
                    progress = { modelRatio },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        item {
            SectionHeader(stringResource(R.string.home_task_title))
            DroidNuxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_task_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TaskStatusBadge(state.taskSnapshot.status)
                }
                if (state.taskSnapshot.status == TaskStatus.RUNNING || state.taskSnapshot.status == TaskStatus.ENQUEUED) {
                    LinearProgressIndicator(
                        progress = { (state.taskSnapshot.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.taskSnapshot.message.isNotBlank()) {
                    Text(
                        text = state.taskSnapshot.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRunIntegrityCheck,
                        enabled = state.taskSnapshot.status != TaskStatus.RUNNING &&
                            state.taskSnapshot.status != TaskStatus.ENQUEUED,
                    ) {
                        Text(stringResource(R.string.home_task_run))
                    }
                    if (state.taskSnapshot.status == TaskStatus.RUNNING || state.taskSnapshot.status == TaskStatus.ENQUEUED) {
                        OutlinedButton(onClick = onCancelIntegrityCheck) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                            Spacer(Modifier.padding(start = 4.dp))
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
