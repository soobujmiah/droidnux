package io.droidnux.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.core.diagnostics.SelfTestCoverage
import io.droidnux.app.ui.components.ActionTileCard
import io.droidnux.app.ui.components.CommandCenterHeader
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.ResponsiveActionRow
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.ResponsiveTwoColumn
import io.droidnux.app.ui.components.SystemSnapshotCard
import io.droidnux.app.ui.components.TaskStatusBadge
import io.droidnux.app.ui.components.XenoExpandableSection
import io.droidnux.app.ui.components.XenoTelemetryConstellation
import io.droidnux.app.ui.components.xenoShimmer
import io.droidnux.app.ui.components.xenoStaggeredEntrance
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
    onRefreshSnapshot: () -> Unit = {},
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val device = state.deviceProfile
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
            CommandCenterHeader(
                state = state,
                onOpenAssistant = onNavigateAi,
                onOpenRuntime = onNavigateRuntime,
                modifier = Modifier.xenoStaggeredEntrance(0),
            )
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
                    body = stringResource(R.string.home_onboarding_body, SelfTestCoverage.selfTestStepIds.size),
                    actionLabel = stringResource(R.string.home_onboarding_cta),
                    onAction = onDismissOnboarding,
                )
            }
        }

        item {
            DroidNuxCard(
                modifier = Modifier
                    .testTag("home_telemetry_constellation")
                    .xenoStaggeredEntrance(1),
            ) {
                XenoTelemetryConstellation(state = state)
            }
        }

        item {
            SectionHeader(
                stringResource(R.string.home_quick_actions_title),
                modifier = Modifier.xenoStaggeredEntrance(2),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ResponsiveTwoColumn(
                    spacing = 10.dp,
                    first = {
                        ActionTileCard(
                            title = stringResource(R.string.nav_terminal),
                            subtitle = if (activeSessions > 0) {
                                stringResource(R.string.home_tile_terminal_active, activeSessions)
                            } else {
                                stringResource(R.string.home_tile_terminal_sub)
                            },
                            icon = Icons.Filled.PlayArrow,
                            onClick = onNavigateTerminal,
                            accentColor = MaterialTheme.colorScheme.primary,
                        )
                    },
                    second = {
                        ActionTileCard(
                            title = stringResource(R.string.nav_ai),
                            subtitle = state.loadedLlamaModelName
                                ?: stringResource(R.string.home_tile_ai_sub, state.registeredModels.size),
                            icon = Icons.Filled.Star,
                            onClick = onNavigateAi,
                            accentColor = MaterialTheme.colorScheme.secondary,
                        )
                    },
                )
                ResponsiveTwoColumn(
                    spacing = 10.dp,
                    first = {
                        ActionTileCard(
                            title = stringResource(R.string.nav_workspace),
                            subtitle = stringResource(R.string.home_tile_files_sub, formatBytes(wsUsedBytes)),
                            icon = Icons.AutoMirrored.Filled.List,
                            onClick = onNavigateWorkspace,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                        )
                    },
                    second = {
                        ActionTileCard(
                            title = stringResource(R.string.home_tile_selftest_title),
                            subtitle = state.lastSelfTestReport?.let {
                                stringResource(R.string.home_tile_selftest_done, it.passedCount, it.steps.size)
                            } ?: stringResource(R.string.home_tile_selftest_sub, SelfTestCoverage.selfTestStepIds.size),
                            icon = Icons.Filled.Build,
                            onClick = onNavigateSettings,
                            accentColor = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
            }
        }

        item {
            XenoExpandableSection(
                title = stringResource(R.string.xeno_provenance_title),
                initiallyExpanded = true,
                // The shimmer runs only while the hardware snapshot has genuinely not been
                // captured yet ("Checking…"); once real values arrive it renders statically.
                modifier = Modifier
                    .xenoStaggeredEntrance(3)
                    .xenoShimmer(state.hardwareSnapshot == null),
            ) {
                SystemSnapshotCard(
                    activeSessions = activeSessions,
                    loadedModelName = state.loadedLlamaModelName,
                    runtimeAvailable = state.llamaRuntimeAvailable,
                    device = device,
                    hardwareSnapshot = state.hardwareSnapshot,
                    onOpenRuntime = onNavigateRuntime,
                    onRefresh = onRefreshSnapshot,
                )
            }
        }

        item {
            SectionHeader(
                stringResource(R.string.home_storage_title),
                modifier = Modifier.xenoStaggeredEntrance(4),
            )
            DroidNuxCard {
                KeyValueRow(
                    label = stringResource(R.string.home_storage_workspace),
                    value = "${formatBytes(wsUsedBytes)} / ${formatBytes(state.effectiveQuotaBytes)}",
                )
                LinearProgressIndicator(
                    progress = { wsRatio },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                KeyValueRow(
                    label = stringResource(R.string.home_storage_models),
                    value = "${formatBytes(modelsBytes)} / ${formatBytes(state.effectiveModelQuotaBytes)}",
                )
                LinearProgressIndicator(
                    progress = { modelRatio },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        item {
            SectionHeader(
                stringResource(R.string.home_task_title),
                modifier = Modifier.xenoStaggeredEntrance(5),
            )
            DroidNuxCard {
                ResponsiveTwoColumn(
                    spacing = 8.dp,
                    first = {
                        Text(
                            text = stringResource(R.string.home_task_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    second = {
                        TaskStatusBadge(state.taskSnapshot.status)
                    },
                )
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
                ResponsiveActionRow {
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
