package io.droidnux.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.SettingsNavRow
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.SubsystemHeader
import io.droidnux.core.diagnostics.SelfTestReportFormat
import io.droidnux.core.diagnostics.SelfTestStatus
import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppSettings
import io.droidnux.core.model.ThemeMode

@Composable
fun SettingsScreen(
    state: MainUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectQuotaMb: (Long) -> Unit,
    onSelectModelQuotaMb: (Long) -> Unit = {},
    onSelectMaxLogs: (Int) -> Unit,
    onToggleTaskNotifications: (Boolean) -> Unit,
    onSelectTargetFps: (Int) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit = {},
    onToggleOfflineMode: (Boolean) -> Unit = {},
    onToggleAgentsPaused: (Boolean) -> Unit = {},
    onRunSelfTest: () -> Unit = {},
    onCancelSelfTest: () -> Unit = {},
    onSelectSelfTestFormat: (SelfTestReportFormat) -> Unit = {},
    onCopySelfTestReport: (String) -> Unit = {},
    onSaveSelfTestReportUri: (Uri, SelfTestReportFormat) -> Unit = { _, _ -> },
    onShareSelfTestReport: (SelfTestReportFormat) -> Unit = {},
    onResetOnboarding: () -> Unit,
    onNavigateRuntime: () -> Unit = {},
    onNavigateCapabilities: () -> Unit = {},
    onNavigateDiagnostics: () -> Unit = {},
    onNavigateAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val selfTestFormat = state.selfTestReportFormat
    var showStepDetails by remember { mutableStateOf(false) }

    val saveTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) onSaveSelfTestReportUri(uri, SelfTestReportFormat.PLAIN_TEXT)
    }
    // E25: Android 13+ needs the runtime POST_NOTIFICATIONS grant before task-status
    // notifications can post; enabling the toggle requests it and persists the outcome.
    val context = androidx.compose.ui.platform.LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> onToggleTaskNotifications(granted) }
    fun handleTaskNotificationsToggle(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleTaskNotifications(enabled)
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onSaveSelfTestReportUri(uri, SelfTestReportFormat.JSON)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_list")
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            SubsystemHeader(
                title = stringResource(R.string.settings_title),
            )
        }

        // HERO: One-Click Automated Full Debug Self-Test (Plain Text + JSON reports)
        item {
            SectionHeader(stringResource(R.string.settings_selftest_section))
            DroidNuxCard(modifier = Modifier.testTag("settings_selftest_card")) {
                Text(
                    text = stringResource(R.string.settings_selftest_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_selftest_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.isRunningSelfTest) {
                    val progress = if (state.selfTestTotalSteps > 0) {
                        state.selfTestCompletedSteps.toFloat() / state.selfTestTotalSteps.toFloat()
                    } else {
                        0f
                    }
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = state.selfTestProgressText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRunSelfTest,
                        enabled = !state.isRunningSelfTest && !state.isGeneratingText && !state.isLoadingLlama,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_run_selftest_button"),
                    ) {
                        Text(
                            if (state.isRunningSelfTest) {
                                stringResource(R.string.settings_selftest_running)
                            } else {
                                stringResource(R.string.settings_selftest_run_button)
                            },
                        )
                    }
                    if (state.isRunningSelfTest) {
                        OutlinedButton(onClick = onCancelSelfTest) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                }

                state.lastSelfTestReport?.let { report ->
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusBadge(
                            label = "PASS ${report.passedCount}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        StatusBadge(
                            label = "WARN ${report.warnCount}",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        StatusBadge(
                            label = "FAIL ${report.failedCount}",
                            containerColor = if (report.failedCount > 0) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (report.failedCount > 0) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        StatusBadge(
                            label = "SKIP ${report.skippedCount}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "${report.runId} • ${report.totalDurationMs} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    TextButton(onClick = { showStepDetails = !showStepDetails }) {
                        Text(
                            if (showStepDetails) {
                                stringResource(R.string.settings_selftest_hide_steps)
                            } else {
                                stringResource(R.string.settings_selftest_show_steps)
                            },
                        )
                    }
                    if (showStepDetails) {
                        report.steps.forEach { step ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = step.summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusBadge(
                                    label = step.status.name,
                                    containerColor = when (step.status) {
                                        SelfTestStatus.PASS -> MaterialTheme.colorScheme.primaryContainer
                                        SelfTestStatus.WARN -> MaterialTheme.colorScheme.tertiaryContainer
                                        SelfTestStatus.FAIL -> MaterialTheme.colorScheme.errorContainer
                                        SelfTestStatus.SKIPPED -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = when (step.status) {
                                        SelfTestStatus.PASS -> MaterialTheme.colorScheme.onPrimaryContainer
                                        SelfTestStatus.WARN -> MaterialTheme.colorScheme.onTertiaryContainer
                                        SelfTestStatus.FAIL -> MaterialTheme.colorScheme.onErrorContainer
                                        SelfTestStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = selfTestFormat == SelfTestReportFormat.PLAIN_TEXT,
                            onClick = { onSelectSelfTestFormat(SelfTestReportFormat.PLAIN_TEXT) },
                            label = { Text(stringResource(R.string.settings_selftest_fmt_text)) },
                            modifier = Modifier.testTag("settings_selftest_fmt_text"),
                        )
                        FilterChip(
                            selected = selfTestFormat == SelfTestReportFormat.JSON,
                            onClick = { onSelectSelfTestFormat(SelfTestReportFormat.JSON) },
                            label = { Text(stringResource(R.string.settings_selftest_fmt_json)) },
                            modifier = Modifier.testTag("settings_selftest_fmt_json"),
                        )
                    }

                    val activePayload = if (selfTestFormat == SelfTestReportFormat.JSON) {
                        state.selfTestReportJson
                    } else {
                        state.selfTestReportText
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                    ) {
                        Text(
                            text = activePayload,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { onCopySelfTestReport(activePayload) },
                            modifier = Modifier.testTag("settings_selftest_copy"),
                        ) {
                            Text(stringResource(R.string.action_copy))
                        }
                        OutlinedButton(
                            onClick = {
                                if (selfTestFormat == SelfTestReportFormat.JSON) {
                                    saveJsonLauncher.launch("droidnux-selftest-${report.runId}.json")
                                } else {
                                    saveTxtLauncher.launch("droidnux-selftest-${report.runId}.txt")
                                }
                            },
                            modifier = Modifier.testTag("settings_selftest_save"),
                        ) {
                            Text(
                                if (selfTestFormat == SelfTestReportFormat.JSON) {
                                    stringResource(R.string.settings_selftest_save_json)
                                } else {
                                    stringResource(R.string.settings_selftest_save_txt)
                                },
                            )
                        }
                        OutlinedButton(onClick = { onShareSelfTestReport(selfTestFormat) }) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.padding(start = 4.dp))
                            Text(stringResource(R.string.action_share))
                        }
                    }
                }
            }
        }

        // Appearance & Language
        item {
            SectionHeader(stringResource(R.string.settings_section_appearance))
            DroidNuxCard {
                Text(stringResource(R.string.settings_theme_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                    },
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_dynamic_color),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_dynamic_color_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.dynamicColorEnabled,
                        onCheckedChange = onToggleDynamicColor,
                    )
                }
                HorizontalDivider()
                Text(stringResource(R.string.settings_language_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = {
                                Text(
                                    when (lang) {
                                        AppLanguage.SYSTEM -> stringResource(R.string.settings_lang_system)
                                        AppLanguage.ENGLISH -> stringResource(R.string.settings_lang_en)
                                        AppLanguage.BANGLA -> stringResource(R.string.settings_lang_bn)
                                    },
                                )
                            },
                        )
                    }
                }
                HorizontalDivider()
                val maxHz = state.maxSupportedRefreshRate.coerceAtLeast(60)
                val availablePresets = remember(maxHz) {
                    AppSettings.FPS_PRESETS.filter { it == 0 || it <= maxHz }
                        .let { list -> if (maxHz !in list) list + maxHz else list }
                }
                Text(
                    text = stringResource(R.string.settings_fps_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = if (settings.targetFps == 0) {
                        stringResource(R.string.settings_fps_active_auto, maxHz)
                    } else {
                        stringResource(R.string.settings_fps_active_hz, settings.targetFps, maxHz)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    availablePresets.forEach { preset ->
                        FilterChip(
                            selected = settings.targetFps == preset,
                            onClick = { onSelectTargetFps(preset) },
                            label = {
                                Text(if (preset == 0) stringResource(R.string.settings_fps_auto) else "${preset}Hz")
                            },
                        )
                    }
                }
            }
        }

        // Storage & Quotas (separated workspace vs model quotas — AUD-02)
        item {
            SectionHeader(stringResource(R.string.settings_section_workspace))
            DroidNuxCard {
                var customQuotaText by remember(settings.workspaceQuotaMb) {
                    mutableStateOf(
                        if (settings.workspaceQuotaMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) "" else settings.workspaceQuotaMb.toString(),
                    )
                }
                Text(stringResource(R.string.settings_quota_label), style = MaterialTheme.typography.labelLarge)
                Text(
                    text = if (settings.workspaceQuotaMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) {
                        stringResource(R.string.settings_quota_active_auto)
                    } else {
                        stringResource(R.string.settings_quota_active_mb, settings.workspaceQuotaMb)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppSettings.ALLOWED_QUOTA_OPTIONS_MB.forEach { optionMb ->
                        FilterChip(
                            selected = settings.workspaceQuotaMb == optionMb,
                            onClick = { onSelectQuotaMb(optionMb) },
                            label = {
                                Text(
                                    when {
                                        optionMb == 0L -> stringResource(R.string.settings_quota_auto)
                                        optionMb >= 1024L -> "${optionMb / 1024L}G"
                                        else -> "${optionMb}M"
                                    },
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = customQuotaText,
                        onValueChange = { raw -> customQuotaText = raw.filter { it.isDigit() }.take(7) },
                        label = { Text(stringResource(R.string.settings_quota_custom_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val parsed = customQuotaText.toLongOrNull()
                            if (parsed != null) onSelectQuotaMb(parsed)
                        },
                        enabled = customQuotaText.toLongOrNull()?.let {
                            it in AppSettings.MIN_WORKSPACE_QUOTA_MB..AppSettings.MAX_WORKSPACE_QUOTA_MB
                        } == true,
                    ) {
                        Text(stringResource(R.string.settings_quota_apply))
                    }
                }

                HorizontalDivider()
                Text(stringResource(R.string.settings_model_quota_label), style = MaterialTheme.typography.labelLarge)
                Text(
                    text = if (settings.modelStorageQuotaMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) {
                        stringResource(R.string.settings_model_quota_auto)
                    } else {
                        stringResource(R.string.settings_model_quota_active_mb, settings.modelStorageQuotaMb)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppSettings.ALLOWED_MODEL_QUOTA_OPTIONS_MB.forEach { optionMb ->
                        FilterChip(
                            selected = settings.modelStorageQuotaMb == optionMb,
                            onClick = { onSelectModelQuotaMb(optionMb) },
                            label = {
                                Text(
                                    when {
                                        optionMb == 0L -> stringResource(R.string.settings_quota_auto)
                                        optionMb >= 1024L -> "${optionMb / 1024L}G"
                                        else -> "${optionMb}M"
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }

        // AI & Privacy
        item {
            SectionHeader(stringResource(R.string.settings_privacy_section))
            DroidNuxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.settings_offline_mode_title),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("settings_offline_mode_title"),
                        )
                        Text(
                            text = stringResource(R.string.settings_offline_mode_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.offlineMode,
                        onCheckedChange = onToggleOfflineMode,
                        modifier = Modifier.testTag("settings_offline_mode_switch"),
                    )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.ai_agent_offline_lock), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = stringResource(R.string.settings_offline_lock_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.agentOfflineOnly,
                        onCheckedChange = onToggleOfflineOnly,
                    )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ai_agent_pause_all),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = state.agentsPaused,
                        onCheckedChange = onToggleAgentsPaused,
                    )
                }
            }
        }

        // Advanced & Developer Tools
        item {
            SectionHeader(stringResource(R.string.settings_advanced_section))
            DroidNuxCard {
                SettingsNavRow(
                    title = stringResource(R.string.nav_runtime),
                    subtitle = stringResource(R.string.settings_nav_runtime_sub),
                    icon = Icons.Filled.Build,
                    onClick = onNavigateRuntime,
                )
                HorizontalDivider()
                SettingsNavRow(
                    title = stringResource(R.string.nav_capabilities),
                    subtitle = stringResource(R.string.settings_nav_caps_sub),
                    icon = Icons.Filled.Lock,
                    onClick = onNavigateCapabilities,
                )
                HorizontalDivider()
                SettingsNavRow(
                    title = stringResource(R.string.nav_diagnostics),
                    subtitle = stringResource(R.string.settings_nav_diag_sub),
                    icon = Icons.Filled.Build,
                    onClick = onNavigateDiagnostics,
                )
                HorizontalDivider()
                SettingsNavRow(
                    title = stringResource(R.string.settings_open_about),
                    subtitle = state.buildInfo?.let { "v${it.versionName} (code ${it.versionCode})" } ?: "DroidNux",
                    icon = Icons.Filled.Info,
                    onClick = onNavigateAbout,
                )
                HorizontalDivider()
                Text(stringResource(R.string.settings_logs_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppSettings.ALLOWED_LOG_OPTIONS.forEach { count ->
                        FilterChip(
                            selected = settings.maxLogEntries == count,
                            onClick = { onSelectMaxLogs(count) },
                            label = { Text("$count") },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_task_notify),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = settings.taskNotificationsEnabled,
                        onCheckedChange = ::handleTaskNotificationsToggle,
                    )
                }
                OutlinedButton(onClick = onResetOnboarding) {
                    Text(stringResource(R.string.settings_reset_onboarding))
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
