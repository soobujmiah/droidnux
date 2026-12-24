package io.droidnux.app.ui.screens

import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppSettings
import io.droidnux.core.model.ThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: MainUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectQuotaMb: (Long) -> Unit,
    onSelectMaxLogs: (Int) -> Unit,
    onToggleTaskNotifications: (Boolean) -> Unit,
    onResetOnboarding: () -> Unit,
    onNavigateAbout: () -> Unit,
    onSelectTargetFps: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        item {
            DroidNuxCard {
                SectionHeader(stringResource(R.string.settings_section_appearance))
                Text(
                    text = stringResource(R.string.settings_theme_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { onSelectTheme(ThemeMode.SYSTEM) },
                        label = { Text(stringResource(R.string.settings_theme_system)) },
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { onSelectTheme(ThemeMode.LIGHT) },
                        label = { Text(stringResource(R.string.settings_theme_light)) },
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { onSelectTheme(ThemeMode.DARK) },
                        label = { Text(stringResource(R.string.settings_theme_dark)) },
                    )
                }

                if (supportsDynamicColor) {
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
                }

                Text(
                    text = stringResource(R.string.settings_language_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = settings.language == AppLanguage.SYSTEM,
                        onClick = { onSelectLanguage(AppLanguage.SYSTEM) },
                        label = { Text(stringResource(R.string.settings_lang_system)) },
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.ENGLISH,
                        onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(R.string.settings_lang_en)) },
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.BANGLA,
                        onClick = { onSelectLanguage(AppLanguage.BANGLA) },
                        label = { Text(stringResource(R.string.settings_lang_bn)) },
                    )
                }

                val maxHz = state.maxSupportedRefreshRate.coerceIn(60, AppSettings.MAX_MANUAL_FPS)
                val presets = buildList {
                    AppSettings.FPS_PRESETS.forEach { preset ->
                        if (preset == 0 || preset <= maxHz) add(preset)
                    }
                    if (maxHz >= 140 && maxHz !in this) add(maxHz)
                }
                var sliderFps by remember(settings.targetFps, maxHz) {
                    mutableFloatStateOf(
                        if (settings.targetFps <= 0) {
                            maxHz.toFloat()
                        } else {
                            settings.targetFps.coerceIn(AppSettings.MIN_MANUAL_FPS, maxHz).toFloat()
                        },
                    )
                }
                Text(
                    text = stringResource(R.string.settings_fps_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = settings.targetFps == preset,
                            onClick = { onSelectTargetFps(preset) },
                            label = {
                                Text(
                                    if (preset == 0) {
                                        stringResource(R.string.settings_fps_auto)
                                    } else {
                                        "$preset Hz"
                                    },
                                )
                            },
                        )
                    }
                }
                Slider(
                    value = sliderFps,
                    onValueChange = { sliderFps = it },
                    onValueChangeFinished = { onSelectTargetFps(sliderFps.roundToInt()) },
                    valueRange = AppSettings.MIN_MANUAL_FPS.toFloat()..maxHz.toFloat(),
                )
                val requestedLabel = if (settings.targetFps <= 0) {
                    stringResource(R.string.settings_fps_auto)
                } else {
                    "${settings.targetFps} Hz"
                }
                Text(
                    text = stringResource(R.string.settings_fps_status, requestedLabel, maxHz),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_fps_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            DroidNuxCard {
                SectionHeader(stringResource(R.string.settings_section_workspace))
                Text(
                    text = stringResource(R.string.settings_quota_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val autoLabel = stringResource(R.string.settings_quota_auto)
                val invalidQuotaMsg = stringResource(R.string.settings_quota_invalid)
                var customQuotaText by remember(settings.workspaceQuotaMb) {
                    mutableStateOf(
                        if (settings.workspaceQuotaMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) "" else settings.workspaceQuotaMb.toString(),
                    )
                }
                var customQuotaError by remember { mutableStateOf<String?>(null) }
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppSettings.ALLOWED_QUOTA_OPTIONS_MB.forEach { optionMb ->
                        FilterChip(
                            selected = settings.workspaceQuotaMb == optionMb,
                            onClick = {
                                customQuotaError = null
                                onSelectQuotaMb(optionMb)
                            },
                            label = {
                                Text(
                                    if (optionMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) {
                                        autoLabel
                                    } else if (optionMb >= 1024L && optionMb % 1024L == 0L) {
                                        "${optionMb / 1024L} GiB"
                                    } else {
                                        "$optionMb MiB"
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
                        onValueChange = { raw ->
                            customQuotaText = raw.filter { it.isDigit() }.take(7)
                            customQuotaError = null
                        },
                        singleLine = true,
                        label = { Text(stringResource(R.string.settings_quota_custom_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = customQuotaError != null,
                        supportingText = customQuotaError?.let { err -> { Text(err) } },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val parsed = customQuotaText.toLongOrNull()
                            val valid = parsed != null && (
                                parsed == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB ||
                                    parsed in AppSettings.MIN_WORKSPACE_QUOTA_MB..AppSettings.MAX_WORKSPACE_QUOTA_MB
                                )
                            if (valid && parsed != null) {
                                customQuotaError = null
                                onSelectQuotaMb(parsed)
                            } else {
                                customQuotaError = invalidQuotaMsg
                            }
                        },
                    ) {
                        Text(stringResource(R.string.settings_quota_apply))
                    }
                }

                Text(
                    text = stringResource(R.string.settings_logs_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppSettings.ALLOWED_LOG_OPTIONS.forEach { optionCount ->
                        FilterChip(
                            selected = settings.maxLogEntries == optionCount,
                            onClick = { onSelectMaxLogs(optionCount) },
                            label = { Text("$optionCount") },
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
                            text = stringResource(R.string.settings_task_notify),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_task_notify_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.taskNotificationsEnabled,
                        onCheckedChange = onToggleTaskNotifications,
                    )
                }
            }
        }

        item {
            DroidNuxCard {
                SectionHeader(stringResource(R.string.settings_section_privacy))
                Text(
                    text = stringResource(R.string.settings_privacy_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onResetOnboarding,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_reset_onboarding))
                }
                OutlinedButton(
                    onClick = onNavigateAbout,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.nav_about))
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
